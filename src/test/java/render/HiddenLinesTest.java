package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import org.junit.Test;

import geom.Vec3;
import step.build.StepModel;
import step.build.TestModels;
import step.model.EdgeCurve;

/** Visible and hidden pieces of the lines of the synthetic solids (task note 2026-12-07-0 §4.1). */
public class HiddenLinesTest {

    private static List<LinePiece> pieces(String fixture, Vec3 toViewer) throws IOException {
        return Wireframe.of(TestModels.fixture(fixture), new EdgeTessellator()).pieces(toViewer);
    }

    /** Returns the pieces as "x,y,z-x,y,z:count" strings (ends rounded), sorted. */
    private static List<String> describe(List<LinePiece> pieces) {
        List<String> list = new ArrayList<String>();
        for (LinePiece p : pieces) {
            List<Vec3> pts = p.getPoints();
            list.add(round(pts.get(0)) + "-" + round(pts.get(pts.size() - 1)) + ":" + p.getOccluders());
        }
        Collections.sort(list);
        return list;
    }

    private static String round(Vec3 p) {
        return Math.round(p.getX() + 0.0) + "," + Math.round(p.getY() + 0.0) + "," + Math.round(p.getZ() + 0.0);
    }

    private static List<String> sorted(String... s) {
        List<String> list = new ArrayList<String>();
        Collections.addAll(list, s);
        Collections.sort(list);
        return list;
    }

    /** Returns the pieces of the silhouette lines, or of the edges, of {@code pieces}. */
    private static List<LinePiece> select(List<LinePiece> pieces, boolean silhouettes) {
        List<LinePiece> list = new ArrayList<LinePiece>();
        for (LinePiece p : pieces) {
            if ((p.getLine().getEdge() == null) == silhouettes) {
                list.add(p);
            }
        }
        return list;
    }

    /** Returns the pieces of the circle edges that lie at height {@code z}. */
    private static List<LinePiece> circle(List<LinePiece> pieces, double z) {
        List<LinePiece> list = new ArrayList<LinePiece>();
        for (LinePiece p : select(pieces, false)) {
            if (p.getLine().getPoints().size() > 2 && Math.abs(p.getPoints().get(0).getZ() - z) < 1e-9) {
                list.add(p);
            }
        }
        return list;
    }

    @Test
    public void cubeFromAnIsometricDirection() throws IOException {
        // The three edges at the back corner (0, 0, 0) are hidden behind one face; the others are visible.
        assertEquals(sorted(
                "0,0,0-0,0,10:1", "0,0,0-10,0,0:1", "0,10,0-0,0,0:1",
                "10,0,0-10,10,0:0", "10,10,0-0,10,0:0", "0,0,10-10,0,10:0", "10,0,10-10,10,10:0",
                "10,10,10-0,10,10:0", "0,10,10-0,0,10:0", "10,0,0-10,0,10:0", "10,10,0-10,10,10:0",
                "0,10,0-0,10,10:0"),
                describe(pieces("cube.step", new Vec3(1, 1, 1))));
    }

    @Test
    public void cubeFromAbove() throws IOException {
        // The bottom edges are exactly behind the top ones, and the vertical edges are seen end-on.
        assertEquals(sorted(
                "0,0,10-10,0,10:0", "10,0,10-10,10,10:0", "10,10,10-0,10,10:0", "0,10,10-0,0,10:0",
                "0,0,0-10,0,0:1", "10,0,0-10,10,0:1", "10,10,0-0,10,0:1", "0,10,0-0,0,0:1",
                "0,0,0-0,0,10:1", "10,0,0-10,0,10:1", "10,10,0-10,10,10:1", "0,10,0-0,10,10:1"),
                describe(pieces("cube.step", Vec3.Z)));
    }

