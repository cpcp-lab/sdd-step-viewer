package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import step.build.TestModels;

/** Hidden lines in all parts of the dataset (task note 2026-12-07-0 §4.1). */
public class DatasetHiddenLinesTest {

    private static final long MAX_MILLIS_PER_VIEW = 1000;

    @Test
    public void everyPartInEveryView() throws IOException {
        File parts = TestModels.datasetParts();
        assumeTrue("dataset not found: " + parts, parts.isDirectory());
        String[] names = parts.list();
        Arrays.sort(names);
        int checked = 0;
        for (String part : names) {
            if (!new File(new File(parts, part), "geometry.step").isFile()) {
                continue;
            }
            Wireframe w = Wireframe.of(TestModels.part(part), new EdgeTessellator());
            for (ViewDirection view : ViewDirection.values()) {
                long start = System.nanoTime();
                List<LinePiece> pieces = w.pieces(view.getToViewer());
                long millis = (System.nanoTime() - start) / 1000000;
                assertTrue(part + " " + view + ": " + millis + " ms", millis <= MAX_MILLIS_PER_VIEW);
                assertTrue(part + " " + view, !pieces.isEmpty());
                for (LinePiece p : pieces) {
                    assertTrue(p.getPoints().size() >= 2 && p.getOccluders() >= 0);
                }
            }
            checked++;
        }
        assertEquals(14, checked);
    }
}
