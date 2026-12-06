package step.model;

import geom.Frame3;
import geom.Vec3;

/** {@code PLANE}: S(u, v) = o + u · x + v · y. The normal is z. */
public class Plane extends ElementarySurface {

    public Plane(int id, String name, Axis2Placement3D position) {
        super(id, name, position);
    }

    @Override
    public Vec3 evaluate(double u, double v) {
        return frame().toGlobal(u, v, 0);
    }

    @Override
    public Vec3 normal(double u, double v) {
        return frame().getZ();
    }

    @Override
    public double distanceTo(Vec3 p) {
        Frame3 f = frame();
        return Math.abs(p.sub(f.getOrigin()).dot(f.getZ()));
    }

    @Override
    public double[] parameterOf(Vec3 p) {
        Vec3 local = frame().toLocal(p);
        return new double[] {local.getX(), local.getY()};
    }

    @Override
    public String getStepType() {
        return "PLANE";
    }
}
