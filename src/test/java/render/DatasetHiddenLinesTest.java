package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import org.junit.Test;

import geom.Vec3;
import step.build.TestModels;

/**
 * Hidden lines in all parts of the dataset, in the fixed views (task note 2026-12-07-0 §4.1)
 * and in random directions (task note 2026-12-07-1 §4.1).
 */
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

    private static final int RANDOM_DIRECTIONS = 20;

    @Test
    public void everyPartInRandomDirections() throws IOException {
        File parts = TestModels.datasetParts();
        assumeTrue("dataset not found: " + parts, parts.isDirectory());
        String[] names = parts.list();
        Arrays.sort(names);
        Random random = new Random(5);
        int checked = 0;
        for (String part : names) {
            if (!new File(new File(parts, part), "geometry.step").isFile()) {
                continue;
            }
            Wireframe w = Wireframe.of(TestModels.part(part), new EdgeTessellator());
            double slowest = 0;
            for (int n = 0; n < RANDOM_DIRECTIONS; n++) {
                Vec3 d = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                long start = System.nanoTime();
                List<LinePiece> pieces = w.pieces(d);
                double millis = (System.nanoTime() - start) / 1e6;
                slowest = Math.max(slowest, millis);
                assertTrue(part + " from " + d + ": " + millis + " ms", millis <= MAX_MILLIS_PER_VIEW);
                assertTrue(part + " from " + d, !pieces.isEmpty());
                for (LinePiece p : pieces) {
                    assertTrue(p.getPoints().size() >= 2 && p.getOccluders() >= 0);
                }
            }
            double tolerance = new HiddenLines(FaceDomain.allOf(TestModels.part(part), new EdgeTessellator()))
                    .getTolerance();
            System.out.println(String.format(Locale.ROOT,
                    "%s: slowest of %d random directions %.1f ms, tolerance %.4g", part, RANDOM_DIRECTIONS, slowest,
                    tolerance));
            checked++;
        }
        assertEquals(14, checked);
    }
}
