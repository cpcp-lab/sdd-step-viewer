package step.model;

import geom.Frame3;
import geom.Vec3;

/** {@code PLANE}: S(u, v) = o + u · x + v · y. The normal is z. */
public class Plane extends ElementarySurface {

    /** A line is parallel to the plane if the cosine of its angle with the normal is below this. */
    static final double PARALLEL = 1e-12;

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

    /** Returns the one point where the line meets the plane, or none if it is parallel to it. */
    @Override
    public double[] intersect(Vec3 origin, Vec3 direction) {
        Frame3 f = frame();
        double denom = direction.dot(f.getZ());
        if (Math.abs(denom) <= PARALLEL * direction.length()) {
            return new double[0];
        }
        return new double[] {f.getOrigin().sub(origin).dot(f.getZ()) / denom};
    }

    @Override
    public String getStepType() {
        return "PLANE";
    }
}
