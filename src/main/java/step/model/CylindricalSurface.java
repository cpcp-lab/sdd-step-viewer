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

    /** Returns {u, v}: u is the angle from the frame's x axis, in [0, 2π); v the height along the axis. */
    @Override
    public double[] parameterOf(Vec3 p) {
        Vec3 local = frame().toLocal(p);
        double u = Math.atan2(local.getY(), local.getX());
        if (u < 0) {
            u += 2 * Math.PI;
        }
        if (u >= 2 * Math.PI) {
            u = 0;
        }
        return new double[] {u, local.getZ()};
    }

    @Override
    public double period() {
        return 2 * Math.PI;
    }

    /**
     * Returns the two angles u where the normal cos u · x + sin u · y is perpendicular to
     * {@code toViewer}, or none if {@code toViewer} is parallel to the axis (relative tolerance
     * 1e-12).
     */
    @Override
    public double[] silhouetteRulings(Vec3 toViewer) {
        Frame3 f = frame();
        double a = toViewer.dot(f.getX());
        double b = toViewer.dot(f.getY());
        if (Math.hypot(a, b) <= 1e-12 * toViewer.length()) {
            return new double[0];
        }
        double u = Math.atan2(-a, b);
        if (u < 0) {
            u += 2 * Math.PI;
        }
        double w = u + Math.PI;
        if (w >= 2 * Math.PI) {
            w -= 2 * Math.PI;
        }
        return new double[] {Math.min(u, w), Math.max(u, w)};
    }

    @Override
    public String getStepType() {
        return "CYLINDRICAL_SURFACE";
    }
}
