package step.model;

import geom.Vec3;

/** {@code DIRECTION}: a direction given by its ratios, which need not have length 1. */
public class Direction extends GeometricRepresentationItem {

    private final Vec3 ratios;

    public Direction(int id, String name, Vec3 ratios) {
        super(id, name);
        this.ratios = ratios;
    }

    /** Returns the direction ratios as written in the file. */
    public Vec3 getDirectionRatios() {
        return ratios;
    }

    /** Returns the direction as a unit vector. */
    public Vec3 toUnitVec3() {
        return ratios.normalize();
    }

    @Override
    public String getStepType() {
        return "DIRECTION";
    }
}
