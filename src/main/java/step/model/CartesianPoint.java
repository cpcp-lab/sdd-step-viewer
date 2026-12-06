package step.model;

import geom.Vec3;

/** {@code CARTESIAN_POINT}: a point given by its coordinates. Only 3D points are built. */
public class CartesianPoint extends Point {

    private final Vec3 coordinates;

    public CartesianPoint(int id, String name, Vec3 coordinates) {
        super(id, name);
        this.coordinates = coordinates;
    }

    @Override
    public Vec3 toVec3() {
        return coordinates;
    }

    @Override
    public String getStepType() {
        return "CARTESIAN_POINT";
    }
}
