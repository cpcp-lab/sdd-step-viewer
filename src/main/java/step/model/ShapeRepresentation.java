package step.model;

import java.util.List;

/** {@code SHAPE_REPRESENTATION}: a representation of a shape. */
public class ShapeRepresentation extends Representation {

    public ShapeRepresentation(int id, String name, List<RepresentationItem> items) {
        super(id, name, items);
    }

    @Override
    public String getStepType() {
        return "SHAPE_REPRESENTATION";
    }
}
