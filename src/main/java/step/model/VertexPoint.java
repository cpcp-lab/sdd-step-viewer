package step.model;

import geom.Vec3;

/** {@code VERTEX_POINT}: a vertex located at a point. */
public class VertexPoint extends Vertex {

    private final Point vertexGeometry;

    public VertexPoint(int id, String name, Point vertexGeometry) {
        super(id, name);
        this.vertexGeometry = vertexGeometry;
    }

    public Point getVertexGeometry() {
        return vertexGeometry;
    }

    @Override
    public Vec3 point() {
        return vertexGeometry.toVec3();
    }

    @Override
    public String getStepType() {
        return "VERTEX_POINT";
    }
}
