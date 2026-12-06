package step.p21;

/** A reference to another instance, such as {@code #123}. It is not resolved here. */
public final class ReferenceParam extends Parameter {

    private final int id;

    public ReferenceParam(int id) {
        this.id = id;
    }

    @Override
    public String kind() {
        return "reference";
    }

    @Override
    public int asReference() {
        return id;
    }

    @Override
    public String toString() {
        return "#" + id;
    }
}
