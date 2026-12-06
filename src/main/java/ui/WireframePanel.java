package ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.geom.Path2D;
import java.util.Collections;
import java.util.List;

import javax.swing.JPanel;

import geom.Vec3;
import render.Adjustment;
import render.CameraProjection;
import render.OrthographicProjection;
import render.Polyline;
import render.Projection;
import render.ViewDirection;
import render.Wireframe;

/**
 * Draws a {@link Wireframe} in one {@link ViewDirection}, scaled to fit the panel: its edges
 * and its silhouette lines for the viewing direction. Edges without a supported curve are
 * drawn as dashed placeholder segments in a different color.
 *
 * <p>If a camera is set ({@link #setCamera}), the panel draws with it instead, placed as
 * {@link ImagePanel} places an image of the camera's size, so that the drawing can be
 * compared with the image pixel by pixel. An {@link Adjustment} ({@link #setAdjustment})
 * moves the model before it is projected.</p>
 */
public class WireframePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    static final Color EDGE_COLOR = Color.BLACK;
    static final Color PLACEHOLDER_COLOR = new Color(220, 60, 0);
    static final int MARGIN = 30;

    private Wireframe wireframe = new Wireframe(Collections.<Polyline>emptyList());
    private ViewDirection view = ViewDirection.ISOMETRIC;
    private CameraProjection camera;
    private Adjustment adjustment = Adjustment.NONE;

    public WireframePanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(800, 800));
    }

    public void setWireframe(Wireframe wireframe) {
        this.wireframe = wireframe;
        repaint();
    }

    public ViewDirection getView() {
        return view;
    }

    public void setView(ViewDirection view) {
        this.view = view;
        repaint();
    }

    /** Draws with {@code camera} instead of fitting the view; {@code null} fits the view again. */
    public void setCamera(CameraProjection camera) {
        this.camera = camera;
        repaint();
    }

    /** Moves the model by {@code adjustment} (about the center of its bounding box) before drawing. */
    public void setAdjustment(Adjustment adjustment) {
        this.adjustment = adjustment;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        // Draw inside the border, if the panel has one.
        Insets in = getInsets();
        Graphics2D g2 = (Graphics2D) g.create(in.left, in.top, getWidth() - in.left - in.right,
                getHeight() - in.top - in.bottom);
        int w = getWidth() - in.left - in.right;
        int h = getHeight() - in.top - in.bottom;
        try {
            Projection projection = camera == null
                    ? OrthographicProjection.fit(view, wireframe.allPoints(), w, h, MARGIN)
                    : camera.placed(w, h);
            paintWireframe(g2, wireframe, adjustment.after(projection, wireframe.center()), EDGE_COLOR,
                    view.getLabel());
        } finally {
            g2.dispose();
        }
    }

    /** Draws {@code wireframe} into an area of the given size; also used for exporting images. */
    static void paintWireframe(Graphics2D g, Wireframe wireframe, ViewDirection view, int width, int height) {
        paintWireframe(g, wireframe, OrthographicProjection.fit(view, wireframe.allPoints(), width, height, MARGIN),
                EDGE_COLOR, view.getLabel());
    }

    /**
     * Draws {@code wireframe} with {@code projection}: edges in {@code edgeColor}, placeholders
     * dashed in orange, and {@code label}, if not {@code null}, at the top left.
     */
    static void paintWireframe(Graphics2D g, Wireframe wireframe, Projection projection, Color edgeColor,
            String label) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Stroke solid = new BasicStroke(1.2f);
        Stroke dashed = new BasicStroke(1.2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                new float[] {6f, 4f}, 0f);
        // Placeholders are drawn last, so that an edge lying on top of one cannot hide it.
        g.setColor(edgeColor);
        g.setStroke(solid);
        for (Polyline polyline : wireframe.getPolylines()) {
            if (!polyline.isPlaceholder()) {
                g.draw(toPath(polyline.getPoints(), projection));
            }
        }
        // Silhouette lines are outlines, drawn like edges.
        for (Polyline polyline : wireframe.silhouettes(projection.toViewer())) {
            g.draw(toPath(polyline.getPoints(), projection));
        }
        g.setColor(PLACEHOLDER_COLOR);
        g.setStroke(dashed);
        for (Polyline polyline : wireframe.getPolylines()) {
            if (polyline.isPlaceholder()) {
                g.draw(toPath(polyline.getPoints(), projection));
            }
        }
        if (label != null) {
            g.setColor(Color.GRAY);
            g.drawString(label, 10, 20);
        }
    }

    private static Path2D toPath(List<Vec3> points, Projection projection) {
        Path2D.Double path = new Path2D.Double();
        boolean first = true;
        for (Vec3 p : points) {
            double[] s = projection.toScreen(p);
            if (first) {
                path.moveTo(s[0], s[1]);
                first = false;
            } else {
                path.lineTo(s[0], s[1]);
            }
        }
        return path;
    }
}
