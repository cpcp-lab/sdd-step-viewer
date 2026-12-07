package ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Stroke;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.swing.JPanel;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import geom.Vec3;
import render.Adjustment;
import render.CameraProjection;
import render.LinePiece;
import render.OrthographicProjection;
import render.Polyline;
import render.Projection;
import render.ViewAxes;
import render.ViewDirection;
import render.Wireframe;

/**
 * Draws a {@link Wireframe} in one {@link ViewDirection}, or in any
 * direction after the user has turned the view with the mouse: its edges
 * and its silhouette lines for the viewing direction, the visible pieces thick and solid, and
 * the hidden ones thin and dashed (lighter if they are behind two faces or more). Edges
 * without a supported curve are drawn as dashed placeholder segments in a different color.
 *
 * <p>If a camera is set ({@link #setCamera}), the panel draws with it instead, placed as
 * {@link ImagePanel} places an image of the camera's size, so that the drawing can be
 * compared with the image pixel by pixel. An {@link Adjustment} ({@link #setAdjustment})
 * moves the model before it is projected.</p>
 *
 * <p>Every view is scaled so that the bounding sphere of the solid fits the panel, so that
 * the solid keeps its size when the view changes. Dragging the mouse turns the solid with the
 * mouse, about the center of its bounding box ({@link ViewAxes#turned}); the view then has no
 * {@link ViewDirection} ({@link #getView()} is {@code null}). Listeners added with {@link #addChangeListener} are
 * told when the view is turned. Dragging does nothing while a camera is set. If classifying
 * the lines of the last view took longer than {@link #SLOW_CLASSIFICATION_MILLIS}, they are
 * drawn without classification while the mouse is dragged, and classified again when it is
 * released.</p>
 */
