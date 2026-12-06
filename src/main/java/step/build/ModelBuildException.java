package step.build;

/**
 * An error in the content of a STEP file, found while building the model: a reference to
 * an instance that does not exist, a parameter of the wrong kind, a reference to an entity
 * of an unexpected type, or a cycle of references.
 */
public class ModelBuildException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final int instanceId;

    public ModelBuildException(String message, int instanceId) {
        super("#" + instanceId + ": " + message);
        this.instanceId = instanceId;
    }

    public ModelBuildException(String message, int instanceId, Throwable cause) {
        super("#" + instanceId + ": " + message, cause);
        this.instanceId = instanceId;
    }

    /** Returns the id of the instance being built when the error occurred. */
    public int getInstanceId() {
        return instanceId;
    }
}
