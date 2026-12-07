package step.model;

import java.util.ArrayList;
import java.util.List;

import geom.Vec3;

/**
 * {@code B_SPLINE_CURVE_WITH_KNOTS}: a B-spline curve whose knots are given as distinct
 * values with their multiplicities. They are expanded into the knot vector
 * U = (u_0, …, u_m), with m = n + p + 1 for n + 1 control points and degree p. The curve is
 * defined for t in [u_p, u_{m−p}], and evaluated with de Boor's algorithm.
 *
 * <p>A rational curve ({@link RationalBSplineCurveWithKnots}) is evaluated by the same
 * algorithm in homogeneous coordinates.</p>
 */
public class BSplineCurveWithKnots extends BSplineCurve {

    /** Samples per knot span for the start of the closest-point search. */
    private static final int SAMPLES_PER_SPAN = 8;
    /** The search stops when its interval is shorter than this fraction of the range. */
    private static final double SEARCH_PRECISION = 1e-12;
    /**
     * The search also stops when its interval is shorter than this many units in the last
     * place of the parameter: a narrow range far from 0 (e.g. [0.02358, 0.02359]) makes the
     * fraction {@link #SEARCH_PRECISION} of it smaller than the spacing of doubles there, and
     * the interval could then never get short enough.
     */
    private static final double PARAMETER_ULPS = 4;
    /** A point this close to an end, relative to the control points' size, gets the end exactly. */
    private static final double END_SNAP = 1e-9;
    private static final double GOLDEN = (Math.sqrt(5) - 1) / 2;

    private final int[] knotMultiplicities;
    private final double[] knots;
    private final String knotSpec;
    /** The expanded knot vector U. */
    private final double[] u;
    /** The weights of a rational curve, or {@code null}. */
    private final double[] weights;
    /** The diagonal of the control points' bounding box. */
    private final double size;

    /**
     * @throws IllegalArgumentException if the knots do not fit the control points and the
     *         degree (see {@link #BSplineCurveWithKnots(int, String, int, List, String, String,
     *         String, int[], double[], String, double[])})
     */
    public BSplineCurveWithKnots(int id, String name, int degree, List<CartesianPoint> controlPointsList,
            String curveForm, String closedCurve, String selfIntersect, int[] knotMultiplicities, double[] knots,
            String knotSpec) {
        this(id, name, degree, controlPointsList, curveForm, closedCurve, selfIntersect, knotMultiplicities,
                knots, knotSpec, null);
    }

