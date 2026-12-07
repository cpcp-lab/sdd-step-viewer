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

    /**
     * Returns the points where the line meets the cylinder: the roots of a quadratic, none,
     * one (a tangent line), or two. A line parallel to the axis (sine of the angle below
     * 1e-12) meets it nowhere, even if it lies on the cylinder.
     */
    @Override
    public double[] intersect(Vec3 origin, Vec3 direction) {
        Frame3 f = frame();
        Vec3 p = origin.sub(f.getOrigin());
        double px = p.dot(f.getX());
        double py = p.dot(f.getY());
        double dx = direction.dot(f.getX());
        double dy = direction.dot(f.getY());
        double a = dx * dx + dy * dy;
        if (a <= 1e-24 * direction.dot(direction)) {
            return new double[0];
        }
        // a t^2 + 2 b t + c = 0
        double b = px * dx + py * dy;
        double c = px * px + py * py - radius * radius;
        double disc = b * b - a * c;
        if (disc < 0) {
            return new double[0];
        }
        if (disc == 0) {
            return new double[] {-b / a};
        }
        // The stable form: q has no cancellation, and the other root is c / q.
        double q = b >= 0 ? -(b + Math.sqrt(disc)) : -(b - Math.sqrt(disc));
        double t1 = q / a;
        double t2 = c / q;
        return t1 < t2 ? new double[] {t1, t2} : new double[] {t2, t1};
    }

    @Override
    public String getStepType() {
        return "CYLINDRICAL_SURFACE";
    }
}
