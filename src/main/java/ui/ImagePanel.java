package ui;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import javax.swing.JPanel;

/**
 * Shows an image scaled to fit the panel (inside its border), keeping its aspect ratio and
 * centered, or a message if there is none. The placement is the same as
 * {@code CameraProjection.placed}, so that a wireframe drawn with the image's camera in a
 * panel of the same size lies where the image would.
 */
public class ImagePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private BufferedImage image;
    private String message = "";

    public ImagePanel() {
        setBackground(Color.WHITE);
    }

    /** Shows {@code image}; if it is {@code null}, shows {@code message} instead. */
    public void setImage(BufferedImage image, String message) {
        this.image = image;
        this.message = message == null ? "" : message;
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
            // The same placement as CameraProjection.placed.
            double scale = Math.min((double) width / image.getWidth(), (double) height / image.getHeight());
            int w = (int) Math.round(image.getWidth() * scale);
            int h = (int) Math.round(image.getHeight() * scale);
            g2.drawImage(image, (width - w) / 2, (height - h) / 2, w, h, null);
        } finally {
            g2.dispose();
        }
    }
}
