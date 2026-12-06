package step.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import geom.Frame3;
import geom.Vec3;

public class CircleTest {

    private static final double EPS = 1e-12;

    private final Axis2Placement3D position = Shapes.tilted();
    private final Circle circle = new Circle(0, "", position, 2.5);
    private final Frame3 f = position.toFrame();

    @Test
    public void evaluateInATiltedFrame() {
        Vec3 c = f.getOrigin();
        assertEquals(0, c.add(f.getX().scale(2.5)).distance(circle.evaluate(0)), EPS);
        assertEquals(0, c.add(f.getY().scale(2.5)).distance(circle.evaluate(Math.PI / 2)), EPS);
        assertEquals(0, c.sub(f.getX().scale(2.5)).distance(circle.evaluate(Math.PI)), EPS);
    }

    @Test
    public void parameterOfIsTheInverse() {
        for (int i = 0; i < 16; i++) {
            double t = i * 2 * Math.PI / 16;
            assertEquals("t = " + t, t, circle.parameterOf(circle.evaluate(t)), 1e-9);
        }
        // modulo 2π: the result is in [0, 2π)
        assertEquals(1.5 * Math.PI, circle.parameterOf(circle.evaluate(-Math.PI / 2)), 1e-9);
    }

    @Test
    public void periodic() {
        assertTrue(circle.isPeriodic());
        assertEquals(2 * Math.PI, circle.period(), EPS);
        assertFalse(circle.isStraight());
    }
}