    @Test
    public void cylinderFromTheSide() throws IOException {
        List<LinePiece> all = pieces("cylinder.step", Vec3.X);
        assertEquals(sorted("0,-5,0-0,-5,10:0", "0,5,0-0,5,10:0"), describe(select(all, true)));
        for (double z : new double[] {0, 10}) {
            // From (5, 0) round to the silhouette at y = 5, behind to y = -5, and back to (5, 0).
            assertEquals(sorted("5,0," + (int) z + "-0,5," + (int) z + ":0", "0,5," + (int) z + "-0,-5," + (int) z + ":1",
                    "0,-5," + (int) z + "-5,0," + (int) z + ":0"), describe(circle(all, z)));
            for (LinePiece p : circle(all, z)) {
                for (Vec3 q : p.getPoints()) {
                    assertTrue(p.isVisible() ? q.getX() >= -1e-9 : q.getX() <= 1e-9);
                }
            }
        }
    }

    @Test
    public void holeFromTheSide() throws IOException {
        List<LinePiece> all = pieces("block-hole.step", Vec3.X);
        // The hole's outlines lie inside the block, behind the face x = 10.
        assertEquals(sorted("0,-3,0-0,-3,10:1", "0,3,0-0,3,10:1"), describe(select(all, true)));
        for (LinePiece p : select(all, true)) {
            assertNull(p.getLine().getEdge());
        }
    }

    @Test
    public void holeFromAbove() throws IOException {
        List<LinePiece> all = pieces("block-hole.step", Vec3.Z);
        assertEquals(1, circle(all, 10).size());
        assertEquals(0, circle(all, 10).get(0).getOccluders());
        assertEquals(1, circle(all, 0).size());
        assertEquals(1, circle(all, 0).get(0).getOccluders());
    }

    @Test
    public void bottomOfTheHolePartlyVisible() throws IOException {
        // Seen steeply from +X and above, the far part of the bottom circle shows through the hole:
        // where 3 cos u + 10 / 3 lies inside the circle at the top, i.e. cos u < -5 / 9.
        List<LinePiece> bottom = circle(pieces("block-hole.step", new Vec3(1, 0, 3)), 0);
        double visible = 0;
        int hidden = 0;
        for (LinePiece p : bottom) {
            List<Vec3> pts = p.getPoints();
            if (p.isVisible()) {
                for (Vec3 q : pts) {
                    assertTrue(q.toString(), q.getX() / 3 < -5.0 / 9 + 0.01);
                }
                for (int i = 0; i + 1 < pts.size(); i++) {
                    visible += pts.get(i).distance(pts.get(i + 1));
                }
            } else {
                hidden++;
            }
        }
        assertTrue(hidden > 0);
        // The visible arc spans 2 acos(5 / 9), about 112.5 degrees, within one segment.
        double expected = 3 * 2 * Math.acos(5.0 / 9);
        assertEquals(expected, visible, 3 * 2 * Math.PI / 64);
    }

    @Test
    public void withoutFacesEveryLineIsVisible() {
        List<Vec3> pts = new ArrayList<Vec3>();
        pts.add(Vec3.ZERO);
        pts.add(Vec3.X);
        Polyline line = new Polyline(null, pts, false);
        List<LinePiece> pieces = HiddenLines.none().classify(Collections.singletonList(line), Vec3.Z);
        assertEquals(1, pieces.size());
        assertTrue(pieces.get(0).isVisible());
        assertEquals(pts, pieces.get(0).getPoints());
    }

    /** Returns a random unit vector whose components all have a size of at least {@code min}. */
    private static Vec3 randomDirection(Random random, double min) {
        while (true) {
            Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            if (Math.abs(d.getX()) >= min && Math.abs(d.getY()) >= min && Math.abs(d.getZ()) >= min) {
                return d;
            }
        }
    }

    /** Pieces with a count of 2 on a convex solid are allowed if shorter than this many tolerances. */
    private static final double GRAZING_PIECE_TOLERANCES = 20;

