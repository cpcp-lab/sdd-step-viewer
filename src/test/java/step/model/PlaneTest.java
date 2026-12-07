package step.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import geom.Frame3;
import geom.Vec3;

public class PlaneTest {

    private static final double EPS = 1e-12;

    @Test
    public void evaluateAndNormalInATiltedFrame() {
        Axis2Placement3D position = Shapes.tilted();
        Frame3 f = position.toFrame();
        Plane plane = new Plane(0, "", position);
        Vec3 expected = f.getOrigin().add(f.getX().scale(3)).add(f.getY().scale(-2));
        assertEquals(0, expected.distance(plane.evaluate(3, -2)), EPS);
        assertEquals(0, f.getZ().distance(plane.normal(3, -2)), EPS);
        assertEquals(0, plane.distanceTo(plane.evaluate(7, 1)), EPS);
        assertEquals(4, plane.distanceTo(plane.evaluate(7, 1).add(f.getZ().scale(4))), EPS);
    }

    @Test
    public void parameterOfInvertsEvaluateAndThereIsNoSilhouette() {
        Plane plane = new Plane(0, "", Shapes.tilted());
        double[] uv = plane.parameterOf(plane.evaluate(3, -2));
        assertEquals(3, uv[0], 1e-9);
        assertEquals(-2, uv[1], 1e-9);
        assertEquals(0, plane.period(), 0);
        assertEquals(0, plane.silhouetteRulings(new Vec3(1, 2, 3)).length);
    }

    @Test
    public void intersectALine() {
        Axis2Placement3D position = Shapes.tilted();
        Frame3 f = position.toFrame();
        Plane plane = new Plane(0, "", position);
        Vec3 origin = plane.evaluate(2, 1).add(f.getZ().scale(-5)).add(f.getX());
        Vec3 direction = f.getZ().scale(2).add(f.getX().scale(-1));
        double[] t = plane.intersect(origin, direction);
        assertEquals(1, t.length);
        assertEquals(2.5, t[0], EPS);
        assertEquals(0, plane.distanceTo(origin.add(direction.scale(t[0]))), 1e-9);
        // The other way: a negative parameter.
        assertEquals(-2.5, plane.intersect(origin, direction.negate())[0], EPS);
        // Parallel to the plane: no point.
        assertEquals(0, plane.intersect(origin, f.getX().add(f.getY())).length);
    }
}
