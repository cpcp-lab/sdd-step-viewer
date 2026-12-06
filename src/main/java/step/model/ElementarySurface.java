package step.model;

import geom.Frame3;

/** {@code ELEMENTARY_SURFACE}: a surface defined in the local frame of its {@code position}. */
public abstract class ElementarySurface extends Surface {

    private final Axis2Placement3D position;

    protected ElementarySurface(int id, String name, Axis2Placement3D position) {
        super(id, name);
        this.position = position;
    }

    public Axis2Placement3D getPosition() {
        return position;
    }

    /** Returns the local frame of the surface. */
    protected Frame3 frame() {
        return position.toFrame();
    }
}