    @Test
    public void convexSolidsInRandomDirections() throws IOException {
        // A ray leaves a convex solid only once, so no point of it is behind two faces. The one
        // exception is a ray that grazes a face near its edge: it may also meet the next face
        // within the tolerance of its boundary (task note 2026-12-07-1 §6.2). Such pieces are
        // short, and their count changes only their shade, never whether they are hidden.
        Random random = new Random(3);
        for (String fixture : new String[] {"cube.step", "cylinder.step"}) {
            StepModel model = TestModels.fixture(fixture);
            EdgeTessellator tess = new EdgeTessellator();
            Wireframe w = Wireframe.of(model, tess);
            double tolerance = new HiddenLines(FaceDomain.allOf(model, tess)).getTolerance();
            for (int n = 0; n < 200; n++) {
                Vec3 d = randomDirection(random, 0);
                for (LinePiece p : w.pieces(d)) {
                    assertTrue(fixture + " from " + d + ": " + p, p.getOccluders() == 0 || p.getOccluders() == 1
                            || p.getOccluders() == 2 && length(p) < GRAZING_PIECE_TOLERANCES * tolerance);
                }
            }
        }
    }

    private static double length(LinePiece piece) {
        double length = 0;
        List<Vec3> pts = piece.getPoints();
        for (int i = 1; i < pts.size(); i++) {
            length += pts.get(i).distance(pts.get(i - 1));
        }
        return length;
    }

    @Test
    public void cubeInRandomDirectionsThatSeeThreeFaces() throws IOException {
        // Seen with all three faces at one corner in front, 9 edges are visible and the 3 edges at
        // the opposite corner are hidden behind one face, as in the isometric view.
        Wireframe w = Wireframe.of(TestModels.fixture("cube.step"), new EdgeTessellator());
        Random random = new Random(4);
        for (int n = 0; n < 50; n++) {
            Vec3 d = randomDirection(random, 0.1);
            Map<EdgeCurve, List<LinePiece>> byEdge = new IdentityHashMap<EdgeCurve, List<LinePiece>>();
            for (LinePiece p : w.pieces(d)) {
                List<LinePiece> list = byEdge.get(p.getLine().getEdge());
                if (list == null) {
                    list = new ArrayList<LinePiece>();
                    byEdge.put(p.getLine().getEdge(), list);
                }
                list.add(p);
            }
            assertEquals(12, byEdge.size());
            int visible = 0;
            int hidden = 0;
            for (List<LinePiece> pieces : byEdge.values()) {
                if (pieces.size() == 1 && pieces.get(0).getOccluders() == 0) {
                    visible++;
                } else {
                    for (LinePiece p : pieces) {
                        assertEquals("from " + d, 1, p.getOccluders());
                    }
                    hidden++;
                }
            }
            assertEquals("from " + d, 9, visible);
            assertEquals("from " + d, 3, hidden);
        }
    }

    /** Returns {visible length, hidden length} of the pieces. */
    private static double[] lengths(List<LinePiece> pieces) {
        double[] l = new double[2];
        for (LinePiece p : pieces) {
            l[p.isVisible() ? 0 : 1] += length(p);
        }
        return l;
    }

    /** Returns the pieces of the edges whose first point is at height {@code z}, or of the silhouette lines. */
    private static List<LinePiece> byKind(List<LinePiece> pieces, double z, boolean silhouettes) {
        List<LinePiece> list = new ArrayList<LinePiece>();
        for (LinePiece p : select(pieces, silhouettes)) {
            if (silhouettes || Math.abs(p.getLine().getPoints().get(0).getZ() - z) < 1e-9) {
                list.add(p);
            }
        }
        return list;
    }

