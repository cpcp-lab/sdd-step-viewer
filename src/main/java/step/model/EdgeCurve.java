package step.model;

import java.util.ArrayList;
import java.util.List;

/**
 * {@code EDGE_CURVE}: an edge whose geometry is a curve, trimmed by the two vertices.
 *
 * <p>If {@code sameSense} is false, the edge runs against the direction of the curve. If
 * the start and end vertex are the same object, the edge is closed: on a periodic curve
 * it covers a full period (FR-1.4).</p>
 *
 * <p>The curve is {@code null} when its type is not supported; the edge then still
 * connects its vertices (see {@link #hasCurve()}).</p>
 */
public class EdgeCurve extends Edge {

    private final Vertex edgeStart;
    private final Vertex edgeEnd;
    private final Curve edgeGeometry;
    private final boolean sameSense;

    public EdgeCurve(int id, String name, Vertex edgeStart, Vertex edgeEnd, Curve edgeGeometry, boolean sameSense) {
        super(id, name);
        this.edgeStart = edgeStart;
        this.edgeEnd = edgeEnd;
        this.edgeGeometry = edgeGeometry;
        this.sameSense = sameSense;
    }

    @Override
    public Vertex start() {
        return edgeStart;
    }

    @Override
    public Vertex end() {
        return edgeEnd;
    }

    /** Returns the curve, or {@code null} if its type is not supported. */
    public Curve getEdgeGeometry() {
        return edgeGeometry;
    }

    /** Returns whether the curve is known. */
    public boolean hasCurve() {
        return edgeGeometry != null;
    }

    public boolean isSameSense() {
        return sameSense;
    }

    /** Returns whether the edge starts and ends at the same vertex. */
    public boolean isClosed() {
        return edgeStart == edgeEnd;
    }

    /**
     * Returns the parameter range {t0, t1} of the curve covered by this edge, such that the
     * curve runs from the start vertex at t0 to the end vertex at t1. The range increases
     * when {@code sameSense} is true and decreases when it is false. On a periodic curve,
     * t1 is shifted by whole periods to satisfy this, and a closed edge covers one full
     * period. A closed edge on a bounded curve that is not periodic (a closed B-spline)
     * covers the whole curve.
     *
     * @throws IllegalStateException if the edge has no curve
     */
    public double[] parameterRange() {
        if (edgeGeometry == null) {
            throw new IllegalStateException(this + " has no curve");
        }
        double[] bounds = edgeGeometry.parameterBounds();
        if (isClosed() && !edgeGeometry.isPeriodic() && bounds != null) {
            // A closed bounded curve: its vertex is at both ends, so the edge is the whole curve.
            return sameSense ? new double[] {bounds[0], bounds[1]} : new double[] {bounds[1], bounds[0]};
        }
        double t0 = edgeGeometry.parameterOf(edgeStart.point());
        double t1 = edgeGeometry.parameterOf(edgeEnd.point());
        if (edgeGeometry.isPeriodic()) {
            double period = edgeGeometry.period();
            if (isClosed()) {
                t1 = sameSense ? t0 + period : t0 - period;
            } else if (sameSense) {
                while (t1 <= t0) {
                    t1 += period;
                }
            } else {
                while (t1 >= t0) {
                    t1 -= period;
                }
            }
        }
        return new double[] {t0, t1};
    }

    @Override
    public List<TopologicalRepresentationItem> children() {
        List<TopologicalRepresentationItem> list = new ArrayList<TopologicalRepresentationItem>(2);
        list.add(edgeStart);
        if (edgeEnd != edgeStart) {
            list.add(edgeEnd);
        }
        return list;
    }

    @Override
    public String getStepType() {
        return "EDGE_CURVE";
    }
}
