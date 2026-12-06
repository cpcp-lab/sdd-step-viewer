package render;

import geom.Vec3;

/**
 * The standard viewing directions. Each value gives the screen axes: {@code right} and
 * {@code up} as vectors in model coordinates. The viewer looks along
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
    private final Vec3 right;
    private final Vec3 up;

    private ViewDirection(String label, Vec3 right, Vec3 up) {
        this.label = label;
        this.right = right.normalize();
        this.up = up.normalize();
    }

    /** Returns a short label for buttons, e.g. {@code +X}. */
    public String getLabel() {
        return label;
    }

    /** Returns the model direction that points right on the screen (unit vector). */
    public Vec3 getRight() {
        return right;
    }

    /** Returns the model direction that points up on the screen (unit vector). */
    public Vec3 getUp() {
        return up;
    }

    /** Returns the unit vector from the model toward the viewer. */
    public Vec3 getToViewer() {
        return right.cross(up);
    }
}
