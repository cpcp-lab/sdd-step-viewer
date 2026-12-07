package render;

import java.util.ArrayList;
import java.util.List;

import geom.Vec3;
import step.model.Curve;
import step.model.EdgeCurve;

/**
 * Turns an edge into a polyline over its parameter range (FR-2.4).
 *
 * <ul>
 * <li>A line gives one segment.</li>
 * <li>A periodic curve (a circle or an ellipse) gives segments at a fixed step of its
 *     parameter: {@link #DEFAULT_SEGMENTS_PER_TURN} per full turn, and proportionally fewer
 *     for an arc.</li>
 * <li>Any other curve (a B-spline) is taken piece by piece, between its
 *     {@link Curve#breaks()} inside the edge's range. A piecewise straight curve (degree 1)
 *     gives exactly the points at the breaks. Any other one splits each piece into equal
 *     steps of its parameter, max(2, ⌈{@code segmentsPerTurn} / pieces⌉) of them, so that the
 *     curve has at least {@code segmentsPerTurn} segments.</li>
 * <li>An edge without a supported curve gives a straight placeholder segment.</li>
 * </ul>
 *
 * The first and last points are the edge's vertices, so the polylines of adjacent edges meet
 * exactly.
 */
public class EdgeTessellator {

    public static final int DEFAULT_SEGMENTS_PER_TURN = 64;

    private final int segmentsPerTurn;

    public EdgeTessellator() {
        this(DEFAULT_SEGMENTS_PER_TURN);
    }

    public EdgeTessellator(int segmentsPerTurn) {
        if (segmentsPerTurn < 3) {
            throw new IllegalArgumentException("segmentsPerTurn must be at least 3: " + segmentsPerTurn);
        }
        this.segmentsPerTurn = segmentsPerTurn;
    }

    public int getSegmentsPerTurn() {
        return segmentsPerTurn;
    }

    /** Returns the polyline of {@code edge}. */
    public Polyline tessellate(EdgeCurve edge) {
        Vec3 start = edge.start().point();
        Vec3 end = edge.end().point();
        List<Vec3> points = new ArrayList<Vec3>();
        if (!edge.hasCurve()) {
            points.add(start);
            points.add(end);
            return new Polyline(edge, points, true);
        }
        Curve curve = edge.getEdgeGeometry();
        double[] range = edge.parameterRange();
        double[] t = parameters(curve, range[0], range[1]);
        points.add(start);
        for (int i = 1; i < t.length - 1; i++) {
            points.add(curve.evaluate(t[i]));
        }
        points.add(end);
        return new Polyline(edge, points, false);
    }

    /** Returns the parameters of the points, from {@code t0} to {@code t1} (either order). */
    private double[] parameters(Curve curve, double t0, double t1) {
        if (curve.isStraight()) {
            return new double[] {t0, t1};
        }
        if (curve.isPeriodic()) {
            double turns = Math.abs(t1 - t0) / curve.period();
            return steps(t0, t1, Math.max(1, (int) Math.ceil(turns * segmentsPerTurn - 1e-9)));
        }
        // The pieces between the breaks inside the range, in the edge's direction.
        List<Double> ends = new ArrayList<Double>();
        ends.add(t0);
        double lo = Math.min(t0, t1);
        double hi = Math.max(t0, t1);
        double[] breaks = curve.breaks();
        for (int i = 0; i < breaks.length; i++) {
            double b = t0 <= t1 ? breaks[i] : breaks[breaks.length - 1 - i];
            if (b > lo && b < hi) {
                ends.add(b);
            }
        }
        ends.add(t1);
        int pieces = ends.size() - 1;
        int perPiece = curve.isPiecewiseStraight() ? 1
                : Math.max(2, (segmentsPerTurn + pieces - 1) / pieces);
        double[] t = new double[pieces * perPiece + 1];
        for (int p = 0; p < pieces; p++) {
            double a = ends.get(p);
            double b = ends.get(p + 1);
            for (int j = 0; j < perPiece; j++) {
                t[p * perPiece + j] = a + (b - a) * j / perPiece;
            }
        }
        t[t.length - 1] = t1;
        return t;
    }

    /** Returns n + 1 equally spaced parameters from {@code t0} to {@code t1}. */
    private static double[] steps(double t0, double t1, int n) {
        double[] t = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            t[i] = t0 + (t1 - t0) * i / n;
        }
        t[n] = t1;
        return t;
    }
}
