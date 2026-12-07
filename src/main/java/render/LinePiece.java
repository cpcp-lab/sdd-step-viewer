package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;

/**
 * A piece of a line (an edge or a silhouette line) in one view, with the number of faces in
 * front of it: its occluder count. Along a piece the count does not change. A piece with
 * count 0 is visible; any other is hidden.
 */
public final class LinePiece {

    private final Polyline line;
    private final List<Vec3> points;
    private final int occluders;

    public LinePiece(Polyline line, List<Vec3> points, int occluders) {
        this.line = line;
        this.points = Collections.unmodifiableList(new ArrayList<Vec3>(points));
        this.occluders = occluders;
    }

    /** Returns the line this piece is part of; it gives the edge or the face. */
    public Polyline getLine() {
        return line;
    }

    public List<Vec3> getPoints() {
        return points;
    }

    /** Returns the number of faces between this piece and the viewer. */
    public int getOccluders() {
        return occluders;
    }

    public boolean isVisible() {
        return occluders == 0;
    }

    @Override
    public String toString() {
        return "LinePiece(" + points.size() + " points, " + occluders + " occluders)";
    }
}
