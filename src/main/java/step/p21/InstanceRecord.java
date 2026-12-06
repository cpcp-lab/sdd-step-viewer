package step.p21;

import java.util.List;

/**
 * One entity instance of the DATA section ({@code #id = ...;}), without interpretation.
 * It is either a {@link SimpleRecord} or a {@link ComplexRecord}.
 */
public abstract class InstanceRecord {

    private final int id;
    private final int line;

    protected InstanceRecord(int id, int line) {
        this.id = id;
        this.line = line;
    }

    /** Returns the instance id ({@code #id}). */
    public int getId() {
        return id;
    }

    /** Returns the line (1-based) where the instance starts, or -1 if it is not known. */
    public int getLine() {
        return line;
    }

    /** Returns the entity type names of this instance, in the order written. */
    public abstract List<String> typeNames();

    /**
     * Returns the key used to look up a builder for this instance: the type name of a
     * simple instance, or the sorted type names of a complex instance joined with {@code +}.
     */
    public abstract String key();

    /** Returns true for a complex instance, false for a simple one. */
    public abstract boolean isComplex();

    /** Returns true if this instance has the entity type {@code typeName}. */
    public boolean hasType(String typeName) {
        return typeNames().contains(typeName);
    }

    /** Returns this record as a simple record, or throws if it is complex. */
    public SimpleRecord asSimple() {
        throw new Part21Exception("#" + id + " is not a simple instance", line);
    }

    /** Returns this record as a complex record, or throws if it is simple. */
    public ComplexRecord asComplex() {
        throw new Part21Exception("#" + id + " is not a complex instance", line);
    }
}
