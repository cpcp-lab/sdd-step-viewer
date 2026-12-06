package step.p21;

/**
 * {@code *}: a value derived from other attributes, which the file does not store
 * (for example the start and end of an {@code ORIENTED_EDGE}). There is only one instance.
 */
public final class DerivedParam extends Parameter {

    /** The single instance. */
    public static final DerivedParam INSTANCE = new DerivedParam();

    private DerivedParam() {
    }

    @Override
    public String kind() {
        return "derived";
    }

    @Override
    public boolean isDerived() {
        return true;
    }

    @Override
    public String toString() {
        return "*";
    }
}
