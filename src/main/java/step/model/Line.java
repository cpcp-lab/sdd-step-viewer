package step.model;

import geom.Vec3;

/** {@code LINE}: C(t) = pnt + t · dir, where dir includes the magnitude of the {@code VECTOR}. */
public class Line extends Curve {

    private final CartesianPoint pnt;
    private final Vector dir;
    private final Vec3 origin;
    private final Vec3 direction;

    public Line(int id, String name, CartesianPoint pnt, Vector dir) {
        super(id, name);
        this.pnt = pnt;
        this.dir = dir;
        this.origin = pnt.toVec3();
        this.direction = dir.toVec3();
    }

    public CartesianPoint getPnt() {
        return pnt;
    }

    public Vector getDir() {
        return dir;
    }

    @Override
    public Vec3 evaluate(double t) {
        return origin.add(direction.scale(t));
    }

    @Override
    public double parameterOf(Vec3 p) {
        return p.sub(origin).dot(direction) / direction.dot(direction);
    }

    @Override
    public boolean isStraight() {
        return true;
    }

    @Override
    public String getStepType() {
        return "LINE";
    }
}
