package step.model;

import geom.Vec3;

/** {@code POINT}: a location in space. */
public abstract class Point extends GeometricRepresentationItem {

    protected Point(int id, String name) {
        super(id, name);
    }

    /** Returns the coordinates of the point. */
    public abstract Vec3 toVec3();
}
