package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

import geom.Vec3;

/** The screen axes of a view, and their rotation (task note 2026-12-07-1 §4.1). */
public class ViewAxesTest {

    private static final double EPS = 1e-12;

    private static void assertOrthonormal(ViewAxes a, double eps) {
        assertEquals(1, a.getRight().length(), eps);
        assertEquals(1, a.getUp().length(), eps);
        assertEquals(0, a.getRight().dot(a.getUp()), eps);
        assertEquals(1, a.getToViewer().length(), eps);
    }

    @Test
    public void theConstructorMakesTheAxesOrthonormal() {
        ViewAxes a = new ViewAxes(new Vec3(2, 0, 0), new Vec3(1, 3, 0));
        assertEquals(0, Vec3.X.distance(a.getRight()), EPS);
        assertEquals(0, Vec3.Y.distance(a.getUp()), EPS);
        assertEquals(0, Vec3.Z.distance(a.getToViewer()), EPS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void parallelAxesAreRejected() {
        new ViewAxes(Vec3.X, new Vec3(-2, 0, 0));
    }

    @Test(expected = IllegalArgumentException.class)
    public void aZeroAxisIsRejected() {
        new ViewAxes(Vec3.ZERO, Vec3.Y);
    }

    @Test
    public void theFixedViewsKeepTheirAxes() {
        // The axes given in ViewDirection, before ViewAxes existed.
        Object[][] table = {
            {ViewDirection.ISOMETRIC, new Vec3(-1, 1, 0).normalize(), new Vec3(-1, -1, 2).normalize()},
            {ViewDirection.POS_X, Vec3.Y, Vec3.Z},
            {ViewDirection.NEG_X, Vec3.Y.negate(), Vec3.Z},
            {ViewDirection.POS_Y, Vec3.X.negate(), Vec3.Z},
            {ViewDirection.NEG_Y, Vec3.X, Vec3.Z},
            {ViewDirection.POS_Z, Vec3.X, Vec3.Y},
            {ViewDirection.NEG_Z, Vec3.X.negate(), Vec3.Y},
        };
        for (Object[] row : table) {
            ViewDirection view = (ViewDirection) row[0];
            assertEquals(view.toString(), 0, ((Vec3) row[1]).distance(view.getAxes().getRight()), EPS);
            assertEquals(view.toString(), 0, ((Vec3) row[2]).distance(view.getAxes().getUp()), EPS);
            assertEquals(view.toString(), 0, view.getToViewer().distance(view.getAxes().getToViewer()), EPS);
        }
    }

    @Test
    public void aQuarterTurnAboutZTurnsPlusXIntoPlusY() {
        ViewAxes a = ViewDirection.POS_X.getAxes().rotated(Vec3.Z, Math.PI / 2);
        ViewAxes b = ViewDirection.POS_Y.getAxes();
        assertEquals(0, b.getRight().distance(a.getRight()), EPS);
        assertEquals(0, b.getUp().distance(a.getUp()), EPS);
    }

    @Test
    public void manySmallRotationsKeepTheAxesOrthonormal() {
        Random random = new Random(1);
        ViewAxes a = ViewDirection.ISOMETRIC.getAxes();
        for (int i = 0; i < 10000; i++) {
            Vec3 axis = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
            a = a.rotated(axis, 0.01);
        }
        assertOrthonormal(a, EPS);
    }

    @Test
    public void theSolidFollowsTheMouse() {
        ViewAxes a = ViewDirection.ISOMETRIC.getAxes();
        Vec3 center = new Vec3(1, 2, 3);
        Vec3 front = center.add(a.getToViewer());
        OrthographicProjection before = new OrthographicProjection(a, 100, 0, 0, 0, 0);

        // A drag to the right moves the front of the solid to the right on the screen.
        OrthographicProjection right = new OrthographicProjection(a.turned(0.1, 0), 100, 0, 0, 0, 0);
        assertTrue(relative(right, front, center)[0] > relative(before, front, center)[0] + 1);
        assertEquals(relative(before, front, center)[1], relative(right, front, center)[1], 1e-9);

        // A drag down moves it down (the screen's y grows downward).
        OrthographicProjection down = new OrthographicProjection(a.turned(0, 0.1), 100, 0, 0, 0, 0);
        assertTrue(relative(down, front, center)[1] > relative(before, front, center)[1] + 1);
        assertEquals(relative(before, front, center)[0], relative(down, front, center)[0], 1e-9);

        assertOrthonormal(a.turned(0.3, -0.2), EPS);
    }

    /** Returns the screen position of {@code p} relative to that of {@code center}. */
    private static double[] relative(Projection projection, Vec3 p, Vec3 center) {
        double[] s = projection.toScreen(p);
        double[] c = projection.toScreen(center);
        return new double[] {s[0] - c[0], s[1] - c[1]};
    }
}
