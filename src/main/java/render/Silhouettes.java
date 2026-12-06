package render;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import geom.Vec3;
import step.build.StepModel;
import step.model.EdgeCurve;
import step.model.FaceBound;
import step.model.FaceSurface;
import step.model.ManifoldSolidBrep;
import step.model.Surface;

/**
 * The silhouette lines of the faces of a model: the lines on a face along which the surface
 * normal is perpendicular to the viewing direction, so that the face turns away from the
 * viewer there. A wireframe of edges does not show them, for example on the side of a
 * cylinder bounded only by circles.
 *
 * <p>The surface gives the candidate lines ({@link Surface#silhouetteRulings}: rulings of
 * constant u). Each is trimmed by the face: the face's boundary, tessellated once and mapped
 * to the surface parameters (u, v), is crossed by the line u = u<sub>s</sub> at some heights
 * v, and sorted, these pair up as the ends of the pieces inside the face (the even-odd rule).
 * A segment of the boundary counts as a crossing if one end is at or before u<sub>s</sub>
 * and the other strictly after it, so a loop that passes through u<sub>s</sub> at a vertex
 * counts once, and a loop that only touches it counts zero or two times. Differences in u
 * below {@link #U_TOLERANCE} are taken as 0, so that this does not depend on rounding. A
 * ruling with an odd number of crossings is skipped. A piece that lies on a boundary edge
 * of the face (an edge on the ruling itself, such as the straight side of a half cylinder)
 * is not returned: the edge is drawn there already.</p>
 */
public class Silhouettes {

    /** A face whose surface can have silhouettes, with its boundary in parameters (u, v). */
    private static final class FaceBoundary {
        final FaceSurface face;
        final Surface surface;
        /** For each tessellated edge of each loop: its points as {u, v}. */
        final List<double[][]> polylines;

        FaceBoundary(FaceSurface face, Surface surface, List<double[][]> polylines) {
            this.face = face;
            this.surface = surface;
            this.polylines = polylines;
        }
    }

    private final List<FaceBoundary> faces;

    private Silhouettes(List<FaceBoundary> faces) {
        this.faces = faces;
    }

    /** No faces, hence no silhouettes. */
    public static Silhouettes none() {
        return new Silhouettes(Collections.<FaceBoundary>emptyList());
    }

    /**
     * Prepares the faces of {@code model} that have a surface, mapping their boundaries to the
     * surface parameters. Faces whose boundary is not made of edge loops are left out.
     */
    public static Silhouettes of(StepModel model, EdgeTessellator tessellator) {
        Map<EdgeCurve, Polyline> cache = new IdentityHashMap<EdgeCurve, Polyline>();
        List<FaceBoundary> list = new ArrayList<FaceBoundary>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (FaceSurface face : solid.getOuter().collect(FaceSurface.class)) {
                Surface surface = face.getFaceGeometry();
                if (surface == null) {
                    continue;
                }
                List<double[][]> polylines = new ArrayList<double[][]>();
                for (FaceBound bound : face.getBounds()) {
                    for (EdgeCurve edge : bound.collect(EdgeCurve.class)) {
                        Polyline p = cache.get(edge);
                        if (p == null) {
                            p = tessellator.tessellate(edge);
                            cache.put(edge, p);
                        }
                        polylines.add(parameters(surface, p.getPoints()));
                    }
                }
                list.add(new FaceBoundary(face, surface, polylines));
            }
        }
        return new Silhouettes(list);
    }

    private static double[][] parameters(Surface surface, List<Vec3> points) {
        double[][] uv = new double[points.size()][];
        for (int i = 0; i < uv.length; i++) {
            uv[i] = surface.parameterOf(points.get(i));
        }
        return uv;
    }

    /** Returns the silhouette lines seen from {@code toViewer}, one polyline per piece. */
    public List<Polyline> lines(Vec3 toViewer) {
        List<Polyline> lines = new ArrayList<Polyline>();
        for (FaceBoundary f : faces) {
            for (double us : f.surface.silhouetteRulings(toViewer)) {
                List<Double> vs = new ArrayList<Double>();
                List<double[]> onRuling = new ArrayList<double[]>();
                crossings(f, us, vs, onRuling);
                if (vs.size() % 2 != 0) {
                    continue;
                }
                Collections.sort(vs);
                for (int i = 0; i + 1 < vs.size(); i += 2) {
                    double v0 = vs.get(i);
                    double v1 = vs.get(i + 1);
                    if (v1 > v0 && !covered((v0 + v1) / 2, onRuling)) {
                        List<Vec3> points = new ArrayList<Vec3>();
                        points.add(f.surface.evaluate(us, v0));
                        points.add(f.surface.evaluate(us, v1));
                        lines.add(Polyline.silhouette(f.face, points));
                    }
                }
            }
        }
        return lines;
    }

    /**
     * Adds to {@code vs} the heights v at which the face's boundary crosses the ruling u = us,
     * and to {@code onRuling} the ranges {v0, v1} of the boundary segments that lie on it.
     */
    private static void crossings(FaceBoundary f, double us, List<Double> vs, List<double[]> onRuling) {
        double period = f.surface.period();
        for (double[][] uv : f.polylines) {
            for (int i = 0; i + 1 < uv.length; i++) {
                double a = snap(offset(uv[i][0] - us, period));
                double b = snap(a + offset(uv[i + 1][0] - uv[i][0], period));
                if (a == 0 && b == 0) {
                    onRuling.add(new double[] {Math.min(uv[i][1], uv[i + 1][1]), Math.max(uv[i][1], uv[i + 1][1])});
                    continue;
                }
                // Ends on both sides of the ruling (half-open), and not a jump across u = us + period / 2.
                boolean crosses = (a <= 0 && b > 0) || (b <= 0 && a > 0);
                if (crosses && (period == 0 || Math.abs(a) < period / 4 && Math.abs(b) < period / 4)) {
                    double t = a / (a - b);
                    vs.add(uv[i][1] + t * (uv[i + 1][1] - uv[i][1]));
                }
            }
        }
    }

    /** Whether {@code v} lies in one of the {@code ranges}. */
    private static boolean covered(double v, List<double[]> ranges) {
        for (double[] r : ranges) {
            if (v >= r[0] && v <= r[1]) {
                return true;
            }
        }
        return false;
    }

    /** Parameter differences below this are taken as 0, so that a vertex on a ruling is exactly on it. */
    static final double U_TOLERANCE = 1e-9;

    private static double snap(double d) {
        return Math.abs(d) < U_TOLERANCE ? 0 : d;
    }

    /** Returns {@code d} moved by whole periods into [-period / 2, period / 2), or {@code d} if not periodic. */
    private static double offset(double d, double period) {
        if (period == 0) {
            return d;
        }
        return d - period * Math.floor(d / period + 0.5);
    }
}
