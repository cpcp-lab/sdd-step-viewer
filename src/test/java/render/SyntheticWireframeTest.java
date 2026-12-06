package render;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;

import geom.Vec3;
import step.build.TestModels;

/** Tessellates the synthetic solids (task note §4.2). */
public class SyntheticWireframeTest {

    private static final double EPS = 1e-9;

    private static Wireframe wireframe(String name) throws IOException {
        return Wireframe.of(TestModels.fixture(name), new EdgeTessellator());
    }

    @Test
    public void cube() throws IOException {
        Wireframe w = wireframe("cube.step");
        assertEquals(12, w.getPolylines().size());
        for (Polyline p : w.getPolylines()) {
            assertEquals(2, p.getPoints().size());
            assertEquals(10, p.getPoints().get(0).distance(p.getPoints().get(1)), EPS);
        }
    }

    @Test
    public void cylinder() throws IOException {
        Wireframe w = wireframe("cylinder.step");
        assertEquals(2, w.getPolylines().size());
        for (Polyline p : w.getPolylines()) {
            assertEquals(65, p.getPoints().size());
            for (Vec3 q : p.getPoints()) {
                assertEquals(5, Math.hypot(q.getX(), q.getY()), EPS);
            }
        }
    }

    @Test
    public void halfCylinderArcsLieOnThePositiveYSide() throws IOException {
        int arcs = 0;
        for (Polyline p : wireframe("half-cylinder.step").getPolylines()) {
            if (p.getPoints().size() > 2) {
                arcs++;
                assertEquals(33, p.getPoints().size());
                Vec3 middle = p.getPoints().get(16);
                assertEquals("middle of " + p.getEdge(), 0, new Vec3(0, 5, middle.getZ()).distance(middle), EPS);
                for (Vec3 q : p.getPoints()) {
                    assertTrue(p.getEdge() + ": " + q, q.getY() >= -EPS);
                }
            }
        }
        assertEquals(2, arcs);
    }

    @Test
    public void openCascadeCylinderHasASeam() throws IOException {
        Wireframe w = wireframe("cylinder-occ.step");
        assertEquals(3, w.getPolylines().size());
        assertEquals(0, w.placeholderCount());
    }

    @Test
    public void unsupportedEdgeIsAPlaceholder() throws IOException {
        Wireframe w = wireframe("unsupported.step");
        assertEquals(6, w.getPolylines().size());
        assertEquals(1, w.placeholderCount());
        for (Polyline p : w.getPolylines()) {
            if (p.isPlaceholder()) {
                assertEquals(2, p.getPoints().size());
            } else {
                assertFalse(p.getPoints().isEmpty());
            }
        }
    }
}
