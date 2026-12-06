package step.p21;

import java.util.List;

/**
 * A value wrapped in a defined type, such as {@code LENGTH_MEASURE(1.E-07)}.
 *
 * <p>The value accessors ({@code asDouble()} and the others) are delegated to the
 * wrapped value, so a typed value can be read like a plain one.
 * {@link #getTypeName()} gives the name of the defined type.</p>
 */
public final class TypedParam extends Parameter {

    private final String typeName;
    private final Parameter value;

    public TypedParam(String typeName, Parameter value) {
        this.typeName = typeName;
        this.value = value;
    }

    /** Returns the name of the defined type, e.g. {@code LENGTH_MEASURE}. */
    public String getTypeName() {
        return typeName;
    }

    /** Returns the wrapped value. */
    public Parameter getValue() {
        return value;
    }

    @Override
    public String kind() {
        return "typed " + typeName;
    }

    @Override
    public double asDouble() {
        return value.asDouble();
    }

    @Override
    public int asInt() {
        return value.asInt();
    }

    @Override
    public String asString() {
        return value.asString();
    }

    @Override
    public boolean asBoolean() {
        return value.asBoolean();
    }

    @Override
    public String asEnum() {
        return value.asEnum();
    }

    @Override
    public int asReference() {
        return value.asReference();
    }

    @Override
    public List<Parameter> asList() {
        return value.asList();
    }

    @Override
    public String toString() {
        return typeName + "(" + value + ")";
    }
}
