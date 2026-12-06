package step.p21;

import java.util.List;

/**
 * A parameter value of an entity instance.
 *
 * <p>Each subclass answers only the accessors that make sense for its kind; the others
 * throw {@link Part21Exception}. Callers can therefore read values without checking the
 * concrete class (no {@code instanceof}).</p>
 */
public abstract class Parameter {

    /** Returns a short name of the kind of parameter, used in error messages (e.g. "string"). */
    public abstract String kind();

    /** Returns the value as a real. Integers are accepted too. */
    public double asDouble() {
        throw mismatch("number");
    }

    /** Returns the value as an integer. Reals are not accepted. */
    public int asInt() {
        throw mismatch("integer");
    }

    /** Returns the value of a string. */
    public String asString() {
        throw mismatch("string");
    }

    /** Returns the value of a boolean enumeration ({@code .T.} or {@code .F.}). */
    public boolean asBoolean() {
        throw mismatch("boolean");
    }

    /** Returns the name of an enumeration, without dots. */
    public String asEnum() {
        throw mismatch("enumeration");
    }

    /** Returns the id of a referenced instance ({@code #n} gives n). */
    public int asReference() {
        throw mismatch("reference");
    }

    /** Returns the elements of a list. The returned list cannot be modified. */
    public List<Parameter> asList() {
        throw mismatch("list");
    }

    /** Returns true for {@code $} (an omitted optional value). */
    public boolean isUnset() {
        return false;
    }

    /** Returns true for {@code *} (a value derived from other attributes). */
    public boolean isDerived() {
        return false;
    }

    /** Creates the exception thrown when this parameter is read as the wrong kind. */
    protected Part21Exception mismatch(String expected) {
        return new Part21Exception("expected " + expected + " but was " + kind() + " " + this);
    }
}
