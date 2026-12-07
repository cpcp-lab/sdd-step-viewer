package step.model;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import geom.Vec3;

/** Non-rational B-splines with knots (task note 2026-12-07-2 §4.1). */
public class BSplineCurveWithKnotsTest {

    private static final double EPS = 1e-12;

    static List<CartesianPoint> points(double[][] xyz) {
        List<CartesianPoint> list = new ArrayList<CartesianPoint>();
        for (double[] p : xyz) {
            list.add(Shapes.point(p[0], p[1], p[2]));
        }
        return list;
    }

    static BSplineCurveWithKnots curve(int degree, double[][] xyz, int[] multiplicities, double[] knots) {
        return new BSplineCurveWithKnots(0, "", degree, points(xyz), "UNSPECIFIED", "F", "F", multiplicities, knots,
                "UNSPECIFIED");
    }

    /** A clamped cubic with 6 control points and knots (0,0,0,0, 1, 2.5, 4,4,4,4). */
    private final double[][] cubicPoints = {{0, 0, 0}, {1, 2, 0}, {3, 3, 1}, {5, 1, 2}, {6, -1, 1}, {8, 0, 0}};
    private final BSplineCurveWithKnots cubic = curve(3, cubicPoints, new int[] {4, 1, 1, 4},
            new double[] {0, 1, 2.5, 4});

    @Test
    public void theKnotVectorIsExpanded() {
        assertArrayEquals(new double[] {0, 0, 0, 0, 1, 2.5, 4, 4, 4, 4}, cubic.getKnotVector(), 0);
        assertEquals(0, cubic.startParameter(), 0);
        assertEquals(4, cubic.endParameter(), 0);
        assertArrayEquals(new double[] {1, 2.5}, cubic.breaks(), 0);
        assertFalse(cubic.isPeriodic());
        assertFalse(cubic.isPiecewiseStraight());
    }

    @Test
    public void aClampedCurveStartsAndEndsAtItsEndControlPoints() {
        assertEquals(0, new Vec3(0, 0, 0).distance(cubic.evaluate(0)), EPS);
        assertEquals(0, new Vec3(8, 0, 0).distance(cubic.evaluate(4)), EPS);
        // Outside the range, the parameter is clamped.
        assertEquals(0, new Vec3(8, 0, 0).distance(cubic.evaluate(5)), EPS);
    }

    @Test
    public void degreeOneIsThePolylineOfItsControlPoints() {
        double[][] xyz = {{0, 0, 0}, {2, 0, 0}, {2, 3, 0}, {2, 3, 4}};
        BSplineCurveWithKnots polyline = curve(1, xyz, new int[] {2, 1, 1, 2}, new double[] {0, 1, 3, 4});
        assertTrue(polyline.isPiecewiseStraight());
        double[] at = {0, 1, 3, 4};
        for (int i = 0; i < 4; i++) {
            assertEquals(0, new Vec3(xyz[i][0], xyz[i][1], xyz[i][2]).distance(polyline.evaluate(at[i])), EPS);
        }
        // Halfway along the second span (t from 1 to 3).
        assertEquals(0, new Vec3(2, 1.5, 0).distance(polyline.evaluate(2)), EPS);
    }

