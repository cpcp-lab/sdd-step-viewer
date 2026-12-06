package dataset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javax.imageio.ImageIO;

import org.junit.Test;

import geom.Vec3;
import render.CameraProjection;
import render.EdgeTessellator;
import render.Wireframe;
import step.build.TestModels;

/**
 * Checks that a wireframe drawn with a view's camera lies on the dataset image: the bounding
 * box of the projected edges agrees with that of the pixels that are not background, within
 * one pixel, in every view of every part. Edges drawn as placeholders do not matter here,
 * since their end points are still exact.
 */
public class CameraAlignmentTest {

    private static final double TOLERANCE_PX = 1.0;

    @Test
    public void wireframesLieOnTheDatasetImages() throws IOException {
        File parts = TestModels.datasetParts();
        assumeTrue("dataset not found: " + parts, parts.isDirectory());
        int views = 0;
        for (File part : parts.listFiles()) {
            if (!new File(part, ViewIndex.FILE).isFile()) {
                continue;
            }
            Wireframe w = Wireframe.of(TestModels.part(part.getName()), new EdgeTessellator());
            for (ViewRecord r : ViewIndex.load(part).getRecords()) {
                BufferedImage image = ImageIO.read(new File(part, r.getPngPath()));
                assertEquals(r.getWidth(), image.getWidth());
                assertEquals(r.getHeight(), image.getHeight());
                double[] expected = foreground(image);
                double[] actual = bounds(w, new CameraProjection(r.getViewMatrix(), r.getProjectionMatrix(),
                        r.getWidth(), r.getHeight()));
                for (int i = 0; i < 4; i++) {
                    assertTrue(part.getName() + " " + r.getViewId() + " side " + i + ": " + actual[i] + " vs "
                            + expected[i], Math.abs(actual[i] - expected[i]) < TOLERANCE_PX);
                }
                views++;
            }
        }
        assertEquals(14 * 7, views);
    }

    /** {left, right, top, bottom} of the pixels unlike the top left one; pixel i covers [i, i + 1). */
    private static double[] foreground(BufferedImage image) {
        int background = image.getRGB(0, 0);
        int x0 = Integer.MAX_VALUE;
        int y0 = Integer.MAX_VALUE;
        int x1 = -1;
        int y1 = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (image.getRGB(x, y) != background) {
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                    y0 = Math.min(y0, y);
                    y1 = Math.max(y1, y);
                }
            }
        }
        return new double[] {x0, x1 + 1, y0, y1 + 1};
    }

    private static double[] bounds(Wireframe w, CameraProjection camera) {
        double[] b = {Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY};
        for (Vec3 p : w.allPoints()) {
            double[] s = camera.toScreen(p);
            b[0] = Math.min(b[0], s[0]);
            b[1] = Math.max(b[1], s[0]);
            b[2] = Math.min(b[2], s[1]);
            b[3] = Math.max(b[3], s[1]);
        }
        return b;
    }
}
