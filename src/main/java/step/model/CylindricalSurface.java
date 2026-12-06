package step.model;

import geom.Frame3;
import geom.Vec3;

/** {@code CYLINDRICAL_SURFACE}: S(u, v) = o + r (cos u · x + sin u · y) + v · z. The normal points away from the axis. */
public class CylindricalSurface extends ElementarySurface {

    private final double radius;

    public CylindricalSurface(int id, String name, Axis2Placement3D position, double radius) {
        super(id, name, position);
        this.radius = radius;
    }

    public double getRadius() {
        return radius;
    }

    @Override
    public Vec3 evaluate(double u, double v) {
        return frame().toGlobal(radius * Math.cos(u), radius * Math.sin(u), v);
    }

    @Override
    public Vec3 normal(double u, double v) {
        Frame3 f = frame();
        return f.getX().scale(Math.cos(u)).add(f.getY().scale(Math.sin(u)));
    }

    @Override
    public double distanceTo(Vec3 p) {
        Vec3 local = frame().toLocal(p);
        double rho = Math.sqrt(local.getX() * local.getX() + local.getY() * local.getY());
        return Math.abs(rho - radius);
    }

    @Override
    public String getStepType() {
        return "CYLINDRICAL_SURFACE";
    }
}