    @Test
    public void aCubicBezierAgreesWithTheBernsteinForm() {
        double[][] xyz = {{0, 0, 0}, {1, 3, 0}, {4, 3, 2}, {5, 0, 1}};
        BSplineCurveWithKnots bezier = curve(3, xyz, new int[] {4, 4}, new double[] {0, 1});
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            double[] b = {(1 - t) * (1 - t) * (1 - t), 3 * t * (1 - t) * (1 - t), 3 * t * t * (1 - t), t * t * t};
            Vec3 expected = Vec3.ZERO;
            for (int j = 0; j < 4; j++) {
                expected = expected.add(new Vec3(xyz[j][0], xyz[j][1], xyz[j][2]).scale(b[j]));
            }
            assertEquals("t = " + t, 0, expected.distance(bezier.evaluate(t)), EPS);
        }
    }

    @Test
    public void anUnclampedCurveIsDefinedOverItsInnerKnots() {
        // Uniform knots 0..7 for a cubic with 4 control points: the range is [3, 4].
        double[][] xyz = {{0, 0, 0}, {1, 1, 0}, {2, 1, 0}, {3, 0, 0}};
        int[] ones = {1, 1, 1, 1, 1, 1, 1, 1};
        BSplineCurveWithKnots c = curve(3, xyz, ones, new double[] {0, 1, 2, 3, 4, 5, 6, 7});
        assertEquals(3, c.startParameter(), 0);
        assertEquals(4, c.endParameter(), 0);
        // The uniform cubic starts at (P0 + 4 P1 + P2) / 6.
        assertEquals(0, new Vec3(1, 5.0 / 6, 0).distance(c.evaluate(3)), EPS);
        assertEquals(0, c.breaks().length);
    }

    @Test
    public void parameterOfIsTheInverse() {
        Random random = new Random(6);
        for (int i = 0; i < 200; i++) {
            double t = 4 * random.nextDouble();
            assertEquals("t = " + t, t, cubic.parameterOf(cubic.evaluate(t)), 1e-9);
        }
        assertEquals(0, cubic.parameterOf(new Vec3(0, 0, 0)), 0);
        assertEquals(4, cubic.parameterOf(new Vec3(8, 0, 0)), 0);
        assertEquals(1, cubic.parameterOf(cubic.evaluate(1)), 1e-9);
    }

    @Test(timeout = 10000)
    public void parameterOfEndsOnANarrowRangeFarFromZero() {
        // The range [0.0235799, 0.0235827] is so narrow that 1e-12 of it is below the spacing
        // of doubles near 0.0236: the search must still stop.
        double t0 = 0.0235798843342451;
        double t1 = 0.0235827169473096;
        BSplineCurveWithKnots c = curve(3, cubicPoints, new int[] {4, 1, 1, 4},
                new double[] {t0, t0 + (t1 - t0) / 4, t0 + (t1 - t0) * 5 / 8, t1});
        Random random = new Random(7);
        for (int i = 0; i < 50; i++) {
            double t = t0 + (t1 - t0) * random.nextDouble();
            assertEquals("t = " + t, t, c.parameterOf(c.evaluate(t)), 1e-9 * (t1 - t0));
        }
    }

    @Test
    public void aClosedEdgeCoversTheWholeCurve() {
        double[][] xyz = {{0, 0, 0}, {2, 0, 0}, {2, 2, 0}, {0, 0, 0}};
        BSplineCurveWithKnots loop = curve(2, xyz, new int[] {3, 1, 3}, new double[] {0, 0.5, 1});
        VertexPoint v = Shapes.vertex(Vec3.ZERO);
        assertArrayEquals(new double[] {0, 1}, new EdgeCurve(0, "", v, v, loop, true).parameterRange(), 0);
        assertArrayEquals(new double[] {1, 0}, new EdgeCurve(0, "", v, v, loop, false).parameterRange(), 0);
    }

    @Test
    public void anEdgeAgainstTheCurve() {
        VertexPoint a = Shapes.vertex(cubic.evaluate(0.5));
        VertexPoint b = Shapes.vertex(cubic.evaluate(3));
        double[] range = new EdgeCurve(0, "", b, a, cubic, false).parameterRange();
        assertEquals(3, range[0], 1e-9);
        assertEquals(0.5, range[1], 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void tooFewControlPoints() {
        curve(3, new double[][] {{0, 0, 0}, {1, 0, 0}, {2, 0, 0}}, new int[] {3, 3}, new double[] {0, 1});
    }

    @Test(expected = IllegalArgumentException.class)
    public void multiplicitiesThatDoNotFit() {
        curve(3, cubicPoints, new int[] {4, 1, 4}, new double[] {0, 1, 4});
    }

    @Test(expected = IllegalArgumentException.class)
    public void decreasingKnots() {
        curve(3, cubicPoints, new int[] {4, 1, 1, 4}, new double[] {0, 2.5, 1, 4});
    }
}
