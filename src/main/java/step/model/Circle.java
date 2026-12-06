package step.model;

import geom.Frame3;
import geom.Vec3;

/**
 * {@code CIRCLE}: C(t) = c + r (cos t · x + sin t · y) in the frame of its position. The
 * parameter t is an angle in radians, and the curve runs counterclockwise about z.
 */
public class Circle extends Conic {

    private final double radius;

    public Circle(int id, String name, Axis2Placement3D position, double radius) {
        super(id, name, position);
        this.radius = radius;
    }

    public double getRadius() {
        return radius;
    }

    @Override
    public Vec3 evaluate(double t) {
        Frame3 f = frame();
        return f.toGlobal(radius * Math.cos(t), radius * Math.sin(t), 0);
    }

    @Override
    public double parameterOf(Vec3 p) {
        return angleOf(p);
    }

    @Override
    public String getStepType() {
        return "CIRCLE";
    }
}
