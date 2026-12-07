package step.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;

/**
 * {@code B_SPLINE_CURVE}: a piecewise polynomial curve of a given degree, defined by its
 * control points. The knots, which define the pieces, are given by the subclasses.
 *
 * <p>The attributes {@code curve_form}, {@code closed_curve}, and {@code self_intersect} are
 * kept as read, but not used.</p>
 */
public abstract class BSplineCurve extends Curve {

    private final int degree;
    private final List<CartesianPoint> controlPointsList;
    private final String curveForm;
    private final String closedCurve;
    private final String selfIntersect;
    /** The control points as vectors. */
    protected final Vec3[] points;

    /**
     * @param closedCurve the LOGICAL value as written: {@code T}, {@code F}, or {@code U}
     * @param selfIntersect the same
     * @throws IllegalArgumentException if the degree is less than 1, or there are fewer than
     *         degree + 1 control points
     */
    protected BSplineCurve(int id, String name, int degree, List<CartesianPoint> controlPointsList,
            String curveForm, String closedCurve, String selfIntersect) {
        super(id, name);
        if (degree < 1) {
            throw new IllegalArgumentException("degree must be at least 1: " + degree);
        }
        if (controlPointsList.size() < degree + 1) {
            throw new IllegalArgumentException(controlPointsList.size() + " control points for degree " + degree
                    + "; at least " + (degree + 1) + " are needed");
        }
        this.degree = degree;
        this.controlPointsList = Collections.unmodifiableList(new ArrayList<CartesianPoint>(controlPointsList));
        this.curveForm = curveForm;
        this.closedCurve = closedCurve;
        this.selfIntersect = selfIntersect;
        this.points = new Vec3[controlPointsList.size()];
        for (int i = 0; i < points.length; i++) {
            points[i] = controlPointsList.get(i).toVec3();
        }
    }

    public int getDegree() {
        return degree;
    }

    public List<CartesianPoint> getControlPointsList() {
        return controlPointsList;
    }

    public String getCurveForm() {
        return curveForm;
    }

    public String getClosedCurve() {
        return closedCurve;
    }

    public String getSelfIntersect() {
        return selfIntersect;
    }

    /** A B-spline of degree 1 is the polyline of its control points. */
    @Override
    public boolean isPiecewiseStraight() {
        return degree == 1;
    }
}
