package step.model;

import java.util.List;

/** {@code ADVANCED_FACE}: a face on an elementary or B-spline surface, bounded by edge loops. */
public class AdvancedFace extends FaceSurface {

    public AdvancedFace(int id, String name, List<FaceBound> bounds, Surface faceGeometry, boolean sameSense) {
        super(id, name, bounds, faceGeometry, sameSense);
    }

    @Override
    public String getStepType() {
        return "ADVANCED_FACE";
    }
}
