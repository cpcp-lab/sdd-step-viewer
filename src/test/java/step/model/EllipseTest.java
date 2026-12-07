package step.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import geom.Frame3;
import geom.Vec3;

/** The ellipse (task note 2026-12-07-2 §4.1). */
public class EllipseTest {

    private static final double EPS = 1e-12;

    private final Axis2Placement3D position = Shapes.tilted();
    private final Ellipse ellipse = new Ellipse(0, "", position, 4, 1.5);
    private final Frame3 f = position.toFrame();

    @Test
    public void evaluateInATiltedFrame() {
        Vec3 c = f.getOrigin();
        assertEquals(0, c.add(f.getX().scale(4)).distance(ellipse.evaluate(0)), EPS);
        assertEquals(0, c.add(f.getY().scale(1.5)).distance(ellipse.evaluate(Math.PI / 2)), EPS);
        assertEquals(0, c.sub(f.getX().scale(4)).distance(ellipse.evaluate(Math.PI)), EPS);
    }

    @Test
    public void parameterOfIsTheInverse() {
        for (int i = 0; i < 16; i++) {
            double t = i * 2 * Math.PI / 16 + 0.1;
            assertEquals("t = " + t, t, ellipse.parameterOf(ellipse.evaluate(t)), 1e-9);
        }
    }

    @Test
    public void periodic() {
        assertTrue(ellipse.isPeriodic());
        assertEquals(2 * Math.PI, ellipse.period(), 0);
    }

    @Test
    public void arcAgainstTheCurveAcrossAngleZero() {
        // From t = π/2 back to t = -π/2 (= 3π/2), through t = 0, against the curve.
        Ellipse e = new Ellipse(0, "", Shapes.placement(Vec3.ZERO, Vec3.Z, Vec3.X), 3, 2);
        EdgeCurve edge = new EdgeCurve(0, "", Shapes.vertex(new Vec3(0, 2, 0)), Shapes.vertex(new Vec3(0, -2, 0)), e,
                false);
        double[] range = edge.parameterRange();
        assertEquals(Math.PI / 2, range[0], 1e-9);
        assertEquals(-Math.PI / 2, range[1], 1e-9);
        assertEquals(0, new Vec3(3, 0, 0).distance(e.evaluate((range[0] + range[1]) / 2)), 1e-9);
    }

    @Test(expected = IllegalArgumentException.class)
    public void aZeroSemiAxisIsRejected() {
        new Ellipse(0, "", position, 1, 0);
    }
}
