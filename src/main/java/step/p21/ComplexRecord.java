package step.p21;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A complex instance {@code (TYPE_A(...) TYPE_B(...) ...)}: an instance of several entity
 * types at once (multiple inheritance in EXPRESS). Each type contributes a partial record
 * that holds the attributes declared by that type.
 */
public final class ComplexRecord extends InstanceRecord {

    private final List<SimpleRecord> parts;

    public ComplexRecord(int id, List<SimpleRecord> parts, int line) {
        super(id, line);
        this.parts = Collections.unmodifiableList(new ArrayList<SimpleRecord>(parts));
    }

    /** Returns the partial records, in the order written. The list cannot be modified. */
    public List<SimpleRecord> parts() {
        return parts;
    }

    /** Returns the partial record of the given type, or throws if there is none. */
    public SimpleRecord part(String typeName) {
        for (SimpleRecord p : parts) {
            if (p.getTypeName().equals(typeName)) {
                return p;
            }
        }
        throw new Part21Exception("#" + getId() + " has no part " + typeName, getLine());
    }

    @Override
    public List<String> typeNames() {
        List<String> names = new ArrayList<String>();
        for (SimpleRecord p : parts) {
            names.add(p.getTypeName());
        }
        return names;
    }

    @Override
    public boolean isComplex() {
        return true;
    }

    @Override
    public String key() {
        List<String> names = typeNames();
        Collections.sort(names);
        StringBuilder sb = new StringBuilder();
        for (String n : names) {
            if (sb.length() > 0) {
                sb.append('+');
            }
            sb.append(n);
        }
        return sb.toString();
    }

    @Override
    public ComplexRecord asComplex() {
        return this;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append('#').append(getId()).append("=(");
        for (SimpleRecord p : parts) {
            String s = p.toString();
            sb.append(s.substring(s.indexOf('=') + 1)).append(' ');
        }
        return sb.append(')').toString();
    }
}
