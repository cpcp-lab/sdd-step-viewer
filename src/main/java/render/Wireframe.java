package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import geom.Vec3;
import step.build.StepModel;
import step.model.EdgeCurve;
import step.model.ManifoldSolidBrep;

/**
 * The polylines of all edges of a model, and its {@link Silhouettes}. Each edge is tessellated
 * once, however many faces share it. The edges do not depend on the view; the silhouette lines
 * do, and are computed for each viewing direction ({@link #silhouettes}).
 */
public class Wireframe {

    private final List<Polyline> polylines;
    private final Silhouettes silhouettes;

    /** A wireframe of the given polylines, without silhouettes. */
    public Wireframe(List<Polyline> polylines) {
        this(polylines, Silhouettes.none());
    }

    public Wireframe(List<Polyline> polylines, Silhouettes silhouettes) {
        this.polylines = Collections.unmodifiableList(new ArrayList<Polyline>(polylines));
        this.silhouettes = silhouettes;
    }

    /** Tessellates every distinct edge of the solids of {@code model}, and prepares their silhouettes. */
    public static Wireframe of(StepModel model, EdgeTessellator tessellator) {
        List<Polyline> list = new ArrayList<Polyline>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (EdgeCurve edge : solid.getOuter().collect(EdgeCurve.class)) {
                list.add(tessellator.tessellate(edge));
            }
        }
        return new Wireframe(list, Silhouettes.of(model, tessellator));
    }

    /** Returns the silhouette lines seen from {@code toViewer}; see {@link Silhouettes#lines}. */
    public List<Polyline> silhouettes(Vec3 toViewer) {
        return silhouettes.lines(toViewer);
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

    /** Returns all points of all polylines. */
    public List<Vec3> allPoints() {
        List<Vec3> points = new ArrayList<Vec3>();
        for (Polyline p : polylines) {
            points.addAll(p.getPoints());
        }
        return points;
    }
}
