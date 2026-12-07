package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import geom.Vec3;
import step.build.TestModels;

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
}
