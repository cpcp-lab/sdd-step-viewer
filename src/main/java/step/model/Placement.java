package step.model;

/** {@code PLACEMENT}: a located coordinate system. */
public abstract class Placement extends GeometricRepresentationItem {

    private final CartesianPoint location;

    protected Placement(int id, String name, CartesianPoint location) {
        super(id, name);
        this.location = location;
    }

    public CartesianPoint getLocation() {
        return location;
    }
}
