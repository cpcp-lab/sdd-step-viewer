package dataset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import geom.Vec3;
import render.CameraProjection;
import render.EdgeTessellator;
import render.LinePiece;
import render.OrthographicProjection;
import render.ViewAxes;
import render.ViewDirection;
import render.Wireframe;
import step.build.TestModels;

/**
 * Views given by their screen axes reproduce the dataset's renderings, in all seven views of
 * the 14 parts, including the isometric view {@code view_001}, whose direction is none of the
 * fixed ones (task note 2026-12-07-1 §4.1).
 */
public class DatasetViewAxesTest {

    private static final double AXIS_EPS = 1e-9;
    private static final double PIXEL_EPS = 1e-6;

    /** The fixed view of each axis rendering, by its {@code view_role}. */
    private static final Map<String, ViewDirection> AXIS_VIEWS = new HashMap<String, ViewDirection>();

    static {
        AXIS_VIEWS.put("positive_x", ViewDirection.POS_X);
        AXIS_VIEWS.put("negative_x", ViewDirection.NEG_X);
        AXIS_VIEWS.put("positive_y", ViewDirection.POS_Y);
        AXIS_VIEWS.put("negative_y", ViewDirection.NEG_Y);
        AXIS_VIEWS.put("positive_z", ViewDirection.POS_Z);
        AXIS_VIEWS.put("negative_z", ViewDirection.NEG_Z);
    }

    @Test
    public void viewAxesReproduceTheDatasetRenderings() throws IOException {
        File parts = TestModels.datasetParts();
        assumeTrue("dataset not found: " + parts, parts.isDirectory());
        int views = 0;
        int axisViews = 0;
        for (File part : parts.listFiles()) {
            if (!new File(part, ViewIndex.FILE).isFile()) {
                continue;
            }
            Wireframe w = Wireframe.of(TestModels.part(part.getName()), new EdgeTessellator());
            for (ViewRecord r : ViewIndex.load(part).getRecords()) {
                String name = part.getName() + " " + r.getViewId();
                double[][] v = r.getViewMatrix();
                double[][] p = r.getProjectionMatrix();
                CameraProjection camera = new CameraProjection(v, p, r.getWidth(), r.getHeight());

                // The camera's axes are orthonormal as given, and the third row is right × up.
                Vec3 right = new Vec3(v[0][0], v[0][1], v[0][2]);
                Vec3 up = new Vec3(v[1][0], v[1][1], v[1][2]);
                Vec3 back = new Vec3(v[2][0], v[2][1], v[2][2]);
                assertEquals(name, 1, right.length(), AXIS_EPS);
                assertEquals(name, 1, up.length(), AXIS_EPS);
                assertEquals(name, 0, right.dot(up), AXIS_EPS);
                assertEquals(name, 0, right.cross(up).distance(back), AXIS_EPS);
                ViewAxes axes = camera.getAxes();
                assertEquals(name, 0, right.distance(axes.getRight()), AXIS_EPS);
                assertEquals(name, 0, up.distance(axes.getUp()), AXIS_EPS);

                // The image is not stretched: one model unit is as many pixels across as down,
                // and x and y on the screen depend only on right and up.
                double pixelsPerUnit = p[0][0] * r.getWidth() / 2;
                assertEquals(name, 1, p[1][1] * r.getHeight() / 2 / pixelsPerUnit, 1e-9);
                assertEquals(name, 0, p[0][1], 0);
                assertEquals(name, 0, p[0][2], 0);
                assertEquals(name, 0, p[1][0], 0);
                assertEquals(name, 0, p[1][2], 0);

                // The axis views are the fixed views.
                ViewDirection fixed = AXIS_VIEWS.get(r.getViewRole());
                if (fixed != null) {
                    assertEquals(name, 0, fixed.getRight().distance(axes.getRight()), AXIS_EPS);
                    assertEquals(name, 0, fixed.getUp().distance(axes.getUp()), AXIS_EPS);
                    axisViews++;
                } else {
                    assertEquals(name, "isometric", r.getViewRole());
                }

                // A projection with the axes maps every point to the camera's pixels, after one
                // scale and one translation: those that bring the origin to its pixel.
                double[] origin = camera.toScreen(Vec3.ZERO);
                OrthographicProjection ortho = new OrthographicProjection(axes, pixelsPerUnit, 0, 0, origin[0],
                        origin[1]);
                for (Vec3 point : w.allPoints()) {
                    double[] expected = camera.toScreen(point);
                    double[] actual = ortho.toScreen(point);
                    assertEquals(name + " " + point, expected[0], actual[0], PIXEL_EPS);
                    assertEquals(name + " " + point, expected[1], actual[1], PIXEL_EPS);
                }

                // The same direction gives the same hidden lines.
                assertEquals(name, 0, camera.toViewer().distance(ortho.toViewer()), AXIS_EPS);
                List<LinePiece> byCamera = w.pieces(camera.toViewer());
                List<LinePiece> byAxes = w.pieces(ortho.toViewer());
                assertNotNull(byAxes);
                assertEquals(name, counts(byCamera), counts(byAxes));
                views++;
            }
        }
        assertEquals(14 * 7, views);
        assertEquals(14 * 6, axisViews);
    }

    /** Returns the occluder counts of the pieces, in order, e.g. "0 0 1 2". */
    private static String counts(List<LinePiece> pieces) {
        StringBuilder sb = new StringBuilder();
        for (LinePiece piece : pieces) {
            sb.append(piece.getOccluders()).append(' ');
        }
        return sb.toString();
    }
}
