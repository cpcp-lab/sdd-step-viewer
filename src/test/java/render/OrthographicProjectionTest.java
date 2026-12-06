package render;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

import geom.Vec3;

public class OrthographicProjectionTest {

    @Test
    public void toViewerIsTheViewsDirection() {
        for (ViewDirection view : ViewDirection.values()) {
            assertEquals(0, view.getToViewer().distance(
                    new OrthographicProjection(view, 1, 0, 0, 0, 0).toViewer()), 1e-15);
        }
    }

    private static final double EPS = 1e-12;

    /**
     * The first two rows of {@code view_matrix} (screen right and screen up) of
     * {@code view_002} to {@code view_007} in the dataset's {@code parts/<id>/views/index.json}.
     * They are the same for every part.
     */
    private static final Object[][] DATASET_AXES = {
        {ViewDirection.POS_X, new Vec3(0, 1, 0), new Vec3(0, 0, 1)},
        {ViewDirection.NEG_X, new Vec3(0, -1, 0), new Vec3(0, 0, 1)},
        {ViewDirection.POS_Y, new Vec3(-1, 0, 0), new Vec3(0, 0, 1)},
        {ViewDirection.NEG_Y, new Vec3(1, 0, 0), new Vec3(0, 0, 1)},
        {ViewDirection.POS_Z, new Vec3(1, 0, 0), new Vec3(0, 1, 0)},
        {ViewDirection.NEG_Z, new Vec3(-1, 0, 0), new Vec3(0, 1, 0)},
    };

    @Test
    public void axisViewsMatchTheDataset() {
        for (Object[] row : DATASET_AXES) {
            ViewDirection view = (ViewDirection) row[0];
            Vec3 right = (Vec3) row[1];
            Vec3 up = (Vec3) row[2];
            OrthographicProjection p = new OrthographicProjection(view, 1, 0, 0, 0, 0);
            for (Vec3 axis : new Vec3[] {Vec3.X, Vec3.Y, Vec3.Z}) {
                double[] uv = p.toView(axis);
                assertEquals(view + " u of " + axis, right.dot(axis), uv[0], EPS);
                assertEquals(view + " v of " + axis, up.dot(axis), uv[1], EPS);
            }
        }
    }

    @Test
    public void viewerLooksFromTheNamedSide() {
        assertEquals(0, Vec3.X.distance(ViewDirection.POS_X.getToViewer()), EPS);
        assertEquals(0, Vec3.Y.negate().distance(ViewDirection.NEG_Y.getToViewer()), EPS);
        assertEquals(0, Vec3.Z.distance(ViewDirection.POS_Z.getToViewer()), EPS);
        assertEquals(0, new Vec3(1, 1, 1).normalize().distance(ViewDirection.ISOMETRIC.getToViewer()), EPS);
    }

    @Test
    public void isometricKeepsZUp() {
        OrthographicProjection p = new OrthographicProjection(ViewDirection.ISOMETRIC, 1, 0, 0, 0, 0);
        assertEquals(0, p.toView(Vec3.Z)[0], EPS);
        assertEquals(Math.sqrt(2.0 / 3.0), p.toView(Vec3.Z)[1], EPS);
    }

    @Test
    public void fitCentersAndFlipsY() {
        // a 10 x 20 box seen from +Z: u = x in [0, 10], v = y in [0, 20]
        OrthographicProjection p = OrthographicProjection.fit(ViewDirection.POS_Z,
                Arrays.asList(new Vec3(0, 0, 0), new Vec3(10, 20, 5)), 300, 220, 10);
        assertEquals(10, p.getScale(), EPS); // min(280 / 10, 200 / 20)
        double[] low = p.toScreen(new Vec3(0, 0, 0));
        double[] high = p.toScreen(new Vec3(10, 20, 0));
        assertEquals(100, low[0], EPS);
        assertEquals(210, low[1], EPS); // y = 0 is at the bottom
        assertEquals(200, high[0], EPS);
        assertEquals(10, high[1], EPS);
    }
}
