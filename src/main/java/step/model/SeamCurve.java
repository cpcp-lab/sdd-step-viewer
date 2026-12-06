package step.model;

/**
 * {@code SEAM_CURVE}: the seam of a closed surface, e.g. the line where the side of a
 * cylinder closes on itself. Both of its pcurves lie on the same surface. It behaves like
 * {@link SurfaceCurve}.
 */
public class SeamCurve extends SurfaceCurve {

    public SeamCurve(int id, String name, Curve curve3d) {
        super(id, name, curve3d);
    }

    @Override
    public String getStepType() {
        return "SEAM_CURVE";
    }
}
