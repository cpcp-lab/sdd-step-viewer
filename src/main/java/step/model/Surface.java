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

    /**
     * Returns the parameters {u, v} of {@code p}, a point on the surface (for a point off the
     * surface: of a nearby point on it). If u is periodic, it is in [0, {@link #period()}).
     */
    public abstract double[] parameterOf(Vec3 p);

    /** Returns the period of u, or 0 if u is not periodic. */
    public double period() {
        return 0;
    }

    /**
     * Returns the values of u whose rulings (the lines or curves of constant u) are silhouettes
     * when the surface is seen from {@code toViewer}: along them the surface normal is
     * perpendicular to the viewing direction. The default is none, which is right for a plane;
     * a surface type whose silhouettes are not rulings of constant u also returns none.
     *
     * @param toViewer the direction from the surface toward the viewer (need not be unit)
     */
    public double[] silhouetteRulings(Vec3 toViewer) {
        return new double[0];
    }

    /**
     * Returns the parameters t, in increasing order, of the points {@code origin + t · direction}
     * where the line through {@code origin} meets the surface, for negative t too. A line that
     * lies on the surface or runs parallel to it (e.g. along the axis of a cylinder) meets it
     * nowhere. The default is none, so that a surface type that does not implement this hides
     * nothing behind it.
     */
    public double[] intersect(Vec3 origin, Vec3 direction) {
        return new double[0];
    }
}
