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
 * <li>A periodic curve (a circle) gives segments at a fixed angular step:
 *     {@link #DEFAULT_SEGMENTS_PER_TURN} per full turn, and proportionally fewer for an arc.</li>
 * <li>Any other curve is sampled with {@code segmentsPerTurn} segments over its range.</li>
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
        int n = segmentCount(curve, range[1] - range[0]);
        points.add(start);
        for (int i = 1; i < n; i++) {
            points.add(curve.evaluate(range[0] + (range[1] - range[0]) * i / n));
        }
        points.add(end);
        return new Polyline(edge, points, false);
    }

    private int segmentCount(Curve curve, double span) {
        if (curve.isStraight()) {
            return 1;
        }
        if (curve.isPeriodic()) {
            double turns = Math.abs(span) / curve.period();
            return Math.max(1, (int) Math.ceil(turns * segmentsPerTurn - 1e-9));
        }
        return segmentsPerTurn;
    }
}
