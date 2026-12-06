package render;

import geom.Vec3;

/** Maps model points to pixel coordinates, with the y axis pointing down as in Java 2D. */
public interface Projection {

    /** Returns the pixel coordinates {x, y} of {@code p}. */
    double[] toScreen(Vec3 p);

    /** Returns the unit vector, in model coordinates, from the model toward the viewer. */
    Vec3 toViewer();
}
