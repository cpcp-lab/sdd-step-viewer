package step.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** {@code EDGE_LOOP}: a closed chain of oriented edges; each edge ends where the next one starts. */
public class EdgeLoop extends Loop {

    private final List<OrientedEdge> edgeList;

    public EdgeLoop(int id, String name, List<OrientedEdge> edgeList) {
        super(id, name);
        this.edgeList = Collections.unmodifiableList(new ArrayList<OrientedEdge>(edgeList));
    }

    public List<OrientedEdge> getEdgeList() {
        return edgeList;
    }

    @Override
    public List<TopologicalRepresentationItem> children() {
        return new ArrayList<TopologicalRepresentationItem>(edgeList);
    }

    @Override
    public String getStepType() {
        return "EDGE_LOOP";
    }
}
