package step.model;

import java.util.Collections;
import java.util.List;

/**
 * {@code ORIENTED_EDGE}: an edge used in a loop, possibly reversed. Its start and end are
 * derived (written as {@code *} in the file): they are those of the underlying edge, swapped
 * when {@code orientation} is false.
 */
public class OrientedEdge extends Edge {

    private final Edge edgeElement;
    private final boolean orientation;

    public OrientedEdge(int id, String name, Edge edgeElement, boolean orientation) {
        super(id, name);
        this.edgeElement = edgeElement;
        this.orientation = orientation;
    }

    public Edge getEdgeElement() {
        return edgeElement;
    }

    public boolean getOrientation() {
        return orientation;
    }

    @Override
    public Vertex start() {
        return orientation ? edgeElement.start() : edgeElement.end();
    }

    @Override
    public Vertex end() {
        return orientation ? edgeElement.end() : edgeElement.start();
    }

    @Override
    public List<TopologicalRepresentationItem> children() {
        return Collections.<TopologicalRepresentationItem>singletonList(edgeElement);
    }

    @Override
    public String getStepType() {
        return "ORIENTED_EDGE";
    }
}
