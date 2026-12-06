package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;
import step.model.EdgeCurve;
import step.model.FaceSurface;

/**
 * A polyline to draw: the polyline of one edge, from its start vertex to its end vertex, or a
 * silhouette line of a face ({@link #silhouette}).
 */
public class Polyline {

    private final EdgeCurve edge;
    private final FaceSurface face;
    private final List<Vec3> points;
    private final boolean placeholder;

    /**
     * @param placeholder true if the edge has no supported curve and the polyline is only a
     *        straight segment between its vertices
     */
    public Polyline(EdgeCurve edge, List<Vec3> points, boolean placeholder) {
        this(edge, null, points, placeholder);
    }

    private Polyline(EdgeCurve edge, FaceSurface face, List<Vec3> points, boolean placeholder) {
        this.edge = edge;
        this.face = face;
        this.points = Collections.unmodifiableList(new ArrayList<Vec3>(points));
        this.placeholder = placeholder;
    }

    /** Returns a silhouette line of {@code face}: a polyline that belongs to a face, not to an edge. */
    public static Polyline silhouette(FaceSurface face, List<Vec3> points) {
        return new Polyline(null, face, points, false);
    }

    /** Returns the edge of this polyline, or {@code null} for a silhouette line. */
    public EdgeCurve getEdge() {
        return edge;
    }

    /** Returns the face of a silhouette line, or {@code null} for the polyline of an edge. */
    public FaceSurface getFace() {
        return face;
    }

    public List<Vec3> getPoints() {
        return points;
    }

    /** Returns whether this is a stand-in segment for an edge whose curve is not supported. */
    public boolean isPlaceholder() {
        return placeholder;
    }
}
