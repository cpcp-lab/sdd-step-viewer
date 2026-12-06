package step.model;

/** {@code MANIFOLD_SOLID_BREP}: a solid bounded by one closed shell. The root of the topology tree. */
public class ManifoldSolidBrep extends SolidModel {

    private final ClosedShell outer;

    public ManifoldSolidBrep(int id, String name, ClosedShell outer) {
        super(id, name);
        this.outer = outer;
    }

    public ClosedShell getOuter() {
        return outer;
    }

    @Override
    public String getStepType() {
        return "MANIFOLD_SOLID_BREP";
    }
}
