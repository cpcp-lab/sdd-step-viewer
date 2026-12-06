package step.model;

/** {@code EDGE}: a connection between two vertices. */
public abstract class Edge extends TopologicalRepresentationItem {

    protected Edge(int id, String name) {
        super(id, name);
    }

    /** Returns the vertex where the edge starts. */
    public abstract Vertex start();

    /** Returns the vertex where the edge ends. */
    public abstract Vertex end();
}
