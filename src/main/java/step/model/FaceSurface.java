package step.model;

import java.util.List;

/**
 * {@code FACE_SURFACE}: a face that lies on a surface. If {@code sameSense} is false, the
 * outward normal of the face is opposite to the surface normal. The surface is
 * {@code null} when its type is not supported.
 */
public abstract class FaceSurface extends Face {

    private final Surface faceGeometry;
    private final boolean sameSense;

    protected FaceSurface(int id, String name, List<FaceBound> bounds, Surface faceGeometry, boolean sameSense) {
        super(id, name, bounds);
        this.faceGeometry = faceGeometry;
        this.sameSense = sameSense;
    }

    /** Returns the surface, or {@code null} if its type is not supported. */
    public Surface getFaceGeometry() {
        return faceGeometry;
    }

    public boolean isSameSense() {
        return sameSense;
    }
}
