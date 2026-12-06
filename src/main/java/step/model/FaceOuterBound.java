package step.model;

/** {@code FACE_OUTER_BOUND}: the outer boundary of a face. Only sldprt2step writes it (FR-1.4). */
public class FaceOuterBound extends FaceBound {

    public FaceOuterBound(int id, String name, Loop bound, boolean orientation) {
        super(id, name, bound, orientation);
    }

    @Override
    public String getStepType() {
        return "FACE_OUTER_BOUND";
    }
}