    /**
     * The constructor of the rational subclass.
     *
     * @param weights one positive weight per control point, or {@code null}
     * @throws IllegalArgumentException if the multiplicities and the knots differ in number,
     *         a multiplicity is not in [1, degree + 1], the knots do not increase strictly,
     *         the multiplicities do not sum to (number of control points) + degree + 1, the
     *         range [u_p, u_{m−p}] is empty, or a weight is missing or not positive
     */
    protected BSplineCurveWithKnots(int id, String name, int degree, List<CartesianPoint> controlPointsList,
            String curveForm, String closedCurve, String selfIntersect, int[] knotMultiplicities, double[] knots,
            String knotSpec, double[] weights) {
        super(id, name, degree, controlPointsList, curveForm, closedCurve, selfIntersect);
        if (knotMultiplicities.length != knots.length) {
            throw new IllegalArgumentException(knotMultiplicities.length + " multiplicities for " + knots.length
                    + " knots");
        }
        int total = 0;
        for (int i = 0; i < knots.length; i++) {
            if (knotMultiplicities[i] < 1 || knotMultiplicities[i] > degree + 1) {
                throw new IllegalArgumentException("multiplicity " + knotMultiplicities[i] + " of knot " + i
                        + " is not in [1, " + (degree + 1) + "]");
            }
            if (i > 0 && !(knots[i] > knots[i - 1])) {
                throw new IllegalArgumentException("knots do not increase at " + i + ": " + knots[i - 1] + ", "
                        + knots[i]);
            }
            total += knotMultiplicities[i];
        }
        int n = points.length - 1;
        if (total != n + degree + 2) {
            throw new IllegalArgumentException("the multiplicities sum to " + total + ", not " + (n + degree + 2)
                    + " (control points + degree + 1)");
        }
        this.knotMultiplicities = knotMultiplicities.clone();
        this.knots = knots.clone();
        this.knotSpec = knotSpec;
        this.u = new double[total];
        int k = 0;
        for (int i = 0; i < knots.length; i++) {
            for (int j = 0; j < knotMultiplicities[i]; j++) {
                u[k++] = knots[i];
            }
        }
        if (!(u[degree] < u[total - 1 - degree])) {
            throw new IllegalArgumentException("empty parameter range [" + u[degree] + ", " + u[total - 1 - degree]
                    + "]");
        }
        if (weights != null) {
            if (weights.length != points.length) {
                throw new IllegalArgumentException(weights.length + " weights for " + points.length
                        + " control points");
            }
            for (double w : weights) {
                if (!(w > 0)) {
                    throw new IllegalArgumentException("weights must be positive: " + w);
                }
            }
            this.weights = weights.clone();
        } else {
            this.weights = null;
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
        this.size = new Vec3(lo[0], lo[1], lo[2]).distance(new Vec3(hi[0], hi[1], hi[2]));
    }

    public int[] getKnotMultiplicities() {
        return knotMultiplicities.clone();
    }

    public double[] getKnots() {
        return knots.clone();
    }

    public String getKnotSpec() {
        return knotSpec;
    }

    /** Returns the expanded knot vector U. */
    public double[] getKnotVector() {
        return u.clone();
    }

    /** Returns the start of the parameter range, u_p. */
    public double startParameter() {
        return u[getDegree()];
    }

    /** Returns the end of the parameter range, u_{m−p}. */
    public double endParameter() {
        return u[u.length - 1 - getDegree()];
    }

    /** Returns the weight of control point {@code i}: 1 for a non-rational curve. */
    protected double weight(int i) {
        return weights == null ? 1 : weights[i];
    }

    /**
     * Returns C(t) by de Boor's algorithm, in homogeneous coordinates (w x, w y, w z, w),
     * divided by w at the end. A t outside the range is clamped to it.
     */
    @Override
    public Vec3 evaluate(double t) {
        int p = getDegree();
        double t0 = startParameter();
        double t1 = endParameter();
        t = Math.max(t0, Math.min(t1, t));
        // The span k with u_k <= t < u_{k+1}; at t = t1, the last non-empty span.
        int k = p;
        int last = u.length - p - 2;
        while (k < last && t >= u[k + 1]) {
            k++;
        }
        double[][] d = new double[p + 1][4];
        for (int j = 0; j <= p; j++) {
            int i = j + k - p;
            double w = weight(i);
            d[j][0] = points[i].getX() * w;
            d[j][1] = points[i].getY() * w;
            d[j][2] = points[i].getZ() * w;
            d[j][3] = w;
        }
        for (int r = 1; r <= p; r++) {
            for (int j = p; j >= r; j--) {
                int i = j + k - p;
                double denominator = u[i + p - r + 1] - u[i];
                double alpha = denominator == 0 ? 0 : (t - u[i]) / denominator;
                for (int c = 0; c < 4; c++) {
                    d[j][c] = (1 - alpha) * d[j - 1][c] + alpha * d[j][c];
                }
            }
        }
        double w = d[p][3];
        return new Vec3(d[p][0] / w, d[p][1] / w, d[p][2] / w);
    }

    /**
     * Returns the parameter of the point of the curve closest to {@code p}: the nearest of
     * {@value #SAMPLES_PER_SPAN} samples per knot span, refined by golden-section search of
     * the distance over the two sample steps around it. A point within a tiny distance of an
     * end of the curve gets the end exactly, so that a vertex at the end of a clamped curve
     * gets the end of the range.
     */
    @Override
    public double parameterOf(Vec3 p) {
        double t0 = startParameter();
        double t1 = endParameter();
        double snap = END_SNAP * Math.max(size, 1e-300);
        if (evaluate(t0).distance(p) <= snap) {
            return t0;
        }
        if (evaluate(t1).distance(p) <= snap) {
            return t1;
        }
        List<Double> samples = new ArrayList<Double>();
        int deg = getDegree();
        for (int k = deg; k < u.length - deg - 1; k++) {
            if (u[k + 1] > u[k]) {
                for (int s = 0; s < SAMPLES_PER_SPAN; s++) {
                    samples.add(u[k] + (u[k + 1] - u[k]) * s / SAMPLES_PER_SPAN);
                }
            }
        }
        samples.add(t1);
        int best = 0;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (int i = 0; i < samples.size(); i++) {
            double dist = evaluate(samples.get(i)).distance(p);
            if (dist < bestDistance) {
                bestDistance = dist;
                best = i;
            }
        }
        double a = samples.get(Math.max(0, best - 1));
        double b = samples.get(Math.min(samples.size() - 1, best + 1));
        double precision = Math.max(SEARCH_PRECISION * (t1 - t0),
                PARAMETER_ULPS * Math.ulp(Math.max(Math.abs(t0), Math.abs(t1))));
        double c = b - GOLDEN * (b - a);
        double d = a + GOLDEN * (b - a);
        double fc = evaluate(c).distance(p);
        double fd = evaluate(d).distance(p);
        while (b - a > precision) {
            if (fc < fd) {
                b = d;
                d = c;
                fd = fc;
                c = b - GOLDEN * (b - a);
                fc = evaluate(c).distance(p);
            } else {
                a = c;
                c = d;
                fc = fd;
                d = a + GOLDEN * (b - a);
                fd = evaluate(d).distance(p);
            }
        }
        return (a + b) / 2;
    }

    @Override
    public double[] parameterBounds() {
        return new double[] {startParameter(), endParameter()};
    }

    /** Returns the distinct knots strictly inside the parameter range. */
    @Override
    public double[] breaks() {
        double t0 = startParameter();
        double t1 = endParameter();
        List<Double> list = new ArrayList<Double>();
        for (double k : knots) {
            if (k > t0 && k < t1) {
                list.add(k);
            }
        }
        double[] result = new double[list.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = list.get(i);
        }
        return result;
    }

    @Override
    public String getStepType() {
        return "B_SPLINE_CURVE_WITH_KNOTS";
    }
}
