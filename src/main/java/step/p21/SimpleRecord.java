package step.p21;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A simple instance {@code TYPE(params...)}: a type name and its parameters.
 * The partial records of a {@link ComplexRecord} are also simple records; they share the
 * id of the complex instance.
 */
public final class SimpleRecord extends InstanceRecord {

    private final String typeName;
    private final List<Parameter> params;

    public SimpleRecord(int id, String typeName, List<Parameter> params, int line) {
        super(id, line);
        this.typeName = typeName;
        this.params = Collections.unmodifiableList(new ArrayList<Parameter>(params));
    }

    /** Returns the entity type name, e.g. {@code CARTESIAN_POINT}. */
    public String getTypeName() {
        return typeName;
    }

    /** Returns the parameter at {@code index} (0-based). */
    public Parameter param(int index) {
        if (index < 0 || index >= params.size()) {
            throw new Part21Exception("#" + getId() + " " + typeName + " has no parameter " + index
                    + " (it has " + params.size() + ")", getLine());
        }
        return params.get(index);
    }

    /** Returns the number of parameters. */
    public int paramCount() {
        return params.size();
    }

    /** Returns all parameters. The returned list cannot be modified. */
    public List<Parameter> params() {
        return params;
    }

    @Override
    public List<String> typeNames() {
        return Collections.singletonList(typeName);
    }

    @Override
    public boolean isComplex() {
        return false;
    }

    @Override
    public String key() {
        return typeName;
    }

    @Override
    public SimpleRecord asSimple() {
        return this;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append('#').append(getId()).append('=').append(typeName).append('(');
        for (int i = 0; i < params.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(params.get(i));
        }
        return sb.append(')').toString();
    }
}
