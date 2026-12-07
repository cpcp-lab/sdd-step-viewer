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
 * The boundary of one face, mapped to the parameters (u, v) of its surface: the polylines of
 * its edges, tessellated once, with each point given as {u, v}. It answers two questions by
 * the even-odd rule: where a line of constant u crosses the boundary ({@link #crossings}, for
 * the trimming of silhouette lines), and whether a point of the surface lies on the face
 * ({@link #contains}, for hidden lines).
 *
 * <p>If u is periodic (a cylinder), each change in u along the boundary is taken in
 * [−period / 2, period / 2), so that a boundary that crosses the seam u = 0 is handled like
 * any other.</p>
 */
public final class FaceDomain {

    /** Parameter differences below this are taken as 0, so that a vertex on a ruling is exactly on it. */
    static final double U_TOLERANCE = 1e-9;

    private final FaceSurface face;
    private final Surface surface;
    /** For each tessellated edge of each loop: its points as {u, v}. */
    private final List<double[][]> polylines;
    /** The length in space of a unit change in u, near the boundary (1 for a plane, r for a cylinder). */
    private final double uScale;
    private final Vec3 min;
    private final Vec3 max;
    private final double maxSag;

    FaceDomain(FaceSurface face, Surface surface, List<List<Vec3>> boundary) {
        this.face = face;
        this.surface = surface;
        List<double[][]> uv = new ArrayList<double[][]>();
        double[] lo = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY};
        double[] hi = {Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        double sag = 0;
        for (List<Vec3> points : boundary) {
            double[][] p = new double[points.size()][];
            for (int i = 0; i < p.length; i++) {
                Vec3 q = points.get(i);
                p[i] = surface.parameterOf(q);
                double[] c = {q.getX(), q.getY(), q.getZ()};
                for (int k = 0; k < 3; k++) {
                    lo[k] = Math.min(lo[k], c[k]);
                    hi[k] = Math.max(hi[k], c[k]);
                }
            }
            uv.add(p);
            sag = Math.max(sag, sag(points));
        }
        this.polylines = Collections.unmodifiableList(uv);
        this.min = uv.isEmpty() ? Vec3.ZERO : new Vec3(lo[0], lo[1], lo[2]);
        this.max = uv.isEmpty() ? Vec3.ZERO : new Vec3(hi[0], hi[1], hi[2]);
        this.maxSag = sag;
        this.uScale = uScale(surface, uv);
    }

    /**
     * Returns the domains of the faces of {@code model} that have a surface, in the order of
     * the faces. Each edge is tessellated once, however many faces share it.
     */
    public static List<FaceDomain> allOf(StepModel model, EdgeTessellator tessellator) {
        Map<EdgeCurve, Polyline> cache = new IdentityHashMap<EdgeCurve, Polyline>();
        List<FaceDomain> list = new ArrayList<FaceDomain>();
        for (ManifoldSolidBrep solid : model.getSolids()) {
            for (FaceSurface face : solid.getOuter().collect(FaceSurface.class)) {
                Surface surface = face.getFaceGeometry();
                if (surface == null) {
                    continue;
                }
                List<List<Vec3>> boundary = new ArrayList<List<Vec3>>();
                for (FaceBound bound : face.getBounds()) {
                    for (EdgeCurve edge : bound.collect(EdgeCurve.class)) {
                        Polyline p = cache.get(edge);
                        if (p == null) {
                            p = tessellator.tessellate(edge);
                            cache.put(edge, p);
                        }
                        boundary.add(p.getPoints());
                    }
                }
                list.add(new FaceDomain(face, surface, boundary));
            }
        }
        return list;
    }

    public FaceSurface getFace() {
        return face;
    }

    public Surface getSurface() {
        return surface;
    }

    /** Returns {min, max} of the boundary points. */
    public Vec3[] bounds() {
        return new Vec3[] {min, max};
    }

    /**
     * Returns the largest distance between a tessellated edge of the boundary and its true
     * curve, estimated from the turning angle at the polylines' vertices: a chord of length c
     * that turns by θ from its neighbor lies (c / 2) tan(θ / 4) from the circle through them.
     */
    public double maxSag() {
        return maxSag;
    }

    /**
     * Adds to {@code vs} the heights v at which the boundary crosses the line u = us, and to
     * {@code onLine} the ranges {v0, v1} of the boundary segments that lie on that line. A
     * segment crosses if one end is at or before us and the other strictly after it (a
     * half-open rule), so a loop through us at a vertex counts once, and a loop that only
     * touches it counts zero or two times.
     */
    void crossings(double us, List<Double> vs, List<double[]> onLine) {
        double period = surface.period();
        for (double[][] uv : polylines) {
            for (int i = 0; i + 1 < uv.length; i++) {
                double a = snap(offset(uv[i][0] - us, period));
                double b = snap(a + offset(uv[i + 1][0] - uv[i][0], period));
                if (a == 0 && b == 0) {
                    onLine.add(new double[] {Math.min(uv[i][1], uv[i + 1][1]), Math.max(uv[i][1], uv[i + 1][1])});
                    continue;
                }
                // Ends on both sides of the line (half-open), and not a jump across u = us + period / 2.
                boolean crosses = (a <= 0 && b > 0) || (b <= 0 && a > 0);
                if (crosses && (period == 0 || Math.abs(a) < period / 4 && Math.abs(b) < period / 4)) {
                    double t = a / (a - b);
                    vs.add(uv[i][1] + t * (uv[i + 1][1] - uv[i][1]));
                }
            }
        }
    }

    /** Returns whether {@code q} lies in the bounding box of the boundary, enlarged by {@code margin}. */
    boolean near(Vec3 q, double margin) {
        return q.getX() >= min.getX() - margin && q.getX() <= max.getX() + margin
                && q.getY() >= min.getY() - margin && q.getY() <= max.getY() + margin
                && q.getZ() >= min.getZ() - margin && q.getZ() <= max.getZ() + margin;
    }

    /**
     * Returns whether {@code q}, a point of the surface, lies on the face. A point within
     * {@code tolerance} (a length) of the boundary counts as on the face: the boundary is
     * closed. Otherwise the point is inside if the boundary crosses the line u = u<sub>q</sub>
     * an odd number of times above v<sub>q</sub>.
     */
    public boolean contains(Vec3 q, double tolerance) {
        double[] p = surface.parameterOf(q);
        double period = surface.period();
        for (double[][] uv : polylines) {
            for (int i = 0; i + 1 < uv.length; i++) {
                // The segment relative to p, with u scaled to a length.
                double ax = offset(uv[i][0] - p[0], period) * uScale;
                double ay = uv[i][1] - p[1];
                double bx = ax + offset(uv[i + 1][0] - uv[i][0], period) * uScale;
                double by = ay + uv[i + 1][1] - uv[i][1];
                if (distanceToOrigin(ax, ay, bx, by) <= tolerance) {
                    return true;
                }
            }
        }
        List<Double> vs = new ArrayList<Double>();
        crossings(p[0], vs, new ArrayList<double[]>());
        int above = 0;
        for (double v : vs) {
            if (v > p[1]) {
                above++;
            }
        }
        return above % 2 == 1;
    }

    /** Returns the distance from the origin to the segment from (ax, ay) to (bx, by). */
    private static double distanceToOrigin(double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double len2 = dx * dx + dy * dy;
        double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, -(ax * dx + ay * dy) / len2));
        return Math.hypot(ax + t * dx, ay + t * dy);
    }

    private static double sag(List<Vec3> points) {
        double s = 0;
        for (int i = 1; i + 1 < points.size(); i++) {
            Vec3 d0 = points.get(i).sub(points.get(i - 1));
            Vec3 d1 = points.get(i + 1).sub(points.get(i));
            double l0 = d0.length();
            double l1 = d1.length();
            if (l0 == 0 || l1 == 0) {
                continue;
            }
            double cos = Math.max(-1, Math.min(1, d0.dot(d1) / (l0 * l1)));
            double theta = Math.acos(cos);
            s = Math.max(s, Math.max(l0, l1) / 2 * Math.tan(theta / 4));
        }
        return s;
    }

    private static double uScale(Surface surface, List<double[][]> uv) {
        for (double[][] p : uv) {
            if (p.length > 0) {
                double h = 1e-4;
                double d = surface.evaluate(p[0][0] + h, p[0][1]).distance(surface.evaluate(p[0][0], p[0][1]));
                if (d > 0) {
                    return d / h;
                }
            }
        }
        return 1;
    }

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
