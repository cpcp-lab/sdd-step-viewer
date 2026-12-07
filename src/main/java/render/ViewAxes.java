package render;

import geom.Vec3;

/**
 * The screen axes of a view, in model coordinates: {@code right}, the direction that points
 * right on the screen, and {@code up}, the direction that points up. They are orthonormal, and
 * the viewer looks along {@code -(right × up)}. A view of any direction is given this way; the
 * fixed views of {@link ViewDirection} are particular values.
 *
 * <p>Instances are immutable: the rotations return new axes.</p>
 */
public final class ViewAxes {

    /** Vectors shorter than this are taken as zero. */
    private static final double MIN_LENGTH = 1e-12;

    private final Vec3 right;
    private final Vec3 up;

    /**
     * Makes the axes orthonormal: {@code right} is normalized, and {@code up} is made
     * perpendicular to it and normalized (Gram–Schmidt).
     *
     * @throws IllegalArgumentException if a vector is zero, or the two are parallel
     */
    public ViewAxes(Vec3 right, Vec3 up) {
        double rightLength = right.length();
        if (!(rightLength > MIN_LENGTH)) {
            throw new IllegalArgumentException("zero right vector: " + right);
        }
        Vec3 r = right.scale(1 / rightLength);
        Vec3 u = up.sub(r.scale(up.dot(r)));
        double upLength = u.length();
        if (!(upLength > MIN_LENGTH * Math.max(1, up.length()))) {
            throw new IllegalArgumentException("up " + up + " is zero or parallel to right " + right);
        }
        this.right = r;
        this.up = u.scale(1 / upLength);
    }

    /** Returns the model direction that points right on the screen (unit vector). */
    public Vec3 getRight() {
        return right;
    }

    /** Returns the model direction that points up on the screen (unit vector). */
    public Vec3 getUp() {
        return up;
    }

    /** Returns the unit vector from the model toward the viewer: {@code right × up}. */
    public Vec3 getToViewer() {
        return right.cross(up);
    }

    /**
     * Returns these axes turned about {@code axis} by {@code angle} radians (right-handed),
     * made orthonormal again so that rounding errors do not build up over many rotations.
     *
     * @throws IllegalArgumentException if {@code axis} is zero
     */
    public ViewAxes rotated(Vec3 axis, double angle) {
        double length = axis.length();
        if (!(length > MIN_LENGTH)) {
            throw new IllegalArgumentException("zero rotation axis: " + axis);
        }
        Vec3 k = axis.scale(1 / length);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new ViewAxes(rotate(right, k, cos, sin), rotate(up, k, cos, sin));
    }

    /** Rodrigues' formula: v cos θ + (k × v) sin θ + k (k · v)(1 − cos θ), for a unit k. */
    private static Vec3 rotate(Vec3 v, Vec3 k, double cos, double sin) {
        return v.scale(cos).add(k.cross(v).scale(sin)).add(k.scale(k.dot(v) * (1 - cos)));
    }

    /**
     * Returns the axes after a mouse drag that turns the solid with the mouse: by
     * {@code horizontal} radians about the screen's up axis (positive: the front of the solid
     * moves right), then by {@code vertical} radians about the screen's right axis (positive:
     * the front moves down, as the screen's y axis points down). Turning the solid by θ is
     * turning the axes by −θ.
     */
    public ViewAxes turned(double horizontal, double vertical) {
        ViewAxes a = horizontal == 0 ? this : rotated(up, -horizontal);
        return vertical == 0 ? a : a.rotated(a.right, -vertical);
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof ViewAxes)) {
            return false;
        }
        ViewAxes a = (ViewAxes) o;
        return right.equals(a.right) && up.equals(a.up);
    }

    @Override
    public int hashCode() {
        return 31 * right.hashCode() + up.hashCode();
    }

    @Override
    public String toString() {
        return "ViewAxes[right=" + right + ", up=" + up + "]";
    }
}
