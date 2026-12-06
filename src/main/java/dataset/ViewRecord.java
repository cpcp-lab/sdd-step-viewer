package dataset;

/**
 * One rendering of a part in the dataset: a record of {@code parts/<id>/views/index.json}.
 * It gives the image file and the camera with which the image was made.
 */
public final class ViewRecord {

    private final String viewId;
    private final String pngPath;
    private final String viewRole;
    private final String viewDirectionFrame;
    private final int width;
    private final int height;
    private final double[][] viewMatrix;
    private final double[][] projectionMatrix;

    public ViewRecord(String viewId, String pngPath, String viewRole, String viewDirectionFrame, int width,
            int height, double[][] viewMatrix, double[][] projectionMatrix) {
        this.viewId = viewId;
        this.pngPath = pngPath;
        this.viewRole = viewRole;
        this.viewDirectionFrame = viewDirectionFrame;
        this.width = width;
        this.height = height;
        this.viewMatrix = viewMatrix;
        this.projectionMatrix = projectionMatrix;
    }

    /** For example {@code view_001}. */
    public String getViewId() {
        return viewId;
    }

    /** The image file, relative to the part's directory, for example {@code views/view_001.png}. */
    public String getPngPath() {
        return pngPath;
    }

    /** One of {@code isometric}, {@code positive_x}, ... {@code negative_z}. */
    public String getViewRole() {
        return viewRole;
    }

    /** {@code exported_body} (the model's axes) or {@code obb_axes} (the bounding box's axes). */
    public String getViewDirectionFrame() {
        return viewDirectionFrame;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /** The view matrix, 4 rows of 4; a copy. */
    public double[][] getViewMatrix() {
        return copy(viewMatrix);
    }

    /** The orthographic projection matrix, 4 rows of 4; a copy. */
    public double[][] getProjectionMatrix() {
        return copy(projectionMatrix);
    }

    private static double[][] copy(double[][] m) {
        double[][] c = new double[m.length][];
        for (int i = 0; i < m.length; i++) {
            c[i] = m[i].clone();
        }
        return c;
    }
}
