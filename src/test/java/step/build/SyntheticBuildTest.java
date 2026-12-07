package step.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import geom.Vec3;
import step.model.AdvancedFace;
import step.model.BSplineCurveWithKnots;
import step.model.ClosedShell;
import step.model.Curve;
import step.model.CylindricalSurface;
import step.model.EdgeCurve;
import step.model.Edge;
import step.model.EdgeLoop;
import step.model.Ellipse;
import step.model.FaceOuterBound;
import step.model.ManifoldSolidBrep;
import step.model.OrientedEdge;
import step.model.RationalBSplineCurveWithKnots;
import step.model.SeamCurve;
import step.model.StepEntity;
import step.model.SurfaceCurve;
import step.model.Vertex;
import step.p21.Part21File;
import step.p21.Part21Reader;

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
        assertCounts("cylinder-nurbs.step", 2, 2, 3, 4);
        assertCounts("slanted-cylinder.step", 2, 2, 3, 4);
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
        assertTrue(m.getWarnings().get(0), m.getWarnings().get(0).contains("HYPERBOLA"));
        int withoutCurve = 0;
        for (EdgeCurve e : shell(m).collect(EdgeCurve.class)) {
            if (!e.hasCurve()) {
                withoutCurve++;
            }
        }
        assertEquals(1, withoutCurve);
        assertNull(m.getEntity(24)); // the HYPERBOLA instance
    }

    /** The curve of the single edge on the top face (z > 0) of a fixture with two closed edges. */
    private static Curve topCurve(StepModel m) {
        for (EdgeCurve e : shell(m).collect(EdgeCurve.class)) {
            if (e.start().point().getZ() > 0) {
                return e.getEdgeGeometry();
            }
        }
        throw new AssertionError("no top edge");
    }

    @Test
    public void rationalBSplineFromAComplexInstance() throws IOException {
        StepModel m = TestModels.fixture("cylinder-nurbs.step");
        assertEquals(Collections.<String>emptyList(), m.getWarnings());
        Curve c = topCurve(m);
        assertTrue(c.toString(), c instanceof RationalBSplineCurveWithKnots);
        assertEquals(0, new Vec3(0, 5, 10).distance(c.evaluate(0.25)), 1e-12);
    }

    @Test
    public void ellipse() throws IOException {
        StepModel m = TestModels.fixture("slanted-cylinder.step");
        assertEquals(Collections.<String>emptyList(), m.getWarnings());
        Curve c = topCurve(m);
        assertTrue(c.toString(), c instanceof Ellipse);
        assertEquals(0, new Vec3(0, 5, 10).distance(c.evaluate(Math.PI / 2)), 1e-9);
    }

    private static StepModel parse(String data) throws IOException {
        String text = "ISO-10303-21;\nHEADER;\nFILE_DESCRIPTION((''),'2;1');\nFILE_NAME('','',(''),(''),'','','');\n"
                + "FILE_SCHEMA(('AUTOMOTIVE_DESIGN'));\nENDSEC;\nDATA;\n" + data + "ENDSEC;\nEND-ISO-10303-21;\n";
        Part21File file = new Part21Reader().read(new StringReader(text));
        return new ModelBuilder().build(file);
    }

    /** A minimal chain from the root to one edge whose curve is {@code spline} in a SURFACE_CURVE. */
    private static EdgeCurve edgeOn(String spline) throws IOException {
        StepModel m = parse("#1=CARTESIAN_POINT('',(0.,0.,0.));\n#2=CARTESIAN_POINT('',(1.,2.,0.));\n"
                + "#3=CARTESIAN_POINT('',(3.,2.,0.));\n#4=CARTESIAN_POINT('',(4.,0.,0.));\n"
                + "#5=" + spline + ";\n#6=SURFACE_CURVE('',#5,(),.CURVE_3D.);\n"
                + "#7=VERTEX_POINT('',#1);\n#8=VERTEX_POINT('',#4);\n#9=EDGE_CURVE('',#7,#8,#6,.T.);\n"
                + "#10=ORIENTED_EDGE('',*,*,#9,.T.);\n#11=EDGE_LOOP('',(#10));\n#12=FACE_BOUND('',#11,.T.);\n"
                + "#14=DIRECTION('',(0.,0.,1.));\n#15=DIRECTION('',(1.,0.,0.));\n"
                + "#16=AXIS2_PLACEMENT_3D('',#1,#14,#15);\n#13=PLANE('',#16);\n"
                + "#17=ADVANCED_FACE('',(#12),#13,.T.);\n#18=CLOSED_SHELL('',(#17));\n"
                + "#19=MANIFOLD_SOLID_BREP('',#18);\n#20=ADVANCED_BREP_SHAPE_REPRESENTATION('',(#19),#21);\n");
        lastWarnings = m.getWarnings();
        return (EdgeCurve) m.getEntity(9);
    }

    private static List<String> lastWarnings;

    @Test
    public void bSplineInASurfaceCurve() throws IOException {
        EdgeCurve e = edgeOn("B_SPLINE_CURVE_WITH_KNOTS('',3,(#1,#2,#3,#4),.UNSPECIFIED.,.F.,.F.,(4,4),(0.,1.),"
                + ".PIECEWISE_BEZIER_KNOTS.)");
        assertEquals(Collections.<String>emptyList(), lastWarnings);
        assertTrue(e.hasCurve());
        assertTrue(((SurfaceCurve) e.getEdgeGeometry()).getCurve3d() instanceof BSplineCurveWithKnots);
        assertEquals(0, new Vec3(2, 1.5, 0).distance(e.getEdgeGeometry().evaluate(0.5)), 1e-12);
    }

    @Test
    public void aMalformedBSplineGivesAPlaceholderAndAWarning() throws IOException {
        // The multiplicities sum to 7, not 4 + 3 + 1 = 8.
        EdgeCurve e = edgeOn("B_SPLINE_CURVE_WITH_KNOTS('',3,(#1,#2,#3,#4),.UNSPECIFIED.,.F.,.F.,(4,3),(0.,1.),"
                + ".UNSPECIFIED.)");
        assertEquals(1, lastWarnings.size());
        assertTrue(lastWarnings.get(0), lastWarnings.get(0).contains("#5 B_SPLINE_CURVE_WITH_KNOTS: malformed"));
        assertFalse(e.hasCurve());
    }
}
