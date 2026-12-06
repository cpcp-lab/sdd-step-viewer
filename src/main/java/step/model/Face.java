package step.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** {@code FACE}: a region bounded by loops. */
public abstract class Face extends TopologicalRepresentationItem {

    private final List<FaceBound> bounds;

    protected Face(int id, String name, List<FaceBound> bounds) {
        super(id, name);
        this.bounds = Collections.unmodifiableList(new ArrayList<FaceBound>(bounds));
    }

    public List<FaceBound> getBounds() {
        return bounds;
    }

    @Override
    public List<TopologicalRepresentationItem> children() {
        return new ArrayList<TopologicalRepresentationItem>(bounds);
    }
}
