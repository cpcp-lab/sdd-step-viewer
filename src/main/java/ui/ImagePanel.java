package ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.JPanel;

import render.Adjustment;
import render.CameraProjection;
import render.Wireframe;

/**
 * Shows an image scaled to fit the panel (inside its border), keeping its aspect ratio and
 * centered, or a message if there is none. A wireframe can be drawn over the image, with
 * the camera that made the image.
 */
public class ImagePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    static final Color OVERLAY_COLOR = new Color(230, 0, 0);

    private BufferedImage image;
    private String message = "";
    private Wireframe overlay;
    private CameraProjection overlayCamera;
    private Adjustment adjustment = Adjustment.NONE;

    public ImagePanel() {
        setBackground(Color.WHITE);
    }

    /** Shows {@code image}; if it is {@code null}, shows {@code message} instead. */
    public void setImage(BufferedImage image, String message) {
        this.image = image;
        this.message = message == null ? "" : message;
        repaint();
    }

    /**
     * Draws {@code wireframe} over the image with {@code camera}, whose image size should be
     * the image's; {@code null} for either removes the overlay.
     */
    public void setOverlay(Wireframe wireframe, CameraProjection camera) {
        this.overlay = wireframe;
        this.overlayCamera = camera;
        repaint();
    }

    /** Moves the overlaid model by {@code adjustment} (about the center of its bounding box). */
    public void setAdjustment(Adjustment adjustment) {
        this.adjustment = adjustment;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Insets in = getInsets();
        int width = getWidth() - in.left - in.right;
        int height = getHeight() - in.top - in.bottom;
        Graphics2D g2 = (Graphics2D) g.create(in.left, in.top, width, height);
        try {
            if (image == null) {
                g2.setColor(Color.GRAY);
                g2.drawString(message, 10, 20);
                return;
            }
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            // The same placement as CameraProjection.placed, so that an overlay lies on the image.
            double scale = Math.min((double) width / image.getWidth(), (double) height / image.getHeight());
            int w = (int) Math.round(image.getWidth() * scale);
            int h = (int) Math.round(image.getHeight() * scale);
            g2.drawImage(image, (width - w) / 2, (height - h) / 2, w, h, null);
            if (overlay != null && overlayCamera != null) {
                WireframePanel.paintWireframe(g2, overlay,
                        adjustment.after(overlayCamera.placed(width, height), overlay.center()), OVERLAY_COLOR, null);
            }
        } finally {
            g2.dispose();
        }
    }
}
