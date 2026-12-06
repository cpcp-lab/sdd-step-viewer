package step.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import geom.Vec3;

public class LineTest {

    private static final double EPS = 1e-12;

    @Test
    public void evaluateUsesTheMagnitude() {
        // dir (0, 3, 4) is normalized to (0, 0.6, 0.8), then scaled by the magnitude 10.
        Line line = Shapes.line(new Vec3(1, 1, 1), new Vec3(0, 3, 4), 10);
        assertEquals(0, new Vec3(1, 7, 9).distance(line.evaluate(1)), EPS);
        assertEquals(0, new Vec3(1, -2, -3).distance(line.evaluate(-0.5)), EPS);
    }

    @Test
    public void parameterOf() {
        Line line = Shapes.line(new Vec3(1, 1, 1), new Vec3(0, 3, 4), 10);
        assertEquals(1, line.parameterOf(new Vec3(1, 7, 9)), EPS);
        assertEquals(0.25, line.parameterOf(line.evaluate(0.25)), EPS);
        // a point off the line maps to the foot of its perpendicular
        assertEquals(1, line.parameterOf(new Vec3(5, 7, 9)), EPS);
    }

    @Test
    public void kind() {
        Line line = Shapes.line(Vec3.ZERO, Vec3.X, 1);
        assertTrue(line.isStraight());
        assertFalse(line.isPeriodic());
        assertEquals("LINE", line.getStepType());
    }
}
