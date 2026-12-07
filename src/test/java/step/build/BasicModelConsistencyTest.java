package step.build;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.BeforeClass;
import org.junit.Test;

import render.EdgeTessellator;
import render.FaceDomain;
import render.HiddenLines;
import step.model.EdgeCurve;

/**
 * Consistency checks (§4.3) on the three target parts, and loading of the Open CASCADE
 * files (§4.4). Skipped if the dataset is missing.
 */
public class BasicModelConsistencyTest {

    private static final double TOLERANCE = 1e-6;

    /** "#123 TYPE: unsupported type, skipped" */
    private static final Pattern WARNING = Pattern.compile("#\\d+ (\\S+): unsupported type, skipped");

    @BeforeClass
    public static void needDataset() {
        assumeTrue("dataset not found at " + TestModels.datasetParts().getAbsolutePath(),
                TestModels.datasetParts().isDirectory());
    }

    @Test
    public void targetPartsAreConsistent() throws IOException {
        for (String part : new String[] {BasicModelBuildTest.BRACKET, BasicModelBuildTest.HINGE,
            BasicModelBuildTest.SLEEVE}) {
            assertEquals(part, Collections.<String>emptyList(), ModelConsistency.check(TestModels.part(part), TOLERANCE));
        }
    }

    @Test
    public void openCascadeFilesLoad() throws IOException {
        List<String> targets = Arrays.asList(BasicModelBuildTest.BRACKET, BasicModelBuildTest.HINGE,
                BasicModelBuildTest.SLEEVE);
        File[] parts = TestModels.datasetParts().listFiles();
        Arrays.sort(parts);
        int checked = 0;
        for (File dir : parts) {
            if (!dir.isDirectory() || targets.contains(dir.getName())) {
                continue;
            }
            StepModel m = TestModels.part(dir.getName());
            assertEquals(dir.getName(), 1, m.getSolids().size());
            for (String w : m.getWarnings()) {
                Matcher matcher = WARNING.matcher(w);
                assertTrue(dir.getName() + ": " + w, matcher.matches());
                String key = matcher.group(1);
                assertFalse(dir.getName() + ": warning for a supported type: " + w,
                        EntityFactory.standard().keys().contains(key));
                for (String type : key.split("\\+")) {
                    assertFalse(dir.getName() + ": warning for a pcurve type: " + w,
                            SkipPolicy.PCURVE_TYPES.contains(type));
                }
            }
            assertEquals(dir.getName(), Collections.<String>emptyList(),
                    ModelConsistency.verticesOnCurves(m, relativeTolerance(m)));
            assertEquals(dir.getName(), Collections.<String>emptyList(), ModelConsistency.closedLoops(m));
            checked++;
        }
        assertEquals(11, checked);
    }

    /** Samples per edge for {@link ModelConsistency#edgesOnSurfaces}. */
    private static final int SAMPLES = 16;

    /**
     * Every edge of the 14 parts has a curve (task note 2026-12-07-2 §4.1): its vertices lie on
     * it, and it lies on its faces' surfaces (planes and cylinders) within the tolerance of
     * the hidden lines.
     */
    @Test
    public void everyEdgeHasACurveOnItsFaces() throws IOException {
        File[] parts = TestModels.datasetParts().listFiles();
        Arrays.sort(parts);
        int checked = 0;
        for (File dir : parts) {
            if (!new File(dir, "geometry.step").isFile()) {
                continue;
            }
            StepModel m = TestModels.part(dir.getName());
            for (EdgeCurve e : m.getSolids().get(0).getOuter().collect(EdgeCurve.class)) {
                assertTrue(dir.getName() + ": " + e + " has no curve", e.hasCurve());
            }
            assertEquals(dir.getName(), Collections.<String>emptyList(),
                    ModelConsistency.verticesOnCurves(m, relativeTolerance(m)));
            EdgeTessellator tess = new EdgeTessellator();
            double tolerance = new HiddenLines(FaceDomain.allOf(m, tess)).getTolerance();
            assertEquals(dir.getName(), Collections.<String>emptyList(),
                    ModelConsistency.edgesOnSurfaces(m, SAMPLES, tolerance));
            checked++;
        }
        assertEquals(14, checked);
    }

    /**
     * The Open CASCADE files write about 13 significant digits, and some parts are 16 m
     * large, so their tolerance is relative to the size of the coordinates.
     */
    private static double relativeTolerance(StepModel m) {
        double max = 1;
        for (step.model.Vertex v : m.getSolids().get(0).getOuter().collect(step.model.Vertex.class)) {
            geom.Vec3 p = v.point();
            max = Math.max(max, Math.max(Math.abs(p.getX()), Math.max(Math.abs(p.getY()), Math.abs(p.getZ()))));
        }
        return TOLERANCE * max;
    }
}
