package step.p21;

/** A string parameter, such as {@code 'abc'}. The value is stored without quotes. */
public final class StringParam extends Parameter {

    private final String value;

    public StringParam(String value) {
        this.value = value;
    }

    @Override
    public String kind() {
        return "string";
    }

    @Override
    public String asString() {
        return value;
    }

    @Override
    public String toString() {
        return "'" + value.replace("'", "''") + "'";
    }
}
