package step.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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
    public void parameterOfInvertsEvaluate() {
        assertEquals(2 * Math.PI, cylinder.period(), 0);
        for (int i = 0; i < 12; i++) {
            double u = i * Math.PI / 6;
            double[] uv = cylinder.parameterOf(cylinder.evaluate(u, i - 4));
            assertEquals(u, uv[0], 1e-9);
            assertEquals(i - 4, uv[1], 1e-9);
        }
    }

    @Test
    public void silhouetteRulingsAreWhereTheNormalIsPerpendicularToTheView() {
        // Seen along the frame's y axis: the rulings at u = 0 and pi, i.e. at ±x.
        double[] us = cylinder.silhouetteRulings(f.getY().scale(2));
        assertEquals(2, us.length);
        assertEquals(0, us[0], 1e-12);
        assertEquals(Math.PI, us[1], 1e-12);
        // An oblique direction: both rulings have normals perpendicular to it.
        Vec3 d = f.getX().add(f.getY().scale(-2)).add(f.getZ().scale(5));
        us = cylinder.silhouetteRulings(d);
        assertEquals(2, us.length);
        for (double u : us) {
            assertEquals(0, cylinder.normal(u, 0).dot(d), 1e-12);
            assertTrue(u >= 0 && u < 2 * Math.PI);
        }
        assertEquals(Math.PI, us[1] - us[0], 1e-12);
    }

    @Test
    public void noSilhouetteAlongTheAxis() {
        assertEquals(0, cylinder.silhouetteRulings(f.getZ().negate()).length);
    }

    @Test
    public void normalPointsAwayFromTheAxis() {
        Vec3 n = cylinder.normal(Math.PI, 2);
        assertEquals(0, f.getX().negate().distance(n), EPS);
        assertEquals(1, n.length(), EPS);
    }

    @Test
    public void intersectALineAcrossTheAxis() {
        // From outside, through the axis: two points, at distance 4 - 3 and 4 + 3.
        Vec3 origin = f.getOrigin().add(f.getX().scale(4)).add(f.getZ().scale(2));
        double[] t = cylinder.intersect(origin, f.getX().scale(-1));
        assertEquals(2, t.length);
        assertEquals(1, t[0], EPS);
        assertEquals(7, t[1], EPS);
        // A direction that is not a unit vector, partly along the axis.
        double[] s = cylinder.intersect(origin, f.getX().scale(-2).add(f.getZ()));
        assertEquals(0.5, s[0], EPS);
        assertEquals(3.5, s[1], EPS);
    }

    @Test
    public void intersectMissesTouchesAndRunsAlong() {
        Vec3 outside = f.getOrigin().add(f.getX().scale(5));
        assertEquals(0, cylinder.intersect(outside, f.getY()).length);
        // Tangent at (3, 0): one point, or two very close ones.
        double[] t = cylinder.intersect(f.getOrigin().add(f.getX().scale(3)).add(f.getY().scale(-2)), f.getY());
        assertTrue(t.length >= 1 && t.length <= 2);
        for (double x : t) {
            assertEquals(2, x, 1e-6);
        }
        // Parallel to the axis, on the surface or not: no point.
        assertEquals(0, cylinder.intersect(f.getOrigin().add(f.getX().scale(3)), f.getZ()).length);
        assertEquals(0, cylinder.intersect(f.getOrigin(), f.getZ().scale(-1)).length);
    }
}
