package step.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import geom.Vec3;
import step.model.AdvancedFace;
import step.model.ClosedShell;
import step.model.CylindricalSurface;
import step.model.EdgeCurve;
import step.model.Edge;
import step.model.EdgeLoop;
import step.model.FaceOuterBound;
import step.model.ManifoldSolidBrep;
import step.model.OrientedEdge;
import step.model.SeamCurve;
import step.model.StepEntity;
import step.model.SurfaceCurve;
import step.model.Vertex;

/** Builds the synthetic solids of {@code src/test/resources/step/} (task note §4.2). */
public class SyntheticBuildTest {

    private static ClosedShell shell(StepModel m) {
        assertEquals(1, m.getSolids().size());
        ManifoldSolidBrep solid = m.getSolids().get(0);
        return solid.getOuter();
    }

    private static void assertCounts(String name, int vertices, int edges, int faces, int loops) throws IOException {
        StepModel m = TestModels.fixture(name);
        ClosedShell shell = shell(m);
        assertEquals(name + " vertices", vertices, shell.collect(Vertex.class).size());
        assertEquals(name + " edges", edges, shell.collect(EdgeCurve.class).size());
        assertEquals(name + " faces", faces, shell.collect(AdvancedFace.class).size());
        assertEquals(name + " loops", loops, shell.collect(EdgeLoop.class).size());
    }

    private static List<String> sortedPoints(StepModel m) {
        List<String> list = new ArrayList<String>();
        for (Vertex v : shell(m).collect(Vertex.class)) {
            Vec3 p = v.point();
            list.add("(" + (int) p.getX() + "," + (int) p.getY() + "," + (int) p.getZ() + ")");
        }
        Collections.sort(list);
        return list;
    }

    @Test
    public void counts() throws IOException {
        assertCounts("cube.step", 8, 12, 6, 6);
        assertCounts("cylinder.step", 2, 2, 3, 4);
        assertCounts("half-cylinder.step", 4, 6, 4, 4);
        assertCounts("cylinder-occ.step", 2, 3, 3, 3);
        assertCounts("unsupported.step", 4, 6, 4, 4);
    }

    @Test
    public void noWarnings() throws IOException {
        for (String name : new String[] {"cube.step", "cylinder.step", "half-cylinder.step", "cylinder-occ.step"}) {
            assertEquals(name, Collections.<String>emptyList(), TestModels.fixture(name).getWarnings());
        }
    }

    @Test
    public void vertexCoordinates() throws IOException {
        List<String> cube = sortedPoints(TestModels.fixture("cube.step"));
        assertEquals("[(0,0,0), (0,0,10), (0,10,0), (0,10,10), (10,0,0), (10,0,10), (10,10,0), (10,10,10)]",
                cube.toString());
        assertEquals("[(5,0,0), (5,0,10)]", sortedPoints(TestModels.fixture("cylinder.step")).toString());
        assertEquals("[(-5,0,0), (-5,0,10), (5,0,0), (5,0,10)]",
                sortedPoints(TestModels.fixture("half-cylinder.step")).toString());
    }

    @Test
    public void eachCubeEdgeIsSharedByTwoFacesWithOppositeOrientations() throws IOException {
        ClosedShell shell = shell(TestModels.fixture("cube.step"));
        List<OrientedEdge> oriented = shell.collect(OrientedEdge.class);
        assertEquals(24, oriented.size());
        Map<Edge, int[]> uses = new IdentityHashMap<Edge, int[]>();
        for (OrientedEdge oe : oriented) {
            int[] n = uses.get(oe.getEdgeElement());
            if (n == null) {
                n = new int[2];
                uses.put(oe.getEdgeElement(), n);
            }
            n[oe.getOrientation() ? 0 : 1]++;
        }
        assertEquals(12, uses.size());
        for (Map.Entry<Edge, int[]> e : uses.entrySet()) {
            assertEquals(e.getKey() + " forward", 1, e.getValue()[0]);
            assertEquals(e.getKey() + " backward", 1, e.getValue()[1]);
        }
    }

    @Test
    public void closedEdgesAndTwoBoundsOnTheCylinder() throws IOException {
        ClosedShell shell = shell(TestModels.fixture("cylinder.step"));
        for (EdgeCurve e : shell.collect(EdgeCurve.class)) {
            assertTrue(e + " is closed", e.isClosed());
        }
        int found = 0;
        for (AdvancedFace f : shell.collect(AdvancedFace.class)) {
            if (f.getFaceGeometry() instanceof CylindricalSurface) {
                found++;
                assertEquals(2, f.getBounds().size());
                assertTrue(f.getBounds().get(0) instanceof FaceOuterBound);
                assertFalse(f.getBounds().get(1) instanceof FaceOuterBound);
            }
        }
        assertEquals(1, found);
    }

    @Test
    public void openCascadeStyle() throws IOException {
        StepModel m = TestModels.fixture("cylinder-occ.step");
        int surfaceCurves = 0;
        int seams = 0;
        for (EdgeCurve e : shell(m).collect(EdgeCurve.class)) {
            if (e.getEdgeGeometry() instanceof SeamCurve) {
                seams++;
                assertFalse(e.isClosed());
            } else if (e.getEdgeGeometry() instanceof SurfaceCurve) {
                surfaceCurves++;
                assertTrue(e.isClosed());
            }
        }
        assertEquals(2, surfaceCurves);
        assertEquals(1, seams);
        // The seam is used twice in the loop of the side face.
        for (EdgeLoop loop : shell(m).collect(EdgeLoop.class)) {
            if (loop.getEdgeList().size() == 4) {
                assertTrue(loop.getEdgeList().get(1).getEdgeElement() == loop.getEdgeList().get(3).getEdgeElement());
            }
        }
        // The pcurves were never built.
        for (StepEntity e : m.getEntities().values()) {
            String type = e.getStepType();
            assertFalse(e.toString(), type.equals("PCURVE") || type.equals("DEFINITIONAL_REPRESENTATION"));
        }
    }

    @Test
    public void unsupportedCurve() throws IOException {
        StepModel m = TestModels.fixture("unsupported.step");
        assertEquals(1, m.getWarnings().size());
        assertTrue(m.getWarnings().get(0), m.getWarnings().get(0).contains("ELLIPSE"));
        int withoutCurve = 0;
        for (EdgeCurve e : shell(m).collect(EdgeCurve.class)) {
            if (!e.hasCurve()) {
                withoutCurve++;
            }
        }
        assertEquals(1, withoutCurve);
        assertNull(m.getEntity(24)); // the ELLIPSE instance
    }
}
