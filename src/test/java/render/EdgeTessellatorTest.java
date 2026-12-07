package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import geom.Vec3;
import step.model.Axis2Placement3D;
import step.model.BSplineCurveWithKnots;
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

    private static BSplineCurveWithKnots spline(int degree, double[][] xyz, int[] multiplicities, double[] knots) {
        List<CartesianPoint> points = new ArrayList<CartesianPoint>();
        for (double[] p : xyz) {
            points.add(new CartesianPoint(0, "", new Vec3(p[0], p[1], p[2])));
        }
        return new BSplineCurveWithKnots(0, "", degree, points, "UNSPECIFIED", "F", "F", multiplicities, knots,
                "UNSPECIFIED");
    }

    @Test
    public void degreeOneBSplineGivesItsControlPoints() {
        double[][] xyz = {{0, 0, 0}, {2, 0, 0}, {2, 3, 0}, {2, 3, 4}};
        BSplineCurveWithKnots s = spline(1, xyz, new int[] {2, 1, 1, 2}, new double[] {0, 1, 3, 4});
        Polyline p = tessellator.tessellate(new EdgeCurve(0, "", vertex(0, 0, 0), vertex(2, 3, 4), s, true));
        assertEquals(4, p.getPoints().size());
        for (int i = 0; i < 4; i++) {
            assertEquals(0, new Vec3(xyz[i][0], xyz[i][1], xyz[i][2]).distance(p.getPoints().get(i)), EPS);
        }
        // Against the curve, and over part of it: from t = 2 back to t = 0.
        Polyline back = tessellator.tessellate(new EdgeCurve(0, "", vertex(2, 1.5, 0), vertex(0, 0, 0), s, false));
        assertEquals(3, back.getPoints().size()); // (2,1.5,0), the knot at t = 1, (0,0,0)
        assertEquals(0, new Vec3(2, 0, 0).distance(back.getPoints().get(1)), EPS);
    }

    @Test
    public void cubicBSplineGivesAtLeastSegmentsPerTurn() {
        double[][] xyz = {{0, 0, 0}, {1, 2, 0}, {3, 3, 1}, {5, 1, 2}, {6, -1, 1}, {8, 0, 0}};
        BSplineCurveWithKnots s = spline(3, xyz, new int[] {4, 1, 1, 4}, new double[] {0, 1, 2.5, 4});
        Polyline p = tessellator.tessellate(new EdgeCurve(0, "", vertex(0, 0, 0), vertex(8, 0, 0), s, true));
        List<Vec3> pts = p.getPoints();
        // 3 pieces of max(2, ceil(64 / 3)) = 22 segments each.
        assertEquals(3 * 22 + 1, pts.size());
        assertEquals(0, new Vec3(0, 0, 0).distance(pts.get(0)), 0);
        assertEquals(0, new Vec3(8, 0, 0).distance(pts.get(pts.size() - 1)), 0);
        assertEquals(0, s.evaluate(1).distance(pts.get(22)), EPS); // a knot is a point of the polyline
        assertFalse(p.isPlaceholder());
    }
}
