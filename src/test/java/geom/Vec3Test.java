package geom;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class Vec3Test {

    private static final double EPS = 1e-12;

    private static void assertVec(double x, double y, double z, Vec3 v) {
        assertEquals("x of " + v, x, v.getX(), EPS);
        assertEquals("y of " + v, y, v.getY(), EPS);
        assertEquals("z of " + v, z, v.getZ(), EPS);
    }

    @Test
    public void arithmetic() {
        Vec3 a = new Vec3(1, 2, 3);
        Vec3 b = new Vec3(4, -5, 6);
        assertVec(5, -3, 9, a.add(b));
        assertVec(-3, 7, -3, a.sub(b));
        assertVec(2, 4, 6, a.scale(2));
        assertVec(-1, -2, -3, a.negate());
        assertEquals(4 - 10 + 18, a.dot(b), EPS);
        assertEquals(Math.sqrt(14), a.length(), EPS);
        assertEquals(Math.sqrt(9 + 49 + 9), a.distance(b), EPS);
    }

    @Test
    public void cross() {
        assertVec(0, 0, 1, Vec3.X.cross(Vec3.Y));
        assertVec(1, 0, 0, Vec3.Y.cross(Vec3.Z));
        assertVec(0, 1, 0, Vec3.Z.cross(Vec3.X));
        assertVec(-3, 6, -3, new Vec3(1, 2, 3).cross(new Vec3(4, 5, 6)));
    }

    @Test
    public void normalize() {
        assertVec(0.6, 0, 0.8, new Vec3(3, 0, 4).normalize());
    }

    @Test(expected = ArithmeticException.class)
    public void normalizeZero() {
        Vec3.ZERO.normalize();
    }

    @Test
    public void operandsAreUnchanged() {
        Vec3 a = new Vec3(1, 2, 3);
        a.add(new Vec3(1, 1, 1));
        a.scale(5);
        a.normalize();
        assertVec(1, 2, 3, a);
    }

    @Test
    public void equality() {
        assertEquals(new Vec3(1, 2, 3), new Vec3(1, 2, 3));
        assertEquals(new Vec3(1, 2, 3).hashCode(), new Vec3(1, 2, 3).hashCode());
    }
}
