package step.build;

import step.model.StepEntity;
import step.p21.InstanceRecord;

/**
 * Builds the entity of one STEP type from its record. Each implementation reads the
 * parameters in the order of the STEP attributes, and calls
 * {@link ModelBuilder#resolve(int, Class)} for references.
 */
public interface EntityBuilder {

    /**
     * Builds the entity, or returns {@code null} if it cannot be built because a part it
     * needs was skipped.
     */
    StepEntity build(InstanceRecord record, ModelBuilder ctx);
}
