package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import geom.Vec3;
import step.model.Axis2Placement3D;
import step.model.CartesianPoint;
import step.model.Circle;
import step.model.Direction;
import step.model.EdgeCurve;
import step.model.Line;
import step.model.Vector;
import step.model.VertexPoint;

public class EdgeTessellatorTest {

    private static final double EPS = 1e-9;

    private final EdgeTessellator tessellator = new EdgeTessellator();

    private static VertexPoint vertex(double x, double y, double z) {
        return new VertexPoint(0, "", new CartesianPoint(0, "", new Vec3(x, y, z)));
    }

    private static Circle circle(double r) {
        Axis2Placement3D p = new Axis2Placement3D(0, "", new CartesianPoint(0, "", Vec3.ZERO),
                new Direction(0, "", Vec3.Z), new Direction(0, "", Vec3.X));
        return new Circle(0, "", p, r);
    }

    @Test
    public void lineGivesTwoPoints() {
        VertexPoint a = vertex(0, 0, 0);
        VertexPoint b = vertex(3, 0, 0);
        Line line = new Line(0, "", new CartesianPoint(0, "", Vec3.ZERO),
                new Vector(0, "", new Direction(0, "", Vec3.X), 1));
        Polyline p = tessellator.tessellate(new EdgeCurve(0, "", a, b, line, true));
        assertEquals(2, p.getPoints().size());
        assertFalse(p.isPlaceholder());
    }

    @Test
    public void fullCircleGives65Points() {
        VertexPoint v = vertex(2, 0, 0);
        Polyline p = tessellator.tessellate(new EdgeCurve(0, "", v, v, circle(2), true));
        List<Vec3> pts = p.getPoints();
        assertEquals(65, pts.size());
        assertEquals(pts.get(0), pts.get(64));
        for (Vec3 q : pts) {
            assertEquals(2, q.length(), EPS);
        }
    }

    @Test
    public void arcRunsFromStartToEnd() {
        VertexPoint north = vertex(0, 3, 0);
        VertexPoint south = vertex(0, -3, 0);
        // against the curve from north to south: through east (3, 0, 0)
        Polyline p = tessellator.tessellate(new EdgeCurve(0, "", north, south, circle(3), false));
        List<Vec3> pts = p.getPoints();
        assertEquals(33, pts.size()); // half a turn: 32 segments
        assertSame(north.point(), pts.get(0));
        assertSame(south.point(), pts.get(32));
        assertEquals(0, new Vec3(3, 0, 0).distance(pts.get(16)), EPS);
        for (Vec3 q : pts) {
            assertEquals(3, q.length(), EPS);
            assertTrue(q.getX() >= -EPS);
        }
    }

    @Test
    public void edgeWithoutCurveGivesAPlaceholder() {
        Polyline p = tessellator.tessellate(new EdgeCurve(0, "", vertex(0, 0, 0), vertex(1, 1, 0), null, true));
        assertTrue(p.isPlaceholder());
        assertEquals(2, p.getPoints().size());
    }
}
