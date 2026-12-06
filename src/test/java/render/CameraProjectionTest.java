package render;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import geom.Vec3;

public class CameraProjectionTest {

    private static final double EPS = 1e-9;

    /** A camera on the +X axis looking at (0, 0, 0), with Z up: right is +Y. */
    private static final double[][] VIEW_POS_X = {
        {0, 1, 0, 0},
        {0, 0, 1, 0},
        {1, 0, 0, -100},
        {0, 0, 0, 1}};

    /** Shows [-10, 10] × [-5, 5] in camera coordinates. */
    private static final double[][] ORTHO = {
        {0.1, 0, 0, 0},
        {0, 0.2, 0, 0},
        {0, 0, -0.01, -1},
        {0, 0, 0, 1}};

    private final CameraProjection camera = new CameraProjection(VIEW_POS_X, ORTHO, 200, 100);

    @Test
    public void mapsTheViewVolumeOntoTheImage() {
        assertArrayEquals(new double[] {100, 50}, camera.toScreen(Vec3.ZERO), EPS);
        // Top left corner: camera (-10, 5), i.e. y = -10, z = 5; x (the depth) does not matter.
        assertArrayEquals(new double[] {0, 0}, camera.toScreen(new Vec3(42, -10, 5)), EPS);
        assertArrayEquals(new double[] {200, 100}, camera.toScreen(new Vec3(-3, 10, -5)), EPS);
    }

    @Test
    public void placedScalesAndCentersLikeAnImage() {
        // 200 x 100 into 400 x 400: scale 2, image 400 x 200, centered vertically at y 100.
        CameraProjection p = camera.placed(400, 400);
        assertEquals(2, camera.fitScale(400, 400), EPS);
        assertArrayEquals(new double[] {0, 100}, p.toScreen(new Vec3(0, -10, 5)), EPS);
        assertArrayEquals(new double[] {400, 300}, p.toScreen(new Vec3(0, 10, -5)), EPS);
        // Placing again starts from the image, not from the placed projection.
        assertArrayEquals(p.toScreen(Vec3.ZERO), p.placed(400, 400).toScreen(Vec3.ZERO), EPS);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsAnEmptyImage() {
        new CameraProjection(VIEW_POS_X, ORTHO, 0, 100);
    }
}
