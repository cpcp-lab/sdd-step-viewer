package render;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import geom.Vec3;

public class AdjustmentTest {

    private static final double EPS = 1e-12;

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals(expected.getX(), actual.getX(), EPS);
        assertEquals(expected.getY(), actual.getY(), EPS);
        assertEquals(expected.getZ(), actual.getZ(), EPS);
    }

    @Test
    public void translates() {
        assertVec(new Vec3(1.5, 1, 2.25), new Adjustment(0.5, -1, 0.25, 0).apply(new Vec3(1, 2, 2), Vec3.ZERO));
    }

    @Test
    public void rotatesAboutTheVerticalLineThroughThePivot() {
        Vec3 pivot = new Vec3(10, 20, 30);
        Adjustment quarter = new Adjustment(0, 0, 0, 90);
        // (11, 20) is 1 to the +x side of the pivot; a quarter turn takes it to the +y side.
        assertVec(new Vec3(10, 21, 5), quarter.apply(new Vec3(11, 20, 5), pivot));
        // The pivot's vertical line does not move.
        assertVec(new Vec3(10, 20, -7), quarter.apply(new Vec3(10, 20, -7), pivot));
    }

    @Test
    public void rotatesThenTranslates() {
        Adjustment a = new Adjustment(1, 2, 3, 180);
        assertVec(new Vec3(0, 1, 3), a.apply(new Vec3(1, 1, 0), Vec3.ZERO));
    }

    @Test
    public void afterMovesThePointsBeforeTheBaseProjection() {
        Projection base = new Projection() {
            @Override
            public double[] toScreen(Vec3 p) {
                return new double[] {p.getX(), p.getY()};
            }

            @Override
            public Vec3 toViewer() {
                return Vec3.X;
            }
        };
        assertSame(base, Adjustment.NONE.after(base, Vec3.ZERO));
        assertArrayEquals(new double[] {3, 0},
                new Adjustment(2, 0, 0, 0).after(base, Vec3.ZERO).toScreen(new Vec3(1, 0, 0)), EPS);
    }

    @Test
    public void theViewerTurnsBackByTheRotation() {
        Projection base = new CameraProjection(new double[][] {{0, 1, 0, 0}, {0, 0, 1, 0}, {1, 0, 0, 0},
            {0, 0, 0, 1}}, new double[][] {{1, 0, 0, 0}, {0, 1, 0, 0}, {0, 0, 1, 0}, {0, 0, 0, 1}}, 10, 10);
        assertVec(Vec3.X, base.toViewer());
        // Rotating the model by +90 degrees brings its -y side in front of a camera on +x.
        Projection p = new Adjustment(5, 0, 0, 90).after(base, new Vec3(1, 2, 3));
        assertVec(Vec3.Y.negate(), p.toViewer());
    }

    @Test
    public void equality() {
        assertEquals(new Adjustment(1, 2, 3, 4), new Adjustment(1, 2, 3, 4));
        assertEquals(new Adjustment(1, 2, 3, 4).hashCode(), new Adjustment(1, 2, 3, 4).hashCode());
        assertEquals(Adjustment.NONE, new Adjustment(0, 0, 0, 0));
    }
}
