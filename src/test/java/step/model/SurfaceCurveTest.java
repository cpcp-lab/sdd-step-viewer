package step.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import geom.Vec3;

public class SurfaceCurveTest {

    private static final double EPS = 1e-12;

    @Test
    public void delegatesToTheCircle() {
        Circle circle = new Circle(0, "", Shapes.tilted(), 2);
        SurfaceCurve sc = new SurfaceCurve(1, "", circle);
        assertSame(circle, sc.getCurve3d());
        for (int i = 0; i < 8; i++) {
            double t = i * 0.7;
            assertEquals(0, circle.evaluate(t).distance(sc.evaluate(t)), EPS);
        }
        Vec3 p = circle.evaluate(2);
        assertEquals(circle.parameterOf(p), sc.parameterOf(p), EPS);
        assertTrue(sc.isPeriodic());
        assertEquals(circle.period(), sc.period(), EPS);
        assertFalse(sc.isStraight());
        assertEquals("SURFACE_CURVE", sc.getStepType());
    }

    @Test
    public void seamCurveDelegatesToTheLine() {
        Line line = Shapes.line(new Vec3(5, 0, 0), Vec3.Z, 10);
        SeamCurve seam = new SeamCurve(2, "", line);
        assertEquals(0, line.evaluate(0.3).distance(seam.evaluate(0.3)), EPS);
        assertEquals(0.5, seam.parameterOf(new Vec3(5, 0, 5)), EPS);
        assertTrue(seam.isStraight());
        assertFalse(seam.isPeriodic());
        assertEquals("SEAM_CURVE", seam.getStepType());
    }

    @Test
    public void delegatesToTheBSpline() {
        RationalBSplineCurveWithKnots spline = RationalBSplineCurveWithKnotsTest.circle(5,
                new double[] {1, 0.5, 1, 0.5, 1, 0.5, 1, 0.5, 1});
        SurfaceCurve sc = new SurfaceCurve(1, "", spline);
        assertEquals(0, spline.evaluate(0.3).distance(sc.evaluate(0.3)), EPS);
        assertEquals(3, sc.breaks().length);
        assertEquals(1, sc.parameterBounds()[1], 0);
        assertFalse(sc.isPiecewiseStraight());
        assertTrue(new SurfaceCurve(1, "", Shapes.line(Vec3.ZERO, Vec3.X, 1)).isPiecewiseStraight());
    }
}
