package step.model;

import geom.Vec3;

/** Builds model objects directly for unit tests. Every object gets id 0. */
final class Shapes {

    private Shapes() {
    }

    static CartesianPoint point(double x, double y, double z) {
        return new CartesianPoint(0, "", new Vec3(x, y, z));
    }

    static Direction direction(double x, double y, double z) {
        return new Direction(0, "", new Vec3(x, y, z));
    }

    static Axis2Placement3D placement(Vec3 origin, Vec3 axis, Vec3 ref) {
        return new Axis2Placement3D(0, "", new CartesianPoint(0, "", origin),
                axis == null ? null : new Direction(0, "", axis), ref == null ? null : new Direction(0, "", ref));
    }

    /** A frame tilted about all three axes, at (1, 2, 3). */
    static Axis2Placement3D tilted() {
        return placement(new Vec3(1, 2, 3), new Vec3(1, 2, 2), new Vec3(2, -1, 0));
    }

    static VertexPoint vertex(Vec3 p) {
        return new VertexPoint(0, "", new CartesianPoint(0, "", p));
    }

    static Line line(Vec3 p, Vec3 dir, double magnitude) {
        return new Line(0, "", new CartesianPoint(0, "", p), new Vector(0, "", new Direction(0, "", dir), magnitude));
    }

    /** A circle of radius r about the z axis through the origin, with x as reference direction. */
    static Circle circleXY(double r) {
        return new Circle(0, "", placement(Vec3.ZERO, Vec3.Z, Vec3.X), r);
    }
}
