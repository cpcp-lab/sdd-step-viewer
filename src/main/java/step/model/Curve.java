package step.model;

import geom.Vec3;

/**
 * {@code CURVE}: a parametric curve C(t) in 3D.
 *
 * <p>Callers use these methods without testing the concrete type (polymorphism): an edge
 * finds its parameter range with {@link #parameterOf}, and a renderer samples it with
 * {@link #evaluate}.</p>
 */
public abstract class Curve extends GeometricRepresentationItem {

    protected Curve(int id, String name) {
        super(id, name);
    }

    /** Returns the point C(t). */
    public abstract Vec3 evaluate(double t);

    /**
     * Returns the parameter of the point on the curve nearest to {@code p}. For a point on
     * the curve, {@code evaluate(parameterOf(p))} returns {@code p}. For a periodic curve the
     * result lies in [0, {@link #period()}).
     */
    public abstract double parameterOf(Vec3 p);

    /** Returns whether the curve is a straight line, so that two points describe any part of it. */
    public boolean isStraight() {
        return false;
    }

    /** Returns whether the curve is closed and periodic in t, like a circle. */
    public boolean isPeriodic() {
        return false;
    }

    /** Returns the period of a periodic curve, or 0 if it is not periodic. */
    public double period() {
        return 0;
    }

    /**
     * Returns {start, end} of the parameter of a bounded curve (a B-spline), or {@code null}
     * for an unbounded curve (a line) or a periodic one (a circle).
     */
    public double[] parameterBounds() {
        return null;
    }

    /**
     * Returns the parameters, in increasing order, where the pieces of the curve meet and it
     * may not be smooth: the distinct inner knots of a B-spline. None by default.
     */
    public double[] breaks() {
        return new double[0];
    }

    /**
     * Returns whether the curve is straight between its {@link #breaks()}, so that the points
     * at the breaks describe it exactly: a B-spline of degree 1, or a straight curve.
     */
    public boolean isPiecewiseStraight() {
        return isStraight();
    }
}
