package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;
import step.build.StepModel;
import step.model.EdgeCurve;
import step.model.ManifoldSolidBrep;

/**
 * The polylines of all edges of a model, its {@link Silhouettes}, and its {@link HiddenLines}.
 * Each edge is tessellated once, however many faces share it. The edges do not depend on the
 * view; the silhouette lines and the hidden parts of the lines do, and are computed for each
 * viewing direction ({@link #silhouettes}, {@link #pieces}).
 */
public class Wireframe {

    private final List<Polyline> polylines;
    private final Silhouettes silhouettes;
    private final HiddenLines hiddenLines;

    /** The direction of the last call of {@link #pieces}, and its result. */
    private Vec3 lastDirection;
    private List<LinePiece> lastPieces;

    /** A wireframe of the given polylines, without silhouettes or hidden lines. */
    public Wireframe(List<Polyline> polylines) {
        this(polylines, Silhouettes.none(), HiddenLines.none());
    }

    public Wireframe(List<Polyline> polylines, Silhouettes silhouettes, HiddenLines hiddenLines) {
        this.polylines = Collections.unmodifiableList(new ArrayList<Polyline>(polylines));
        this.silhouettes = silhouettes;
        this.hiddenLines = hiddenLines;
    }

    /**
     * Tessellates every distinct edge of the solids of {@code model}, and prepares their
     * silhouettes and hidden lines.
     */
    public static Wireframe of(StepModel model, EdgeTessellator tessellator) {
        List<Polyline> list = new ArrayList<Polyline>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (EdgeCurve edge : solid.getOuter().collect(EdgeCurve.class)) {
                list.add(tessellator.tessellate(edge));
            }
        }
        List<FaceDomain> faces = FaceDomain.allOf(model, tessellator);
        return new Wireframe(list, new Silhouettes(faces), new HiddenLines(faces));
    }

    /** Returns the silhouette lines seen from {@code toViewer}; see {@link Silhouettes#lines}. */
    public List<Polyline> silhouettes(Vec3 toViewer) {
        return silhouettes.lines(toViewer);
    }

    /**
     * Returns the edges (except placeholders) and the silhouette lines seen from
     * {@code toViewer}, not classified: the lines that {@link #pieces} splits.
     */
    public List<Polyline> lines(Vec3 toViewer) {
        List<Polyline> lines = new ArrayList<Polyline>();
        for (Polyline p : polylines) {
            if (!p.isPlaceholder()) {
                lines.add(p);
            }
        }
        lines.addAll(silhouettes(toViewer));
        return lines;
    }

    /**
     * Returns the edges (except placeholders) and the silhouette lines seen from
     * {@code toViewer}, split into visible and hidden pieces; see {@link HiddenLines#classify}.
     * The result for the last direction is kept, so that drawing the same view again does not
     * compute it again.
     */
    public synchronized List<LinePiece> pieces(Vec3 toViewer) {
        if (!toViewer.equals(lastDirection)) {
            lastPieces = Collections.unmodifiableList(hiddenLines.classify(lines(toViewer), toViewer));
            lastDirection = toViewer;
        }
        return lastPieces;
    }

    public List<Polyline> getPolylines() {
        return polylines;
    }

    /** Returns the number of placeholder polylines, i.e. of edges without a supported curve. */
    public int placeholderCount() {
        int n = 0;
        for (Polyline p : polylines) {
            if (p.isPlaceholder()) {
                n++;
            }
        }
        return n;
    }

    /** Returns {min, max} of all points, or {@code null} if there are none. */
    public Vec3[] bounds() {
        List<Vec3> points = allPoints();
        if (points.isEmpty()) {
            return null;
        }
        double[] lo = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        double[] hi = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (Vec3 p : points) {
            double[] c = {p.getX(), p.getY(), p.getZ()};
            for (int i = 0; i < 3; i++) {
                lo[i] = Math.min(lo[i], c[i]);
                hi[i] = Math.max(hi[i], c[i]);
            }
        }
        return new Vec3[] {new Vec3(lo[0], lo[1], lo[2]), new Vec3(hi[0], hi[1], hi[2])};
    }

    /** Returns the center of the bounding box, or the origin if there are no points. */
    public Vec3 center() {
        Vec3[] b = bounds();
        return b == null ? Vec3.ZERO : b[0].add(b[1]).scale(0.5);
    }

    /**
     * Returns half the diagonal of the bounding box: the radius of a sphere about
     * {@link #center()} that holds every point. Zero if there are no points.
     */
    public double radius() {
        Vec3[] b = bounds();
        return b == null ? 0 : b[0].distance(b[1]) / 2;
    }

    /** Returns all points of all polylines. */
    public List<Vec3> allPoints() {
        List<Vec3> points = new ArrayList<Vec3>();
        for (Polyline p : polylines) {
            points.addAll(p.getPoints());
        }
        return points;
    }
}
