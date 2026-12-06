package step.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import geom.Vec3;

public class EdgeCurveTest {

    private static final double EPS = 1e-9;

    private final Circle unit = Shapes.circleXY(1);
    private final VertexPoint east = Shapes.vertex(new Vec3(1, 0, 0)); // t = 0
    private final VertexPoint north = Shapes.vertex(new Vec3(0, 1, 0)); // t = π/2
    private final VertexPoint south = Shapes.vertex(new Vec3(0, -1, 0)); // t = 3π/2

    private static void assertRange(double t0, double t1, double[] range) {
        assertEquals("t0", t0, range[0], EPS);
        assertEquals("t1", t1, range[1], EPS);
    }

    private static Vec3 middle(EdgeCurve e) {
        double[] r = e.parameterRange();
        return e.getEdgeGeometry().evaluate((r[0] + r[1]) / 2);
    }

    @Test
    public void lineEdge() {
        Line line = Shapes.line(new Vec3(0, 0, 0), Vec3.X, 2);
        VertexPoint a = Shapes.vertex(new Vec3(1, 0, 0));
        VertexPoint b = Shapes.vertex(new Vec3(4, 0, 0));
        assertRange(0.5, 2, new EdgeCurve(0, "", a, b, line, true).parameterRange());
        assertRange(2, 0.5, new EdgeCurve(0, "", b, a, line, false).parameterRange());
    }

    @Test
    public void arcWithSameSense() {
        EdgeCurve e = new EdgeCurve(0, "", east, north, unit, true);
        assertRange(0, Math.PI / 2, e.parameterRange());
    }

    @Test
    public void arcAcrossAngleZero() {
        // counterclockwise from south (3π/2) to north (π/2 + 2π), through east
        EdgeCurve e = new EdgeCurve(0, "", south, north, unit, true);
        assertRange(1.5 * Math.PI, 2.5 * Math.PI, e.parameterRange());
        assertEquals(0, new Vec3(1, 0, 0).distance(middle(e)), EPS);
    }

    @Test
    public void arcAgainstTheCurve() {
        // from north to south against the curve: clockwise, through east
        EdgeCurve e = new EdgeCurve(0, "", north, south, unit, false);
        assertRange(Math.PI / 2, -Math.PI / 2, e.parameterRange());
        assertEquals(0, new Vec3(1, 0, 0).distance(middle(e)), EPS);
        // with sameSense .T., the same vertices give the other half, through west
        EdgeCurve f = new EdgeCurve(0, "", north, south, unit, true);
        assertEquals(0, new Vec3(-1, 0, 0).distance(middle(f)), EPS);
    }

    @Test
    public void closedEdge() {
        EdgeCurve e = new EdgeCurve(0, "", east, east, unit, true);
        assertTrue(e.isClosed());
        assertRange(0, 2 * Math.PI, e.parameterRange());
        assertRange(0, -2 * Math.PI, new EdgeCurve(0, "", east, east, unit, false).parameterRange());
        assertEquals(1, e.children().size());
    }

    @Test
    public void edgeWithoutCurve() {
        EdgeCurve e = new EdgeCurve(0, "", east, north, null, true);
        assertFalse(e.hasCurve());
        assertSame(east, e.start());
        assertSame(north, e.end());
    }

    @Test
    public void orientedEdgeSwapsItsVertices() {
        EdgeCurve e = new EdgeCurve(0, "", east, north, unit, true);
        OrientedEdge forward = new OrientedEdge(0, "", e, true);
        OrientedEdge backward = new OrientedEdge(0, "", e, false);
        assertSame(east, forward.start());
        assertSame(north, forward.end());
        assertSame(north, backward.start());
        assertSame(east, backward.end());
    }
}
