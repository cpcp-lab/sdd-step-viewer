package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;
import step.model.Curve;
import step.model.EdgeCurve;
import step.model.Surface;

/**
 * Finds which parts of the lines of a model are hidden in a view, and by how many faces.
 *
 * <p>The occluder count of a point is the number of times the ray from the point toward the
 * viewer meets a face. It can change along a line only where the line's projection crosses
 * the projection of another line (a boundary edge or a silhouette line, i.e. the outline of
 * some face), or meets the end of one. {@link #classify} therefore splits each line at those
 * points, and counts once for each piece, at its middle. Adjacent pieces of one line with the
 * same count are joined again.</p>
 *
 * <p>All views are parallel projections, so the ray has the same direction everywhere. The
 * computations are made in model coordinates: points are projected onto the plane
 * perpendicular to the viewing direction.</p>
 *
 * <p>One tolerance, a length, is used throughout ({@link #getTolerance}): the larger of 1e-6
 * of the diagonal of the model and twice the largest gap between a tessellated edge and its
 * curve. A ray hit nearer than it is the point itself; a hit within it of a face's boundary
 * is on the face; and an end of a line within it of another line meets that line.</p>
 */
public class HiddenLines {

    /** A segment of a line, with its ends projected to 2D. */
    private static final class Segment {
        final Vec3 a;
        final Vec3 b;
        final double ax;
        final double ay;
        final double bx;
        final double by;

        Segment(Vec3 a, Vec3 b, Vec3 e1, Vec3 e2) {
            this.a = a;
            this.b = b;
            this.ax = a.dot(e1);
            this.ay = a.dot(e2);
            this.bx = b.dot(e1);
            this.by = b.dot(e2);
        }

        double length2d() {
            return Math.hypot(bx - ax, by - ay);
        }

        boolean boxesApart(Segment o, double margin) {
            return Math.max(ax, bx) + margin < Math.min(o.ax, o.bx) || Math.max(o.ax, o.bx) + margin < Math.min(ax, bx)
                    || Math.max(ay, by) + margin < Math.min(o.ay, o.by) || Math.max(o.ay, o.by) + margin < Math.min(ay, by);
        }
    }

    private final List<FaceDomain> faces;
    /**
     * Hits on the ray closer than this many tolerances are one hit (see {@link #occluders}).
     * A hit may lie up to one tolerance outside its face, on either face of the shared edge,
     * and a slanted ray takes more than that to pass it.
     */
    static final double MERGE_DISTANCE = 4;

    private final double tolerance;

    /** Prepares to classify lines against {@code faces}. */
    public HiddenLines(List<FaceDomain> faces) {
        this.faces = Collections.unmodifiableList(new ArrayList<FaceDomain>(faces));
        this.tolerance = tolerance(this.faces);
    }

    /** No faces: every line is visible. */
    public static HiddenLines none() {
        return new HiddenLines(Collections.<FaceDomain>emptyList());
    }

    /** Returns the tolerance (a length) of the computations; 0 if there are no faces. */
    public double getTolerance() {
        return tolerance;
    }

    private static double tolerance(List<FaceDomain> faces) {
        if (faces.isEmpty()) {
            return 0;
        }
        double[] lo = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        double[] hi = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        double sag = 0;
        for (FaceDomain f : faces) {
            for (Vec3 p : f.bounds()) {
                double[] c = {p.getX(), p.getY(), p.getZ()};
                for (int i = 0; i < 3; i++) {
                    lo[i] = Math.min(lo[i], c[i]);
                    hi[i] = Math.max(hi[i], c[i]);
                }
            }
            sag = Math.max(sag, f.maxSag());
        }
        double diagonal = Math.sqrt((hi[0] - lo[0]) * (hi[0] - lo[0]) + (hi[1] - lo[1]) * (hi[1] - lo[1])
                + (hi[2] - lo[2]) * (hi[2] - lo[2]));
        return Math.max(1e-6 * diagonal, 2 * sag);
    }

    /**
     * Splits {@code lines} into pieces of constant occluder count, seen from {@code toViewer}.
     * The pieces of each line are returned in order along the line, and the lines in the order
     * given.
     */
    public List<LinePiece> classify(List<Polyline> lines, Vec3 toViewer) {
        List<LinePiece> pieces = new ArrayList<LinePiece>();
        if (faces.isEmpty()) {
            for (Polyline line : lines) {
                pieces.add(new LinePiece(line, line.getPoints(), 0));
            }
            return pieces;
        }
        Vec3 d = toViewer.normalize();
        Vec3 e1 = perpendicular(d);
        Vec3 e2 = d.cross(e1);
        List<List<Segment>> byLine = new ArrayList<List<Segment>>();
        List<Segment> all = new ArrayList<Segment>();
        for (Polyline line : lines) {
            List<Segment> segments = new ArrayList<Segment>();
            List<Vec3> points = line.getPoints();
            for (int i = 0; i + 1 < points.size(); i++) {
                segments.add(new Segment(points.get(i), points.get(i + 1), e1, e2));
            }
            byLine.add(segments);
            all.addAll(segments);
        }
        for (int l = 0; l < lines.size(); l++) {
            Polyline line = lines.get(l);
            List<Vec3> current = null;
            int count = -1;
            for (Segment s : byLine.get(l)) {
                double[] cuts = cuts(s, all);
                for (int j = 0; j + 1 < cuts.length; j++) {
                    Vec3 p0 = lerp(s.a, s.b, cuts[j]);
                    Vec3 p1 = lerp(s.a, s.b, cuts[j + 1]);
                    int c = occluders(onCurve(line, lerp(s.a, s.b, (cuts[j] + cuts[j + 1]) / 2)), d);
                    if (c != count) {
                        if (current != null) {
                            pieces.add(new LinePiece(line, current, count));
                        }
                        current = new ArrayList<Vec3>();
                        current.add(p0);
                        count = c;
                    }
                    current.add(p1);
                }
            }
            if (current != null) {
                pieces.add(new LinePiece(line, current, count));
            }
        }
        return pieces;
    }

