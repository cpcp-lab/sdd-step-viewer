package step.model;

import geom.Frame3;
import geom.Vec3;

/** {@code CONIC}: a curve defined in the local frame of its {@code position}. */
public abstract class Conic extends Curve {

    private final Axis2Placement3D position;

    protected Conic(int id, String name, Axis2Placement3D position) {
        super(id, name);
        this.position = position;
    }

    public Axis2Placement3D getPosition() {
        return position;
    }

    /** Returns the local frame of the conic. */
    protected Frame3 frame() {
        return position.toFrame();
    }

    /** Returns the angle of {@code p} about the frame's z axis, measured from x, in [0, 2π). */
    protected double angleOf(Vec3 p) {
        Vec3 local = frame().toLocal(p);
        double t = Math.atan2(local.getY(), local.getX());
        return t < 0 ? t + 2 * Math.PI : t;
    }

    @Override
    public boolean isPeriodic() {
        return true;
    }

    @Override
    public double period() {
        return 2 * Math.PI;
    }
}
