package step.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * {@code REPRESENTATION}: a container of representation items. The context of the items
 * (units and tolerance) is not modeled; lengths are assumed to be in mm.
 */
public class Representation extends StepEntity {

    private final List<RepresentationItem> items;

    public Representation(int id, String name, List<RepresentationItem> items) {
        super(id, name);
        this.items = Collections.unmodifiableList(new ArrayList<RepresentationItem>(items));
    }

    public List<RepresentationItem> getItems() {
        return items;
    }

    @Override
    public String getStepType() {
        return "REPRESENTATION";
    }
}