    @Test
    public void nurbsCirclesAreClassifiedLikeCircles() throws IOException {
        // cylinder-nurbs.step writes the circles of cylinder.step as rational B-splines. Their
        // polylines differ (the B-spline's parameter is not the angle), so the lengths of the
        // visible and hidden parts are compared, within 1 %.
        Vec3[] directions = {new Vec3(1, 0, 0), new Vec3(1, 1, 1), new Vec3(1, 0, -1), new Vec3(0.3, -1, 0.5)};
        for (Vec3 d : directions) {
            List<LinePiece> circles = pieces("cylinder.step", d);
            List<LinePiece> nurbs = pieces("cylinder-nurbs.step", d);
            for (int k = 0; k < 3; k++) {
                double z = k == 0 ? 0 : 10;
                boolean silhouettes = k == 2;
                double[] expected = lengths(byKind(circles, z, silhouettes));
                double[] actual = lengths(byKind(nurbs, z, silhouettes));
                for (int i = 0; i < 2; i++) {
                    assertEquals("from " + d + ", kind " + k + ", " + (i == 0 ? "visible" : "hidden"), expected[i],
                            actual[i], 0.01 * (expected[0] + expected[1]));
                }
            }
        }
    }

    @Test
    public void slantedCylinderFromTheSide() throws IOException {
        // From +X, the ellipse is split at the two silhouette lines (y = ±5): its half with x > 0
        // is visible, and its half with x < 0 is hidden behind the cylinder.
        List<LinePiece> top = new ArrayList<LinePiece>();
        for (LinePiece p : select(pieces("slanted-cylinder.step", Vec3.X), false)) {
            if (p.getLine().getPoints().get(0).getZ() > 1) {
                top.add(p);
            }
        }
        // The edge starts and ends at the vertex (5, 0, 12.5), in the visible half, so the
        // visible half is two pieces, one on each side of the vertex.
        assertEquals(3, top.size());
        Vec3 vertex = new Vec3(5, 0, 12.5);
        int visible = 0;
        for (LinePiece p : top) {
            List<Vec3> pts = p.getPoints();
            Vec3 middle = pts.get(pts.size() / 2);
            assertEquals(p.toString(), p.isVisible() ? 0 : 1, p.getOccluders());
            assertTrue(p.toString(), p.isVisible() == middle.getX() > 0);
            for (Vec3 end : new Vec3[] {pts.get(0), pts.get(pts.size() - 1)}) {
                assertTrue(p + " ends at " + end, Math.abs(Math.abs(end.getY()) - 5) < 1e-3
                        || end.distance(vertex) < 1e-9);
            }
            visible += p.isVisible() ? 1 : 0;
        }
        assertEquals(2, visible);
    }

    @Test
    public void aFaceDoesNotHideItsOwnImpreciseEdges() throws IOException {
        // The bottom plane of imprecise-cube.step lies 5e-6 below its edges, within the
        // tolerance. Seen from the front, slightly below, the ray from a bottom edge meets that
        // plane at t = 5e-6 / sin(angle), beyond the tolerance and inside the face: it is the
        // edge's own face, and must not hide it (task note 2026-12-07-2 §6.2).
        double offset = 5e-6;
        Vec3 toViewer = new Vec3(0, -1, -0.1).normalize();
        StepModel model = TestModels.fixture("imprecise-cube.step");
        EdgeTessellator tessellator = new EdgeTessellator();
        double tolerance = new HiddenLines(FaceDomain.allOf(model, tessellator)).getTolerance();
        assertTrue("offset within the tolerance", offset < tolerance);
        double t = offset / -toViewer.getZ();
        assertTrue("hit beyond the tolerance", t > tolerance);
        // Visible faces: front and bottom. The four bottom edges are visible all along.
        List<LinePiece> pieces = Wireframe.of(model, tessellator).pieces(toViewer);
        int bottom = 0;
        for (LinePiece p : pieces) {
            List<Vec3> pts = p.getLine().getPoints();
            if (pts.get(0).getZ() == 0 && pts.get(pts.size() - 1).getZ() == 0) {
                assertEquals(p.toString(), 0, p.getOccluders());
                bottom++;
            }
        }
        assertEquals(4, bottom);
    }
}
