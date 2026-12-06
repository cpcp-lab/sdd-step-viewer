package step.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assume.assumeTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.BeforeClass;
import org.junit.Test;

import step.model.AdvancedFace;
import step.model.ClosedShell;
import step.model.EdgeCurve;
import step.model.Surface;
import step.model.Vertex;

/**
 * Acceptance test on the three parts exported by sldprt2step (task note §1 and §4.4). They
 * use only lines, circles, planes, and cylinders. Skipped if the dataset is missing.
 */
public class BasicModelBuildTest {

    static final String BRACKET = "part_2478c3bd693ffcf584533590"; // drilled angle bracket
    static final String HINGE = "part_53ddd4a1319a133667aa98c9"; // hinge block
    static final String SLEEVE = "part_cf58dd1f28d8664f96c4e1ff"; // flanged sleeve

    @BeforeClass
    public static void needDataset() {
        assumeTrue("dataset not found at " + TestModels.datasetParts().getAbsolutePath(),
                TestModels.datasetParts().isDirectory());
    }

    private static void assertPart(String part, int faces, int edges, int vertices) throws IOException {
        StepModel m = TestModels.part(part);
        assertEquals(part + " warnings", Collections.<String>emptyList(), m.getWarnings());
        assertEquals(part + " solids", 1, m.getSolids().size());
        ClosedShell shell = m.getSolids().get(0).getOuter();
        assertEquals(part + " faces", faces, shell.collect(AdvancedFace.class).size());
        assertEquals(part + " edges", edges, shell.collect(EdgeCurve.class).size());
        assertEquals(part + " vertices", vertices, shell.collect(Vertex.class).size());
    }

    @Test
    public void drilledAngleBracket() throws IOException {
        assertPart(BRACKET, 11, 24, 18);
    }

    @Test
    public void hingeBlock() throws IOException {
        assertPart(HINGE, 13, 34, 24);
    }

    @Test
    public void flangedSleeve() throws IOException {
        assertPart(SLEEVE, 12, 16, 16);
        for (EdgeCurve e : TestModels.part(SLEEVE).getSolids().get(0).getOuter().collect(EdgeCurve.class)) {
            assertEquals(e + " is closed", true, e.isClosed());
        }
    }

    @Test
    public void hingeBlockFacesShareOneCylinder() throws IOException {
        StepModel m = TestModels.part(HINGE);
        List<Surface> surfaces = new ArrayList<Surface>();
        for (AdvancedFace f : m.getSolids().get(0).getOuter().collect(AdvancedFace.class)) {
            if (f.getFaceGeometry().getId() == 18) {
                surfaces.add(f.getFaceGeometry());
            }
        }
        assertEquals(2, surfaces.size());
        assertSame(surfaces.get(0), surfaces.get(1));
        assertSame(m.getEntity(18), surfaces.get(0));
    }
}