public class WireframePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    static final Color EDGE_COLOR = Color.BLACK;
    static final Color PLACEHOLDER_COLOR = new Color(220, 60, 0);
    static final int MARGIN = 30;

    static final float VISIBLE_WIDTH = 2.4f;
    static final float HIDDEN_WIDTH = 1.2f;

    static final Color COUNT_COLOR = new Color(0, 90, 200);
    static final float COUNT_FONT_SIZE = 10f;
    /** The distance in pixels from a piece to its count. */
    static final double COUNT_OFFSET = 7;
    /** Pieces shorter than this on the screen, in pixels, get no count. */
    static final double MIN_COUNTED_LENGTH = 8;

    /** The rotation of a mouse drag, in radians per pixel: half a turn across 400 pixels. */
    static final double RADIANS_PER_PIXEL = Math.PI / 400;

    /**
     * If classifying the lines of a view took longer than this, in milliseconds, the lines
     * are not classified while the mouse is dragged (task note 2026-12-07-2 §3.5).
     */
    static final long SLOW_CLASSIFICATION_MILLIS = 50;

    private Wireframe wireframe = new Wireframe(Collections.<Polyline>emptyList());
    private ViewDirection view = ViewDirection.ISOMETRIC;
    private ViewAxes axes = view.getAxes();
    private CameraProjection camera;
    private Adjustment adjustment = Adjustment.NONE;
    private boolean hiddenShown = true;
    private boolean countsShown;
    /** Whether the mouse is being dragged to turn the view. */
    private boolean dragging;
    /** The time the last classification of the lines took, in milliseconds. */
    private long classificationMillis;

    public WireframePanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(800, 800));
        MouseAdapter drag = new MouseAdapter() {
            private int lastX;
            private int lastY;

            @Override
            public void mousePressed(MouseEvent e) {
                lastX = e.getX();
                lastY = e.getY();
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                int dx = e.getX() - lastX;
                int dy = e.getY() - lastY;
                lastX = e.getX();
                lastY = e.getY();
                if (camera == null && (dx != 0 || dy != 0)) {
                    dragging = true;
                    turn(dx, dy);
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (dragging) {
                    dragging = false;
                    repaint();
                }
            }
        };
        addMouseListener(drag);
        addMouseMotionListener(drag);
    }

    /** Turns the solid as a mouse drag of (dx, dy) pixels does. */
    void turn(int dx, int dy) {
        axes = axes.turned(dx * RADIANS_PER_PIXEL, dy * RADIANS_PER_PIXEL);
        view = null;
        fireStateChanged();
        repaint();
    }

    /** Adds a listener that is told when the view is turned by the mouse. */
    public void addChangeListener(ChangeListener l) {
        listenerList.add(ChangeListener.class, l);
    }

    public void removeChangeListener(ChangeListener l) {
        listenerList.remove(ChangeListener.class, l);
    }

    private void fireStateChanged() {
        ChangeEvent event = new ChangeEvent(this);
        for (ChangeListener l : listenerList.getListeners(ChangeListener.class)) {
            l.stateChanged(event);
        }
    }

    public void setWireframe(Wireframe wireframe) {
        this.wireframe = wireframe;
        repaint();
    }

    /** Returns the fixed view shown, or {@code null} if the view has been turned by the mouse. */
    public ViewDirection getView() {
        return view;
    }

    /** Returns the screen axes of the view shown. */
    public ViewAxes getAxes() {
        return axes;
    }

    /** Shows the fixed view {@code view}. */
    public void setView(ViewDirection view) {
        this.view = view;
        this.axes = view.getAxes();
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

    /** Shows or hides the hidden pieces of the lines. */
    public void setHiddenLinesShown(boolean shown) {
        this.hiddenShown = shown;
        repaint();
    }

    /** Shows or hides, next to each piece of line, the number of faces in front of it. */
    public void setCountsShown(boolean shown) {
        this.countsShown = shown;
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
            // Every view, fixed or turned, is scaled by the bounding sphere, so that the solid
            // keeps its size when the view changes.
            Projection projection = camera != null ? camera.placed(w, h)
                    : OrthographicProjection.fitSphere(axes, wireframe.center(), wireframe.radius(), w, h, MARGIN);
            String label = view != null ? view.getLabel() : freeLabel(axes);
            Projection adjusted = adjustment.after(projection, wireframe.center());
            if (dragging && classificationMillis > SLOW_CLASSIFICATION_MILLIS) {
                paintUnclassified(g2, wireframe, adjusted, EDGE_COLOR, label);
            } else {
                long start = System.nanoTime();
                wireframe.pieces(adjusted.toViewer()); // kept by the wireframe for the drawing
                classificationMillis = (System.nanoTime() - start) / 1000000;
                paintWireframe(g2, wireframe, adjusted, EDGE_COLOR, label, hiddenShown, countsShown);
            }
        } finally {
            g2.dispose();
        }
    }

    /**
     * Draws {@code wireframe} into an area of the given size, with its hidden lines; also used
     * for exporting images.
     */
    static void paintWireframe(Graphics2D g, Wireframe wireframe, ViewDirection view, int width, int height,
            boolean hiddenShown) {
        paintWireframe(g, wireframe, OrthographicProjection.fit(view, wireframe.allPoints(), width, height, MARGIN),
                EDGE_COLOR, view.getLabel(), hiddenShown, false);
    }

    /**
     * Draws {@code wireframe} with {@code projection}: the visible pieces of the edges and
     * silhouette lines thick and solid in {@code edgeColor}, the hidden ones (if
     * {@code hiddenShown}) thin and dashed, placeholders dashed in orange, the number of faces
     * in front of each piece if {@code countsShown}, and {@code label},
     * if not {@code null}, at the top left.
     */
    static void paintWireframe(Graphics2D g, Wireframe wireframe, Projection projection, Color edgeColor,
            String label, boolean hiddenShown, boolean countsShown) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Stroke solid = new BasicStroke(VISIBLE_WIDTH);
        Stroke dashed = new BasicStroke(HIDDEN_WIDTH, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                new float[] {6f, 4f}, 0f);
        List<LinePiece> pieces = wireframe.pieces(projection.toViewer());
        // Hidden pieces first, so that one exactly behind a visible piece does not show.
        if (hiddenShown) {
            g.setStroke(dashed);
            Color lighter = lighter(edgeColor);
            for (LinePiece piece : pieces) {
                if (!piece.isVisible()) {
                    g.setColor(piece.getOccluders() == 1 ? edgeColor : lighter);
                    g.draw(toPath(piece.getPoints(), projection));
                }
            }
        }
        g.setColor(edgeColor);
        g.setStroke(solid);
        for (LinePiece piece : pieces) {
            if (piece.isVisible()) {
                g.draw(toPath(piece.getPoints(), projection));
            }
        }
        // Placeholders are drawn last, so that an edge lying on top of one cannot hide it.
        g.setColor(PLACEHOLDER_COLOR);
        g.setStroke(dashed);
        for (Polyline polyline : wireframe.getPolylines()) {
            if (polyline.isPlaceholder()) {
                g.draw(toPath(polyline.getPoints(), projection));
            }
        }
        if (countsShown) {
            Font font = g.getFont();
            paintCounts(g, pieces, projection, hiddenShown);
            g.setFont(font);
        }
        if (label != null) {
            g.setColor(Color.GRAY);
            g.drawString(label, 10, 20);
        }
    }

    /**
     * Draws the lines of {@code wireframe} without classifying them: every edge and silhouette
     * line solid, as if visible, placeholders dashed in orange, and no counts. Used while the
     * view is turned, for a solid whose classification is slow.
     */
    static void paintUnclassified(Graphics2D g, Wireframe wireframe, Projection projection, Color edgeColor,
            String label) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(edgeColor);
        g.setStroke(new BasicStroke(VISIBLE_WIDTH));
        for (Polyline line : wireframe.lines(projection.toViewer())) {
            g.draw(toPath(line.getPoints(), projection));
        }
        g.setColor(PLACEHOLDER_COLOR);
        g.setStroke(new BasicStroke(HIDDEN_WIDTH, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f,
                new float[] {6f, 4f}, 0f));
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

    /**
     * Writes the occluder count of each piece in small figures beside the middle of the piece on
     * the screen: on one side for visible pieces and on the other for hidden ones, so that a
     * hidden piece exactly behind a visible one does not put its figure on the same spot. Pieces
     * shorter than {@link #MIN_COUNTED_LENGTH} pixels on the screen are left out.
     */
    private static void paintCounts(Graphics2D g, List<LinePiece> pieces, Projection projection,
            boolean hiddenShown) {
        g.setFont(g.getFont().deriveFont(Font.PLAIN, COUNT_FONT_SIZE));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(COUNT_COLOR);
        for (LinePiece piece : pieces) {
            if (!piece.isVisible() && !hiddenShown) {
                continue;
            }
            double[] at = middle(piece.getPoints(), projection);
            if (at == null) {
                continue;
            }
            double side = piece.isVisible() ? COUNT_OFFSET : -COUNT_OFFSET;
            String text = String.valueOf(piece.getOccluders());
            double x = at[0] + side * at[2] - fm.stringWidth(text) / 2.0;
            double y = at[1] + side * at[3] + (fm.getAscent() - fm.getDescent()) / 2.0;
            g.drawString(text, (float) x, (float) y);
        }
    }

    /**
     * Returns {x, y, nx, ny}: the point halfway along the projected polyline, and the unit normal
     * of the segment there; or {@code null} if the polyline is shorter than
     * {@link #MIN_COUNTED_LENGTH} on the screen.
     */
    private static double[] middle(List<Vec3> points, Projection projection) {
        double[][] s = new double[points.size()][];
        double total = 0;
        for (int i = 0; i < s.length; i++) {
            s[i] = projection.toScreen(points.get(i));
            if (i > 0) {
                total += Math.hypot(s[i][0] - s[i - 1][0], s[i][1] - s[i - 1][1]);
            }
        }
        if (total < MIN_COUNTED_LENGTH) {
            return null;
        }
        double half = total / 2;
        for (int i = 1; i < s.length; i++) {
            double dx = s[i][0] - s[i - 1][0];
            double dy = s[i][1] - s[i - 1][1];
            double len = Math.hypot(dx, dy);
            if (len > 0 && (half <= len || i == s.length - 1)) {
                double t = Math.min(1, half / len);
                return new double[] {s[i - 1][0] + t * dx, s[i - 1][1] + t * dy, -dy / len, dx / len};
            }
            half -= len;
        }
        return null;
    }

    /** Returns the label of a turned view, e.g. {@code Free (0.58, -0.12, 0.81)}: its direction toward the viewer. */
    static String freeLabel(ViewAxes axes) {
        Vec3 d = axes.getToViewer();
        // Adding 0.0 turns -0.0 into 0.0; rounding first avoids "-0.00".
        return String.format(Locale.ROOT, "Free (%.2f, %.2f, %.2f)", round2(d.getX()), round2(d.getY()),
                round2(d.getZ()));
    }

    private static double round2(double x) {
        return Math.round(x * 100) / 100.0 + 0.0;
    }

    /** Returns {@code c} mixed half and half with white. */
    static Color lighter(Color c) {
        return new Color((c.getRed() + 255) / 2, (c.getGreen() + 255) / 2, (c.getBlue() + 255) / 2);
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
