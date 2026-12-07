package step.build;

import static org.junit.Assert.assertEquals;

import java.io.IOException;
import java.util.Collections;

import org.junit.Test;

/** The consistency checks of §4.3 on the synthetic solids. */
public class SyntheticConsistencyTest {

    private static final double TOLERANCE = 1e-6;

    @Test
    public void allSyntheticSolidsAreConsistent() throws IOException {
        for (String name : new String[] {"cube.step", "cylinder.step", "half-cylinder.step", "cylinder-occ.step",
                "block-hole.step", "cylinder-nurbs.step", "slanted-cylinder.step"}) {
            assertEquals(name, Collections.<String>emptyList(),
                    ModelConsistency.check(TestModels.fixture(name), TOLERANCE));
        }
    }

    @Test
    public void unsupportedFileHasClosedLoops() throws IOException {
        StepModel m = TestModels.fixture("unsupported.step");
        assertEquals(Collections.<String>emptyList(), ModelConsistency.closedLoops(m));
        assertEquals(Collections.<String>emptyList(), ModelConsistency.verticesOnCurves(m, TOLERANCE));
    }
}
