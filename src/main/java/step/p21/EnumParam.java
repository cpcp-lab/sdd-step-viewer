package step.p21;

/** An enumeration parameter, such as {@code .T.} or {@code .UNSPECIFIED.}. */
public final class EnumParam extends Parameter {

    private final String name;

    /** Creates an enumeration with the given name (without dots). */
    public EnumParam(String name) {
        this.name = name;
    }

    @Override
    public String kind() {
        return "enumeration";
    }

    @Override
    public String asEnum() {
        return name;
    }

    /** Returns true for {@code .T.} and false for {@code .F.}; other names are not booleans. */
    @Override
    public boolean asBoolean() {
        if (name.equals("T")) {
            return true;
        }
        if (name.equals("F")) {
            return false;
        }
        throw mismatch("boolean");
    }

    @Override
    public String toString() {
        return "." + name + ".";
    }
}
