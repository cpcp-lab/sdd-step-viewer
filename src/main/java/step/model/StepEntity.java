package step.model;

/**
 * The root of all entity classes. EXPRESS has no common supertype of all entities; this
 * class is an implementation device that holds what every instance has: its instance id
 * ({@code #n}) and, for representation items, its name.
 */
public abstract class StepEntity {

    private final int id;
    private final String name;

    protected StepEntity(int id, String name) {
        this.id = id;
        this.name = name == null ? "" : name;
    }

    /** Returns the instance id, i.e. n in {@code #n}. */
    public int getId() {
        return id;
    }

    /** Returns the name attribute (often empty in the dataset). */
    public String getName() {
        return name;
    }

    /** Returns the STEP entity type name, e.g. {@code CIRCLE}. */
    public abstract String getStepType();

    @Override
    public String toString() {
        return "#" + id + " " + getStepType();
    }
}
