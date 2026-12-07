package step.model;

import java.util.List;

/**
 * A rational B-spline curve (NURBS) with knots: in STEP, a complex instance of
 * {@code B_SPLINE_CURVE}, {@code B_SPLINE_CURVE_WITH_KNOTS}, and
 * {@code RATIONAL_B_SPLINE_CURVE}, among others. Each control point has a positive weight;
 * the curve is evaluated in homogeneous coordinates and divided by the weight, so that it
 * can represent conics exactly.
 */
public class RationalBSplineCurveWithKnots extends BSplineCurveWithKnots {

    private final double[] weightsData;

    /**
     * @throws IllegalArgumentException as {@link BSplineCurveWithKnots}, or if there is not
     *         one positive weight per control point
     */
    public RationalBSplineCurveWithKnots(int id, String name, int degree, List<CartesianPoint> controlPointsList,
            String curveForm, String closedCurve, String selfIntersect, int[] knotMultiplicities, double[] knots,
            String knotSpec, double[] weightsData) {
        super(id, name, degree, controlPointsList, curveForm, closedCurve, selfIntersect, knotMultiplicities, knots,
                knotSpec, checkNotNull(weightsData));
        this.weightsData = weightsData.clone();
    }

    private static double[] checkNotNull(double[] weights) {
        if (weights == null) {
            throw new IllegalArgumentException("weights are missing");
        }
        return weights;
    }

    public double[] getWeightsData() {
        return weightsData.clone();
    }

    @Override
    public String getStepType() {
        return "RATIONAL_B_SPLINE_CURVE";
    }
}
