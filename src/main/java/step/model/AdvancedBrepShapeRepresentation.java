package step.model;

import java.util.List;

/** {@code ADVANCED_BREP_SHAPE_REPRESENTATION}: the entry point of the geometry; its items contain the solid. */
public class AdvancedBrepShapeRepresentation extends ShapeRepresentation {

    public AdvancedBrepShapeRepresentation(int id, String name, List<RepresentationItem> items) {
        super(id, name, items);
    }

    @Override
    public String getStepType() {
        return "ADVANCED_BREP_SHAPE_REPRESENTATION";
    }
}
