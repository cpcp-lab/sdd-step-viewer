package step.model;

import geom.Vec3;

/** {@code SURFACE}: a parametric surface S(u, v) in 3D. */
public abstract class Surface extends GeometricRepresentationItem {

    protected Surface(int id, String name) {
        super(id, name);
    }

    /** Returns the point S(u, v). */
    public abstract Vec3 evaluate(double u, double v);

    /** Returns the unit normal of the surface at (u, v). */
    public abstract Vec3 normal(double u, double v);

    /** Returns the distance from {@code p} to the surface. */
    public abstract double distanceTo(Vec3 p);
}
