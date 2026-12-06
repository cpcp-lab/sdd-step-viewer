package step.p21;

/** An integer or real parameter, such as {@code 2}, {@code 7.} or {@code 1.E-07}. */
public final class NumberParam extends Parameter {

    private final double value;
    private final boolean integer;

    private NumberParam(double value, boolean integer) {
        this.value = value;
        this.integer = integer;
    }

    /** Creates an integer parameter. */
    public static NumberParam ofInteger(long value) {
        return new NumberParam(value, true);
    }

    /** Creates a real parameter. */
    public static NumberParam ofReal(double value) {
        return new NumberParam(value, false);
    }

    /** Returns true if the value was written as an integer. */
    public boolean isInteger() {
        return integer;
    }

    @Override
    public String kind() {
        return integer ? "integer" : "real";
    }

    @Override
    public double asDouble() {
        return value;
    }

    @Override
    public int asInt() {
        if (!integer || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw mismatch("integer");
        }
        return (int) value;
    }

    @Override
    public String toString() {
        return integer ? Long.toString((long) value) : Double.toString(value);
    }
}
