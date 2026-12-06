package step.model;

import geom.Vec3;
import java.util.Collections;
import java.util.List;

/**
 * {@code VERTEX}: a point of the topology.
 *
 * <p>In STEP, only the subtype {@code VERTEX_POINT} has a location. {@link #point()} is
 * declared here anyway, so that edges and renderers can use any vertex without a cast.</p>
 */
public abstract class Vertex extends TopologicalRepresentationItem {

    protected Vertex(int id, String name) {
        super(id, name);
    }

    /** Returns the location of the vertex. */
    public abstract Vec3 point();

    @Override
    public List<TopologicalRepresentationItem> children() {
        return Collections.emptyList();
    }
}
