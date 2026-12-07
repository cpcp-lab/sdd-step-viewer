package step.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import geom.Vec3;

/** Rational B-splines with knots (task note 2026-12-07-2 §4.1). */
public class RationalBSplineCurveWithKnotsTest {

    private static final double EPS = 1e-12;
    private static final double W = Math.sqrt(0.5);

    /** The full circle of radius 5 about the z axis, as in Part21ReaderTest (#30). */
    static RationalBSplineCurveWithKnots circle(double r, double[] weights) {
        double[][] xyz = {{r, 0, 0}, {r, r, 0}, {0, r, 0}, {-r, r, 0}, {-r, 0, 0}, {-r, -r, 0}, {0, -r, 0},
            {r, -r, 0}, {r, 0, 0}};
        return new RationalBSplineCurveWithKnots(0, "", 2, BSplineCurveWithKnotsTest.points(xyz), "UNSPECIFIED", "T",
                "F", new int[] {3, 2, 2, 2, 3}, new double[] {0, 0.25, 0.5, 0.75, 1}, "UNSPECIFIED", weights);
    }

    private final RationalBSplineCurveWithKnots circle = circle(5, new double[] {1, W, 1, W, 1, W, 1, W, 1});

    @Test
    public void theFullCircleLiesOnItsCircle() {
        for (int i = 0; i <= 100; i++) {
            Vec3 p = circle.evaluate(i / 100.0);
            assertEquals(5, Math.hypot(p.getX(), p.getY()), EPS);
            assertEquals(0, p.getZ(), EPS);
        }
    }

    @Test
    public void itPassesThroughItsControlPointsOfWeightOne() {
        assertEquals(0, new Vec3(5, 0, 0).distance(circle.evaluate(0)), EPS);
        assertEquals(0, new Vec3(0, 5, 0).distance(circle.evaluate(0.25)), EPS);
        assertEquals(0, new Vec3(-5, 0, 0).distance(circle.evaluate(0.5)), EPS);
        assertEquals(0, new Vec3(0, -5, 0).distance(circle.evaluate(0.75)), EPS);
        assertEquals(0.25, circle.parameterOf(new Vec3(0, 5, 0)), 1e-9);
    }

    @Test
    public void weightsOfOneGiveTheNonRationalCurve() {
        RationalBSplineCurveWithKnots ones = circle(5, new double[] {1, 1, 1, 1, 1, 1, 1, 1, 1});
        BSplineCurveWithKnots plain = BSplineCurveWithKnotsTest.curve(2, new double[][] {{5, 0, 0}, {5, 5, 0},
            {0, 5, 0}, {-5, 5, 0}, {-5, 0, 0}, {-5, -5, 0}, {0, -5, 0}, {5, -5, 0}, {5, 0, 0}},
                new int[] {3, 2, 2, 2, 3}, new double[] {0, 0.25, 0.5, 0.75, 1});
        for (int i = 0; i <= 20; i++) {
            assertEquals(0, plain.evaluate(i / 20.0).distance(ones.evaluate(i / 20.0)), EPS);
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void aWeightThatIsNotPositive() {
        circle(5, new double[] {1, W, 1, W, 0, W, 1, W, 1});
    }

    @Test(expected = IllegalArgumentException.class)
    public void missingWeights() {
        circle(5, new double[] {1, W, 1});
    }
}
