package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;
import step.model.EdgeCurve;

/** The polyline of one edge, from its start vertex to its end vertex. */
public class Polyline {

    private final EdgeCurve edge;
    private final List<Vec3> points;
    private final boolean placeholder;

    /**
     * @param placeholder true if the edge has no supported curve and the polyline is only a
     *        straight segment between its vertices
     */
    public Polyline(EdgeCurve edge, List<Vec3> points, boolean placeholder) {
        this.edge = edge;
        this.points = Collections.unmodifiableList(new ArrayList<Vec3>(points));
        this.placeholder = placeholder;
    }

    public EdgeCurve getEdge() {
        return edge;
    }

    public List<Vec3> getPoints() {
        return points;
    }

    /** Returns whether this is a stand-in segment for an edge whose curve is not supported. */
    public boolean isPlaceholder() {
        return placeholder;
    }
}
