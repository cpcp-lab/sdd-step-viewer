package step.model;

import geom.Frame3;
import geom.Vec3;

/**
 * {@code AXIS2_PLACEMENT_3D}: a local coordinate system. {@code axis} gives the z axis, and
 * {@code refDirection}, projected onto the plane normal to z, gives the x axis. Both are
 * optional; the defaults are (0,0,1) and (1,0,0).
 */
public class Axis2Placement3D extends Placement {

    private final Direction axis;
    private final Direction refDirection;
    private Frame3 frame;

    /**
     * @param axis the z axis, or {@code null} if unset
     * @param refDirection the reference direction for x, or {@code null} if unset
     */
    public Axis2Placement3D(int id, String name, CartesianPoint location, Direction axis, Direction refDirection) {
        super(id, name, location);
        this.axis = axis;
        this.refDirection = refDirection;
    }

    /** Returns the axis, or {@code null} if it is unset. */
    public Direction getAxis() {
        return axis;
    }

    /** Returns the reference direction, or {@code null} if it is unset. */
    public Direction getRefDirection() {
        return refDirection;
    }

    /** Returns the frame defined by this placement. */
    public Frame3 toFrame() {
        if (frame == null) {
            Vec3 z = axis == null ? Vec3.Z : axis.getDirectionRatios();
            Vec3 x = refDirection == null ? defaultRefDirection(z) : refDirection.getDirectionRatios();
            frame = Frame3.of(getLocation().toVec3(), z, x);
        }
        return frame;
    }

    /**
     * Returns (1,0,0), or (0,0,1) if the axis is parallel to x, following the default of
     * ISO 10303-42 ({@code build_axes}).
     */
    private static Vec3 defaultRefDirection(Vec3 z) {
        Vec3 zn = z.normalize();
        return Math.abs(zn.getX()) > 1 - 1e-12 ? Vec3.Z : Vec3.X;
    }

    @Override
    public String getStepType() {
        return "AXIS2_PLACEMENT_3D";
    }
}
