package render;

import java.util.List;

import geom.Vec3;

/**
 * Projects model points onto the screen along a {@link ViewDirection}. First a point is
 * mapped to view coordinates (u, v): its components along the view's right and up axes, in
 * model units. Then (u, v) is scaled and moved to pixel coordinates, with the y axis
 * pointing down as in Java 2D.
 */
public class OrthographicProjection implements Projection {

    private final ViewDirection view;
    private final double scale;
    private final double centerU;
    private final double centerV;
    private final double screenX;
    private final double screenY;

    /**
     * @param scale pixels per model unit
     * @param centerU the view coordinate u shown at {@code screenX}
     * @param centerV the view coordinate v shown at {@code screenY}
     */
    public OrthographicProjection(ViewDirection view, double scale, double centerU, double centerV,
            double screenX, double screenY) {
        this.view = view;
        this.scale = scale;
        this.centerU = centerU;
        this.centerV = centerV;
        this.screenX = screenX;
        this.screenY = screenY;
    }

    /**
     * Returns a projection that fits {@code points} into a {@code width} × {@code height}
     * pixel area, leaving {@code margin} pixels on each side, with the points centered.
     */
    public static OrthographicProjection fit(ViewDirection view, List<Vec3> points, int width, int height,
            int margin) {
        double minU = Double.POSITIVE_INFINITY;
        double maxU = Double.NEGATIVE_INFINITY;
        double minV = Double.POSITIVE_INFINITY;
        double maxV = Double.NEGATIVE_INFINITY;
        for (Vec3 p : points) {
            double u = p.dot(view.getRight());
            double v = p.dot(view.getUp());
            minU = Math.min(minU, u);
            maxU = Math.max(maxU, u);
            minV = Math.min(minV, v);
            maxV = Math.max(maxV, v);
        }
        if (points.isEmpty()) {
            minU = maxU = minV = maxV = 0;
        }
        double w = Math.max(1, width - 2 * margin);
        double h = Math.max(1, height - 2 * margin);
        double du = maxU - minU;
        double dv = maxV - minV;
        double scale;
        if (du <= 0 && dv <= 0) {
            scale = 1;
        } else if (du <= 0) {
            scale = h / dv;
        } else if (dv <= 0) {
            scale = w / du;
        } else {
            scale = Math.min(w / du, h / dv);
        }
        return new OrthographicProjection(view, scale, (minU + maxU) / 2, (minV + maxV) / 2, width / 2.0,
                height / 2.0);
    }

    public ViewDirection getView() {
        return view;
    }

    /** Returns the scale in pixels per model unit. */
    public double getScale() {
        return scale;
    }

    /** Returns the view coordinates {u, v} of {@code p}, in model units. */
    public double[] toView(Vec3 p) {
        return new double[] {p.dot(view.getRight()), p.dot(view.getUp())};
    }

    @Override
    public Vec3 toViewer() {
        return view.getToViewer();
    }

    @Override
    public double[] toScreen(Vec3 p) {
        double u = p.dot(view.getRight());
        double v = p.dot(view.getUp());
        return new double[] {screenX + scale * (u - centerU), screenY - scale * (v - centerV)};
    }
}
