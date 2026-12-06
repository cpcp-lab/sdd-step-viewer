package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import geom.Vec3;
import step.build.TestModels;

/** Silhouette lines of the synthetic solids and of the flanged sleeve (task note 2026-12-06-2 §4). */
public class SilhouettesTest {

    private static final double EPS = 1e-9;

    private static List<Polyline> lines(String fixture, Vec3 toViewer) throws IOException {
        return Wireframe.of(TestModels.fixture(fixture), new EdgeTessellator()).silhouettes(toViewer);
    }

    /** Returns the lines' end points as "x,y,z-x,y,z" strings, rounded and sorted. */
    private static List<String> describe(List<Polyline> lines) {
        List<String> list = new ArrayList<String>();
        for (Polyline p : lines) {
            assertEquals(2, p.getPoints().size());
            assertNull(p.getEdge());
            assertEquals(false, p.isPlaceholder());
            list.add(round(p.getPoints().get(0)) + "-" + round(p.getPoints().get(1)));
        }
        Collections.sort(list);
        return list;
    }

    private static String round(Vec3 p) {
        return Math.round(p.getX() + 0.0) + "," + Math.round(p.getY() + 0.0) + "," + Math.round(p.getZ() + 0.0);
    }

    private static void assertLines(List<Polyline> lines, String... expected) {
        List<String> e = new ArrayList<String>();
        Collections.addAll(e, expected);
        Collections.sort(e);
        assertEquals(e, describe(lines));
    }

    @Test
    public void cylinderBoundedByTwoCircles() throws IOException {
        List<Polyline> fromX = lines("cylinder.step", Vec3.X);
        assertLines(fromX, "0,-5,0-0,-5,10", "0,5,0-0,5,10");
        for (Polyline p : fromX) {
            assertEquals(0, p.getPoints().get(0).getX(), EPS);
            assertEquals(10, p.getPoints().get(0).distance(p.getPoints().get(1)), EPS);
        }
        assertLines(lines("cylinder.step", Vec3.Y.negate()), "-5,0,0--5,0,10", "5,0,0-5,0,10");
        assertLines(lines("cylinder.step", Vec3.Z));
        assertLines(lines("cylinder.step", Vec3.Z.negate()));
    }

    @Test
    public void halfCylinderIsTrimmedByItsFace() throws IOException {
        // The curved face is the side y >= 0: only one of the two rulings lies on it.
        assertLines(lines("half-cylinder.step", Vec3.X), "0,5,0-0,5,10");
        assertLines(lines("half-cylinder.step", Vec3.X.negate()), "0,5,0-0,5,10");
        // From ±y, the rulings are the face's two straight edges, which are drawn as edges.
        assertLines(lines("half-cylinder.step", Vec3.Y));
        assertLines(lines("half-cylinder.step", Vec3.Y.negate()));
    }

    @Test
    public void cylinderWithASeam() throws IOException {
        assertLines(lines("cylinder-occ.step", Vec3.X), "0,-5,0-0,-5,10", "0,5,0-0,5,10");
        // The seam is at x = 5. Its ruling lies inside the face, but on the seam edge, which is
        // drawn already; so only the other ruling is returned.
        assertLines(lines("cylinder-occ.step", Vec3.Y), "-5,0,0--5,0,10");
    }

    @Test
    public void planarFacesHaveNone() throws IOException {
        assertLines(lines("cube.step", new Vec3(1, 1, 1)));
    }

    @Test
    public void linesBelongToTheirFace() throws IOException {
        List<Polyline> lines = lines("cylinder.step", Vec3.X);
        assertEquals("CYLINDRICAL_SURFACE", lines.get(0).getFace().getFaceGeometry().getStepType());
        assertSame(lines.get(0).getFace(), lines.get(1).getFace());
    }

    /**
     * The flanged sleeve: 2 lines per cylindrical face from the side, none from above. It has 8
     * cylindrical faces on 7 surfaces: the flange splits the outer cylinder into two faces.
     */
    @Test
    public void flangedSleeve() throws IOException {
        File parts = TestModels.datasetParts();
        assumeTrue("dataset not found: " + parts, parts.isDirectory());
        Wireframe w = Wireframe.of(TestModels.part("part_cf58dd1f28d8664f96c4e1ff"), new EdgeTessellator());
        for (Vec3 d : new Vec3[] {Vec3.X, Vec3.X.negate(), Vec3.Y, Vec3.Y.negate()}) {
            assertEquals(d.toString(), 16, w.silhouettes(d).size());
        }
        assertEquals(0, w.silhouettes(Vec3.Z).size());
        assertEquals(0, w.silhouettes(Vec3.Z.negate()).size());
    }
}
