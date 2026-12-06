package step.model;

import geom.Vec3;

/** {@code VECTOR}: a direction with a magnitude. */
public class Vector extends GeometricRepresentationItem {

    private final Direction orientation;
    private final double magnitude;

    public Vector(int id, String name, Direction orientation, double magnitude) {
        super(id, name);
        this.orientation = orientation;
        this.magnitude = magnitude;
    }

    public Direction getOrientation() {
        return orientation;
    }

    public double getMagnitude() {
        return magnitude;
    }

    /** Returns the vector: the unit direction times the magnitude. */
    public Vec3 toVec3() {
        return orientation.toUnitVec3().scale(magnitude);
    }

    @Override
    public String getStepType() {
        return "VECTOR";
    }
}
