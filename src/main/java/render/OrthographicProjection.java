package render;

import java.util.List;

import geom.Vec3;

/**
 * Projects model points onto the screen along the view given by {@link ViewAxes}, in any
 * direction. First a point is
 * mapped to view coordinates (u, v): its components along the view's right and up axes, in
 * model units. Then (u, v) is scaled and moved to pixel coordinates, with the y axis
 * pointing down as in Java 2D.
 */
public class OrthographicProjection implements Projection {

    private final ViewAxes axes;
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
    public OrthographicProjection(ViewAxes axes, double scale, double centerU, double centerV,
            double screenX, double screenY) {
        this.axes = axes;
        this.scale = scale;
        this.centerU = centerU;
        this.centerV = centerV;
        this.screenX = screenX;
        this.screenY = screenY;
    }

    /** The same, for a fixed view. */
    public OrthographicProjection(ViewDirection view, double scale, double centerU, double centerV,
            double screenX, double screenY) {
        this(view.getAxes(), scale, centerU, centerV, screenX, screenY);
    }

    /** {@link #fit(ViewAxes, List, int, int, int)} for a fixed view. */
    public static OrthographicProjection fit(ViewDirection view, List<Vec3> points, int width, int height,
            int margin) {
        return fit(view.getAxes(), points, width, height, margin);
    }

    /**
     * Returns a projection that fits {@code points} into a {@code width} × {@code height}
     * pixel area, leaving {@code margin} pixels on each side, with the points centered.
     */
    public static OrthographicProjection fit(ViewAxes axes, List<Vec3> points, int width, int height,
            int margin) {
        double minU = Double.POSITIVE_INFINITY;
        double maxU = Double.NEGATIVE_INFINITY;
        double minV = Double.POSITIVE_INFINITY;
        double maxV = Double.NEGATIVE_INFINITY;
        for (Vec3 p : points) {
            double u = p.dot(axes.getRight());
            double v = p.dot(axes.getUp());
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
        return new OrthographicProjection(axes, scale, (minU + maxU) / 2, (minV + maxV) / 2, width / 2.0,
                height / 2.0);
    }

    /**
     * Returns a projection in which the sphere of {@code radius} about {@code center} fills the
     * smaller side of a {@code width} × {@code height} pixel area, less {@code margin} pixels on
     * each side, with {@code center} at the middle of the area. Unlike {@link #fit}, the scale
     * does not depend on the direction, so a solid inside the sphere keeps its size while the
     * view turns, and never leaves the area.
     */
    public static OrthographicProjection fitSphere(ViewAxes axes, Vec3 center, double radius, int width,
            int height, int margin) {
        double side = Math.max(1, Math.min(width, height) - 2 * margin);
        double scale = radius > 0 ? side / (2 * radius) : 1;
        return new OrthographicProjection(axes, scale, center.dot(axes.getRight()), center.dot(axes.getUp()),
                width / 2.0, height / 2.0);
    }

    public ViewAxes getAxes() {
        return axes;
    }

    /** Returns the scale in pixels per model unit. */
    public double getScale() {
        return scale;
    }

    /** Returns the view coordinates {u, v} of {@code p}, in model units. */
    public double[] toView(Vec3 p) {
        return new double[] {p.dot(axes.getRight()), p.dot(axes.getUp())};
    }

    @Override
    public Vec3 toViewer() {
        return axes.getToViewer();
    }

    @Override
    public double[] toScreen(Vec3 p) {
        double u = p.dot(axes.getRight());
        double v = p.dot(axes.getUp());
        return new double[] {screenX + scale * (u - centerU), screenY - scale * (v - centerV)};
    }
}
