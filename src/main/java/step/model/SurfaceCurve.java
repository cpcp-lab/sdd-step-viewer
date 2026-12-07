package step.model;

import geom.Vec3;

/**
 * {@code SURFACE_CURVE}: a 3D curve together with its images in the parameter spaces of
 * the adjacent surfaces (pcurves). Only the 3D curve is kept: the pcurves are not read
 * (FR-1.5). Every {@link Curve} method <b>delegates</b> to the 3D curve.
 */
public class SurfaceCurve extends Curve {

    private final Curve curve3d;

    public SurfaceCurve(int id, String name, Curve curve3d) {
        super(id, name);
        if (curve3d == null) {
            throw new IllegalArgumentException("curve3d is null");
        }
        this.curve3d = curve3d;
    }

    /** Returns the wrapped 3D curve. */
    public Curve getCurve3d() {
        return curve3d;
    }

    @Override
    public Vec3 evaluate(double t) {
        return curve3d.evaluate(t);
    }

    @Override
    public double parameterOf(Vec3 p) {
        return curve3d.parameterOf(p);
    }

    @Override
    public boolean isStraight() {
        return curve3d.isStraight();
    }

    @Override
    public boolean isPeriodic() {
        return curve3d.isPeriodic();
    }

    @Override
    public double period() {
        return curve3d.period();
    }

    @Override
    public double[] parameterBounds() {
        return curve3d.parameterBounds();
    }

    @Override
    public double[] breaks() {
        return curve3d.breaks();
    }

    @Override
    public boolean isPiecewiseStraight() {
        return curve3d.isPiecewiseStraight();
    }

    @Override
    public String getStepType() {
        return "SURFACE_CURVE";
    }
}
