package step.model;

import java.util.Collections;
import java.util.List;

/** {@code FACE_BOUND}: one boundary of a face. If {@code orientation} is false, the loop is used reversed. */
public class FaceBound extends TopologicalRepresentationItem {

    private final Loop bound;
    private final boolean orientation;

    public FaceBound(int id, String name, Loop bound, boolean orientation) {
        super(id, name);
        this.bound = bound;
        this.orientation = orientation;
    }

    public Loop getBound() {
        return bound;
    }

    public boolean getOrientation() {
        return orientation;
    }

    @Override
    public List<TopologicalRepresentationItem> children() {
        return Collections.<TopologicalRepresentationItem>singletonList(bound);
    }

    @Override
    public String getStepType() {
        return "FACE_BOUND";
    }
}
