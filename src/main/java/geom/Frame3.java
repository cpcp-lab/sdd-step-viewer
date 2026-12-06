package geom;

/**
 * An orthonormal, right-handed coordinate frame: an origin and three unit axes.
 *
 * <p>STEP surfaces and conics are defined in a local frame given by an
 * {@code AXIS2_PLACEMENT_3D}. This class converts between that frame and the global one.</p>
 */
public final class Frame3 {

    /** The global frame. */
    public static final Frame3 GLOBAL = new Frame3(Vec3.ZERO, Vec3.X, Vec3.Y, Vec3.Z);

    private final Vec3 origin;
    private final Vec3 x;
    private final Vec3 y;
    private final Vec3 z;

    private Frame3(Vec3 origin, Vec3 x, Vec3 y, Vec3 z) {
        this.origin = origin;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    /**
     * Creates a frame from an origin, a z axis, and a reference direction for x.
     * The reference direction need not be orthogonal to z: it is projected onto the plane
     * normal to z, as {@code AXIS2_PLACEMENT_3D} specifies. Neither vector needs to be a
     * unit vector.
     *
     * @throws IllegalArgumentException if {@code axis} is zero, or {@code refDirection} is
     *         parallel to it
     */
    public static Frame3 of(Vec3 origin, Vec3 axis, Vec3 refDirection) {
        Vec3 z = axis.normalize();
        Vec3 xp = refDirection.sub(z.scale(refDirection.dot(z)));
        if (xp.length() < 1e-12 * Math.max(1.0, refDirection.length())) {
            throw new IllegalArgumentException("reference direction " + refDirection
                    + " is parallel to the axis " + axis);
        }
        Vec3 x = xp.normalize();
        Vec3 y = z.cross(x);
        return new Frame3(origin, x, y, z);
    }

    public Vec3 getOrigin() {
        return origin;
    }

    public Vec3 getX() {
        return x;
    }

    public Vec3 getY() {
        return y;
    }

    public Vec3 getZ() {
        return z;
    }

    /** Converts local coordinates (a, b, c) to the global point origin + a x + b y + c z. */
    public Vec3 toGlobal(double a, double b, double c) {
        return origin.add(x.scale(a)).add(y.scale(b)).add(z.scale(c));
    }

    /** Converts a point given in local coordinates to global coordinates. */
    public Vec3 toGlobal(Vec3 local) {
        return toGlobal(local.getX(), local.getY(), local.getZ());
    }

    /** Converts a global point to local coordinates. */
    public Vec3 toLocal(Vec3 global) {
        Vec3 d = global.sub(origin);
        return new Vec3(d.dot(x), d.dot(y), d.dot(z));
    }

    @Override
    public String toString() {
        return "Frame3[origin=" + origin + ", x=" + x + ", y=" + y + ", z=" + z + "]";
    }
}
