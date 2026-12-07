package step.model;

import geom.Frame3;
import geom.Vec3;

/**
 * {@code ELLIPSE}: C(t) = c + a cos t · x + b sin t · y in the frame of its position, with
 * a = {@code semiAxis1} along x and b = {@code semiAxis2} along y. The parameter t is an
 * angle in radians (not the polar angle of the point), and the curve runs counterclockwise
 * about z.
 */
public class Ellipse extends Conic {

    private final double semiAxis1;
    private final double semiAxis2;

    /** @throws IllegalArgumentException if a semi-axis is not positive */
    public Ellipse(int id, String name, Axis2Placement3D position, double semiAxis1, double semiAxis2) {
        super(id, name, position);
        if (!(semiAxis1 > 0) || !(semiAxis2 > 0)) {
            throw new IllegalArgumentException("semi-axes must be positive: " + semiAxis1 + ", " + semiAxis2);
        }
        this.semiAxis1 = semiAxis1;
        this.semiAxis2 = semiAxis2;
    }

    public double getSemiAxis1() {
        return semiAxis1;
    }

    public double getSemiAxis2() {
        return semiAxis2;
    }

    @Override
    public Vec3 evaluate(double t) {
        Frame3 f = frame();
        return f.toGlobal(semiAxis1 * Math.cos(t), semiAxis2 * Math.sin(t), 0);
    }

    /**
     * Returns t = atan2(y / b, x / a), in [0, 2π), for the local coordinates (x, y) of
     * {@code p}: exact for a point on the ellipse, and the parameter of the point in the same
     * direction from the center (after scaling) for any other.
     */
    @Override
    public double parameterOf(Vec3 p) {
        Vec3 local = frame().toLocal(p);
        double t = Math.atan2(local.getY() / semiAxis2, local.getX() / semiAxis1);
        return t < 0 ? t + 2 * Math.PI : t;
    }

    @Override
    public String getStepType() {
        return "ELLIPSE";
    }
}
