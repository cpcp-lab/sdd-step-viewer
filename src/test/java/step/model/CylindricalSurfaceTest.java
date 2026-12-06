package step.model;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import geom.Frame3;
import geom.Vec3;

public class CylindricalSurfaceTest {

    private static final double EPS = 1e-12;

    private final Axis2Placement3D position = Shapes.tilted();
    private final Frame3 f = position.toFrame();
    private final CylindricalSurface cylinder = new CylindricalSurface(0, "", position, 3);

    @Test
    public void evaluateInATiltedFrame() {
        Vec3 expected = f.getOrigin().add(f.getY().scale(3)).add(f.getZ().scale(5));
        assertEquals(0, expected.distance(cylinder.evaluate(Math.PI / 2, 5)), EPS);
    }

    @Test
    public void pointsLieAtTheRadius() {
        for (int i = 0; i < 12; i++) {
            double u = i * Math.PI / 6;
            Vec3 p = cylinder.evaluate(u, i - 4);
            Vec3 local = f.toLocal(p);
            assertEquals(3, Math.hypot(local.getX(), local.getY()), EPS);
            assertEquals(0, cylinder.distanceTo(p), EPS);
        }
        assertEquals(1, cylinder.distanceTo(f.toGlobal(4, 0, 2)), EPS);
    }

    @Test
    public void normalPointsAwayFromTheAxis() {
        Vec3 n = cylinder.normal(Math.PI, 2);
        assertEquals(0, f.getX().negate().distance(n), EPS);
        assertEquals(1, n.length(), EPS);
    }
}
