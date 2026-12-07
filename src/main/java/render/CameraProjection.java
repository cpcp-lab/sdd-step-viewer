package render;

import geom.Vec3;

/**
 * An orthographic projection given by a camera: a 4×4 view matrix (model to camera
 * coordinates, as made by a "look at" function), a 4×4 orthographic projection matrix (camera
 * to normalized device coordinates in [-1, 1]), and the size of the image in pixels. This is
 * how the dataset describes its renderings ({@code views/index.json}), so a wireframe
 * drawn with this projection lies exactly on the dataset image.
 *
 * <p>{@link #toScreen} returns continuous image coordinates: (0, 0) is the top left corner
 * of the image and ({@code width}, {@code height}) the bottom right one. The center of pixel
 * (i, j) is at (i + 0.5, j + 0.5); the dataset's convention "pixel centers" numbers pixels by
 * their centers, which is these coordinates minus 0.5.</p>
 *
 * <p>The image can be shown scaled and moved inside a larger area: see {@link #placed}.</p>
 */
public class CameraProjection implements Projection {

    private final double[][] view;
    private final double[][] projection;
    private final int width;
    private final int height;
    private final double scale;
    private final double offsetX;
    private final double offsetY;

    /**
     * @param view the view matrix, 4 rows of 4 (only the first 3 rows are used)
     * @param projection the projection matrix, 4 rows of 4 (only the first 2 rows are used,
     *        since the projection is orthographic)
     */
    public CameraProjection(double[][] view, double[][] projection, int width, int height) {
        this(copy(view), copy(projection), width, height, 1, 0, 0);
    }

    private CameraProjection(double[][] view, double[][] projection, int width, int height, double scale,
            double offsetX, double offsetY) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("image size must be positive: " + width + " x " + height);
        }
        this.view = view;
        this.projection = projection;
        this.width = width;
        this.height = height;
        this.scale = scale;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
    }

    private static double[][] copy(double[][] m) {
        if (m.length < 3) {
            throw new IllegalArgumentException("a matrix needs at least 3 rows");
        }
        double[][] c = new double[m.length][];
        for (int i = 0; i < m.length; i++) {
            if (m[i].length != 4) {
                throw new IllegalArgumentException("matrix row " + i + " has " + m[i].length + " columns, not 4");
            }
            c[i] = m[i].clone();
        }
        return c;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /**
     * Returns the scale at which an image of this size fits into an {@code areaWidth} ×
     * {@code areaHeight} area, keeping its aspect ratio.
     */
    public double fitScale(int areaWidth, int areaHeight) {
        return Math.min((double) areaWidth / width, (double) areaHeight / height);
    }

    /**
     * Returns this projection for the image scaled to fit into an {@code areaWidth} ×
     * {@code areaHeight} area and centered in it, the way {@code ui.ImagePanel} shows it.
     */
    public CameraProjection placed(int areaWidth, int areaHeight) {
        double s = fitScale(areaWidth, areaHeight);
        double w = Math.round(width * s);
        double h = Math.round(height * s);
        return new CameraProjection(view, projection, width, height, s, Math.floor((areaWidth - w) / 2),
                Math.floor((areaHeight - h) / 2));
    }

    /**
     * Returns the camera's screen axes: the first two rows of the view matrix, which are the
     * camera's x and y axes in model coordinates (made orthonormal, see {@link ViewAxes}).
     */
    public ViewAxes getAxes() {
        return new ViewAxes(new Vec3(view[0][0], view[0][1], view[0][2]),
                new Vec3(view[1][0], view[1][1], view[1][2]));
    }

    /** Returns the camera's z axis (the third row of the view matrix), which points toward the viewer. */
    @Override
    public Vec3 toViewer() {
        return new Vec3(view[2][0], view[2][1], view[2][2]).normalize();
    }

    @Override
    public double[] toScreen(Vec3 p) {
        double cx = row(view[0], p);
        double cy = row(view[1], p);
        double cz = row(view[2], p);
        double nx = projection[0][0] * cx + projection[0][1] * cy + projection[0][2] * cz + projection[0][3];
        double ny = projection[1][0] * cx + projection[1][1] * cy + projection[1][2] * cz + projection[1][3];
        double x = (nx + 1) / 2 * width;
        double y = (1 - ny) / 2 * height;
        return new double[] {offsetX + scale * x, offsetY + scale * y};
    }

    private static double row(double[] r, Vec3 p) {
        return r[0] * p.getX() + r[1] * p.getY() + r[2] * p.getZ() + r[3];
    }
}