    /**
     * Returns the parameters along {@code s}, from 0 to 1, where its projection must be cut:
     * where it crosses another segment, or where the end of another segment lies on it.
     * Cuts nearer than the tolerance to each other or to the ends of {@code s} are dropped.
     */
    private double[] cuts(Segment s, List<Segment> all) {
        double len = s.length2d();
        List<Double> ts = new ArrayList<Double>();
        ts.add(0.0);
        if (len > tolerance) {
            double rx = s.bx - s.ax;
            double ry = s.by - s.ay;
            double minT = tolerance / len;
            for (Segment o : all) {
                if (o == s || s.boxesApart(o, tolerance)) {
                    continue;
                }
                double qx = o.bx - o.ax;
                double qy = o.by - o.ay;
                double qlen = Math.hypot(qx, qy);
                double wx = o.ax - s.ax;
                double wy = o.ay - s.ay;
                double t;
                if (qlen <= tolerance) {
                    // A segment seen end-on is a point: a cut if it lies on s.
                    t = (wx * rx + wy * ry) / (len * len);
                    if (Math.abs(wx * ry - wy * rx) / len > tolerance) {
                        continue;
                    }
                } else {
                    double denom = rx * qy - ry * qx;
                    if (Math.abs(denom) <= 1e-9 * len * qlen) {
                        continue; // parallel: the middle of each piece decides
                    }
                    t = (wx * qy - wy * qx) / denom;
                    double u = (wx * ry - wy * rx) / denom;
                    double minU = tolerance / qlen;
                    if (u < -minU || u > 1 + minU) {
                        continue;
                    }
                }
                if (t > minT && t < 1 - minT) {
                    ts.add(t);
                }
            }
            Collections.sort(ts);
            List<Double> kept = new ArrayList<Double>();
            for (double t : ts) {
                if (kept.isEmpty() || t - kept.get(kept.size() - 1) > minT) {
                    kept.add(t);
                }
            }
            ts = kept;
            if (1 - ts.get(ts.size() - 1) <= minT) {
                ts.remove(ts.size() - 1);
            }
        }
        ts.add(1.0);
        double[] result = new double[ts.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = ts.get(i);
        }
        return result;
    }

    /**
     * Returns the number of faces that the ray from {@code p} toward the viewer meets. Hits
     * nearer than the tolerance are {@code p} itself, on its own faces, and do not count.
     *
     * <p>Hits closer to each other along the ray than {@link #MERGE_DISTANCE} times the
     * tolerance count once: they are one crossing of the solid's boundary through an edge
     * shared by two faces, where each face counts the hit as inside its closed boundary.</p>
     */
    int occluders(Vec3 p, Vec3 toViewer) {
        Vec3 d = toViewer.normalize();
        List<Double> hits = new ArrayList<Double>();
        for (FaceDomain f : faces) {
            double[] ts = f.getSurface().intersect(p, d);
            int self = selfHit(f.getSurface(), p, ts);
            for (int i = 0; i < ts.length; i++) {
                double t = ts[i];
                if (i == self || t <= tolerance) {
                    continue;
                }
                Vec3 q = p.add(d.scale(t));
                if (f.near(q, tolerance) && f.contains(q, tolerance)) {
                    hits.add(t);
                }
            }
        }
        Collections.sort(hits);
        int n = 0;
        double last = Double.NEGATIVE_INFINITY;
        for (double t : hits) {
            if (t - last > MERGE_DISTANCE * tolerance) {
                n++;
            }
            last = t;
        }
        return n;
    }

    /**
     * Returns the index of the hit that is {@code p} itself on {@code surface}, or -1: if
     * {@code p} lies on the surface (within the tolerance), the hit nearest to it. A ray that
     * runs nearly along the surface meets it far from {@code p} for a tiny distance off it, so
     * a threshold on t alone does not recognize that hit (task note 2026-12-07-2 §6.2).
     */
    private int selfHit(Surface surface, Vec3 p, double[] ts) {
        if (ts.length == 0 || surface.distanceTo(p) > tolerance) {
            return -1;
        }
        int nearest = 0;
        for (int i = 1; i < ts.length; i++) {
            if (Math.abs(ts[i]) < Math.abs(ts[nearest])) {
                nearest = i;
            }
        }
        return nearest;
    }

    /**
     * Moves {@code p}, a point of a tessellated edge, onto the edge's curve, so that it lies
     * on the faces of the edge and not just inside a curved one. A silhouette line is straight
     * and exact already.
     */
    private static Vec3 onCurve(Polyline line, Vec3 p) {
        EdgeCurve edge = line.getEdge();
        if (edge == null || !edge.hasCurve()) {
            return p;
        }
        Curve curve = edge.getEdgeGeometry();
        return curve.evaluate(curve.parameterOf(p));
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double t) {
        return a.add(b.sub(a).scale(t));
    }

    /** Returns a unit vector perpendicular to the unit vector {@code d}. */
    private static Vec3 perpendicular(Vec3 d) {
        Vec3 axis = Math.abs(d.getX()) < 0.9 ? Vec3.X : Vec3.Y;
        return axis.sub(d.scale(axis.dot(d))).normalize();
    }

    @Override
    public String toString() {
        return "HiddenLines(" + faces.size() + " faces, tolerance " + tolerance + ")";
    }
}
