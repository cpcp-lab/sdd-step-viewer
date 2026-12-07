package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.Test;

import geom.Vec3;
import step.build.TestModels;

/** The inside test of a face's domain (task note 2026-12-07-0 §4.1). */
public class FaceDomainTest {

    private static final double TOL = 1e-6;

    private static List<FaceDomain> domains(String fixture) throws IOException {
        return FaceDomain.allOf(TestModels.fixture(fixture), new EdgeTessellator());
    }

    /** Returns the domain whose boundary has the given bounding box. */
    private static FaceDomain face(List<FaceDomain> domains, Vec3 min, Vec3 max) {
        for (FaceDomain d : domains) {
            if (d.bounds()[0].distance(min) < 1e-9 && d.bounds()[1].distance(max) < 1e-9) {
                return d;
            }
        }
        throw new AssertionError("no face with bounds " + min + " " + max);
    }

    @Test
    public void planeWithAHole() throws IOException {
        List<FaceDomain> all = domains("block-hole.step");
        assertEquals(7, all.size());
        FaceDomain top = face(all, new Vec3(-10, -10, 10), new Vec3(10, 10, 10));
        assertTrue(top.contains(new Vec3(5, 5, 10), TOL));
        assertTrue(top.contains(new Vec3(-9, 0, 10), TOL));
        assertFalse("in the hole", top.contains(new Vec3(0, 0, 10), TOL));
        assertFalse("in the hole", top.contains(new Vec3(2, -1, 10), TOL));
        assertFalse("outside", top.contains(new Vec3(11, 0, 10), TOL));
        // The boundary is closed: on it, or within the tolerance of it, is on the face.
        assertTrue(top.contains(new Vec3(10, 3, 10), TOL));
        assertTrue(top.contains(new Vec3(10 + TOL / 2, 3, 10), TOL));
        assertFalse(top.contains(new Vec3(10 + 2 * TOL, 3, 10), TOL));
        assertTrue("on the hole's circle", top.contains(new Vec3(0, 3, 10), TOL));
    }

    @Test
    public void cylinderBoundedByTwoCircles() throws IOException {
        FaceDomain hole = face(domains("block-hole.step"), new Vec3(-3, -3, 0), new Vec3(3, 3, 10));
        assertTrue(hole.contains(new Vec3(-3, 0, 5), TOL));
        assertTrue(hole.contains(new Vec3(3 * Math.cos(1), 3 * Math.sin(1), 9), TOL));
        // At u = 0, where the circles start and end.
        assertTrue(hole.contains(new Vec3(3, 0, 5), TOL));
        assertTrue(hole.contains(new Vec3(3 * Math.cos(-1e-3), 3 * Math.sin(-1e-3), 5), TOL));
        assertFalse(hole.contains(new Vec3(0, 3, 12), TOL));
        assertFalse(hole.contains(new Vec3(0, -3, -1), TOL));
        assertTrue("on the boundary", hole.contains(new Vec3(0, -3, 10), TOL));
    }

    @Test
    public void partOfACylinder() throws IOException {
        // The side y >= 0 of the half cylinder.
        FaceDomain side = face(domains("half-cylinder.step"), new Vec3(-5, 0, 0), new Vec3(5, 5, 10));
        assertTrue(side.contains(new Vec3(0, 5, 5), TOL));
        assertFalse(side.contains(new Vec3(0, -5, 5), TOL));
        assertTrue("on the straight edge", side.contains(new Vec3(5, 0, 5), TOL));
    }

    @Test
    public void cylinderWithASeam() throws IOException {
        FaceDomain side = face(domains("cylinder-occ.step"), new Vec3(-5, -5, 0), new Vec3(5, 5, 10));
        assertTrue(side.contains(new Vec3(-5, 0, 5), TOL));
        assertTrue("on the seam", side.contains(new Vec3(5, 0, 5), TOL));
        assertTrue(side.contains(new Vec3(5 * Math.cos(0.01), 5 * Math.sin(0.01), 5), TOL));
        assertTrue(side.contains(new Vec3(5 * Math.cos(-0.01), 5 * Math.sin(-0.01), 5), TOL));
        assertFalse(side.contains(new Vec3(-5, 0, 11), TOL));
    }

    @Test
    public void sagOfTessellatedCircles() throws IOException {
        FaceDomain hole = face(domains("block-hole.step"), new Vec3(-3, -3, 0), new Vec3(3, 3, 10));
        // A circle of radius 3 in 64 segments: r (1 - cos(pi / 64)).
        assertEquals(3 * (1 - Math.cos(Math.PI / 64)), hole.maxSag(), 1e-9);
        FaceDomain side = face(domains("block-hole.step"), new Vec3(10, -10, 0), new Vec3(10, 10, 10));
        assertEquals(0, side.maxSag(), 0);
    }
}
