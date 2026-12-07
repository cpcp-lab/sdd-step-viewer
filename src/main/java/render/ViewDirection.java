package render;

import geom.Vec3;

/**
 * The fixed viewing directions: constants of {@link ViewAxes}. Each value gives the screen
 * axes: {@code right} and {@code up} as vectors in model coordinates. The viewer looks along
 * {@code -(right × up)}, i.e. from the side named by the value.
 *
 * <p>The six axis views use the same screen axes as the dataset's renderings of each part
 * ({@code parts/<id>/views/index.json}, {@code view_002} to {@code view_007}). The dataset's
 * isometric view ({@code view_001}) is taken along the axes of each part's oriented
 * bounding box instead, so {@link #ISOMETRIC} here is the standard view from (1, 1, 1).</p>
 */
public enum ViewDirection {

    ISOMETRIC("Isometric", new Vec3(-1, 1, 0), new Vec3(-1, -1, 2)),
    POS_X("+X", Vec3.Y, Vec3.Z),
    NEG_X("-X", Vec3.Y.negate(), Vec3.Z),
    POS_Y("+Y", Vec3.X.negate(), Vec3.Z),
    NEG_Y("-Y", Vec3.X, Vec3.Z),
    POS_Z("+Z", Vec3.X, Vec3.Y),
    NEG_Z("-Z", Vec3.X.negate(), Vec3.Y);

    private final String label;
    private final ViewAxes axes;

    private ViewDirection(String label, Vec3 right, Vec3 up) {
        this.label = label;
        this.axes = new ViewAxes(right, up);
    }

    /** Returns a short label for buttons, e.g. {@code +X}. */
    public String getLabel() {
        return label;
    }

    /** Returns the screen axes of this view. */
    public ViewAxes getAxes() {
        return axes;
    }

    /** Returns the model direction that points right on the screen (unit vector). */
    public Vec3 getRight() {
        return axes.getRight();
    }

    /** Returns the model direction that points up on the screen (unit vector). */
    public Vec3 getUp() {
        return axes.getUp();
    }

    /** Returns the unit vector from the model toward the viewer. */
    public Vec3 getToViewer() {
        return axes.getToViewer();
    }
}
