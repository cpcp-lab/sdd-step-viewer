package step.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import geom.Frame3;
import geom.Vec3;

public class Axis2Placement3DTest {

    private static final double EPS = 1e-12;

    private static void assertVec(Vec3 expected, Vec3 actual) {
        assertEquals("distance from " + expected + " to " + actual, 0, expected.distance(actual), EPS);
    }

    @Test
    public void frameFromAxisAndReference() {
        Frame3 f = Shapes.placement(new Vec3(1, 2, 3), new Vec3(0, -1, 0), new Vec3(1, 0, 0)).toFrame();
        assertVec(new Vec3(1, 2, 3), f.getOrigin());
        assertVec(Vec3.X, f.getX());
        assertVec(new Vec3(0, -1, 0), f.getZ());
        assertVec(Vec3.Z, f.getY()); // z × x = (0,-1,0) × (1,0,0) = (0,0,1)
    }

    @Test
    public void nonOrthogonalReferenceIsProjected() {
        Frame3 f = Shapes.placement(Vec3.ZERO, Vec3.Z, new Vec3(1, 1, 5)).toFrame();
        assertVec(new Vec3(1, 1, 0).normalize(), f.getX());
    }

    @Test
    public void defaults() {
        Frame3 f = Shapes.placement(Vec3.ZERO, null, null).toFrame();
        assertVec(Vec3.X, f.getX());
        assertVec(Vec3.Y, f.getY());
        assertVec(Vec3.Z, f.getZ());
    }

    @Test
    public void defaultReferenceWithAxisOnly() {
        Frame3 f = Shapes.placement(Vec3.ZERO, new Vec3(0, 0, -1), null).toFrame();
        assertVec(Vec3.X, f.getX());
        assertVec(new Vec3(0, -1, 0), f.getY());
    }
}
