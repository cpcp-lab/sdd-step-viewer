package geom;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class Frame3Test {

    private static final double EPS = 1e-12;

    static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals("distance from " + expected + " to " + actual, 0, expected.distance(actual), EPS);
    }

    @Test
    public void orthonormalAxes() {
        Frame3 f = Frame3.of(new Vec3(1, 2, 3), new Vec3(0, 0, 2), new Vec3(3, 0, 0));
        assertVec(Vec3.X, f.getX());
        assertVec(Vec3.Y, f.getY());
        assertVec(Vec3.Z, f.getZ());
    }

    @Test
    public void referenceDirectionIsProjected() {
        // ref (1, 0, 1) is not orthogonal to z; its projection is (1, 0, 0).
        Frame3 f = Frame3.of(Vec3.ZERO, Vec3.Z, new Vec3(1, 0, 1));
        assertVec(Vec3.X, f.getX());
        assertVec(Vec3.Y, f.getY());
    }

    @Test
    public void tiltedRoundTrip() {
        Frame3 f = Frame3.of(new Vec3(5, -1, 2), new Vec3(1, 1, 1), new Vec3(1, -1, 0));
        Vec3 local = new Vec3(0.3, -2, 7);
        Vec3 global = f.toGlobal(local);
        assertVec(local, f.toLocal(global));
        assertEquals(0, f.getX().dot(f.getY()), EPS);
        assertEquals(0, f.getX().dot(f.getZ()), EPS);
        assertVec(f.getZ(), f.getX().cross(f.getY()));
    }

    @Test(expected = IllegalArgumentException.class)
    public void parallelReferenceDirection() {
        Frame3.of(Vec3.ZERO, Vec3.Z, new Vec3(0, 0, -3));
    }
}
