package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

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

    @Test
    public void arbitraryAxes() {
        ViewAxes axes = new ViewAxes(new Vec3(1, 2, 2), new Vec3(-2, 2, -1));
        OrthographicProjection p = new OrthographicProjection(axes, 10, 0, 0, 100, 100);
        Vec3 point = new Vec3(3, -1, 4);
        double u = point.dot(new Vec3(1, 2, 2)) / 3;
        double v = point.dot(new Vec3(-2, 2, -1)) / 3;
        assertEquals(100 + 10 * u, p.toScreen(point)[0], EPS);
        assertEquals(100 - 10 * v, p.toScreen(point)[1], EPS);
        assertEquals(0, new Vec3(-2, -1, 2).normalize().distance(p.toViewer()), EPS);
        // Moving a point toward the viewer does not move it on the screen.
        assertEquals(p.toScreen(point)[0], p.toScreen(point.add(p.toViewer().scale(7)))[0], 1e-9);
    }

    @Test
    public void fitSphereKeepsABoxInsideInEveryDirection() {
        Vec3 lo = new Vec3(-5, 0, 2);
        Vec3 hi = new Vec3(15, 4, 8);
        Vec3 center = lo.add(hi).scale(0.5);
        double radius = lo.distance(hi) / 2;
        List<Vec3> corners = new ArrayList<Vec3>();
        for (int i = 0; i < 8; i++) {
            corners.add(new Vec3((i & 1) == 0 ? lo.getX() : hi.getX(), (i & 2) == 0 ? lo.getY() : hi.getY(),
                    (i & 4) == 0 ? lo.getZ() : hi.getZ()));
        }
        Random random = new Random(2);
        for (int n = 0; n < 100; n++) {
            ViewAxes axes = new ViewAxes(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()),
                    new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()));
            OrthographicProjection p = OrthographicProjection.fitSphere(axes, center, radius, 300, 200, 10);
            assertEquals(180 / (2 * radius), p.getScale(), EPS); // the smaller side, less the margins
            assertEquals(150, p.toScreen(center)[0], 1e-9);
            assertEquals(100, p.toScreen(center)[1], 1e-9);
            for (Vec3 c : corners) {
                double[] s = p.toScreen(c);
                assertTrue(s[0] >= 10 - 1e-9 && s[0] <= 290 + 1e-9 && s[1] >= 10 - 1e-9 && s[1] <= 190 + 1e-9);
            }
        }
    }
}
