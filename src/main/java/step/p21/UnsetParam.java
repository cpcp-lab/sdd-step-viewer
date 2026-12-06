package step.p21;

/** {@code $}: an optional value that is omitted. There is only one instance. */
public final class UnsetParam extends Parameter {

    /** The single instance. */
    public static final UnsetParam INSTANCE = new UnsetParam();

    private UnsetParam() {
    }

    @Override
    public String kind() {
        return "unset";
    }

    @Override
    public boolean isUnset() {
        return true;
    }

    @Override
    public String toString() {
        return "$";
    }
}
