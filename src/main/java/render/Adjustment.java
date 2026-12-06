package render;

import geom.Vec3;

/**
 * A small rigid motion of a model, for lining a drawing up with a reference image: a rotation
 * by {@code rzDegrees} about the vertical line (parallel to z) through a pivot, then a
 * translation by (dx, dy, dz). Lengths are in model units. Immutable.
 */
public final class Adjustment {

    /** No motion. */
    public static final Adjustment NONE = new Adjustment(0, 0, 0, 0);

    private final double dx;
    private final double dy;
    private final double dz;
    private final double rzDegrees;

    public Adjustment(double dx, double dy, double dz, double rzDegrees) {
        this.dx = dx;
        this.dy = dy;
        this.dz = dz;
        this.rzDegrees = rzDegrees;
    }

    public double getDx() {
        return dx;
    }

    public double getDy() {
        return dy;
    }

    public double getDz() {
        return dz;
    }

    public double getRzDegrees() {
        return rzDegrees;
    }

    public boolean isNone() {
        return dx == 0 && dy == 0 && dz == 0 && rzDegrees == 0;
    }

    /** Moves {@code p}, rotating it about the vertical line through {@code pivot}. */
    public Vec3 apply(Vec3 p, Vec3 pivot) {
        double a = Math.toRadians(rzDegrees);
        double c = Math.cos(a);
        double s = Math.sin(a);
        double x = p.getX() - pivot.getX();
        double y = p.getY() - pivot.getY();
        return new Vec3(pivot.getX() + c * x - s * y + dx, pivot.getY() + s * x + c * y + dy, p.getZ() + dz);
    }

    /**
     * Returns {@code base} applied to the points after they are moved by this adjustment. Its
     * {@link Projection#toViewer()} is the base direction rotated back by the adjustment's
     * rotation: the moved model is seen from there in model coordinates.
     */
    public Projection after(final Projection base, final Vec3 pivot) {
        if (isNone()) {
            return base;
        }
        return new Projection() {
            @Override
            public double[] toScreen(Vec3 p) {
                return base.toScreen(apply(p, pivot));
            }

            @Override
            public Vec3 toViewer() {
                return new Adjustment(0, 0, 0, -rzDegrees).apply(base.toViewer(), Vec3.ZERO);
            }
        };
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Adjustment)) {
            return false;
        }
        Adjustment a = (Adjustment) o;
        return dx == a.dx && dy == a.dy && dz == a.dz && rzDegrees == a.rzDegrees;
    }

    @Override
    public int hashCode() {
        long h = Double.doubleToLongBits(dx);
        h = 31 * h + Double.doubleToLongBits(dy);
        h = 31 * h + Double.doubleToLongBits(dz);
        h = 31 * h + Double.doubleToLongBits(rzDegrees);
        return (int) (h ^ (h >>> 32));
    }

    @Override
    public String toString() {
        return "Adjustment(" + dx + ", " + dy + ", " + dz + ", " + rzDegrees + " deg)";
    }
}
