package step.build;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import step.p21.InstanceRecord;

/**
 * Decides how instances of types without a builder are skipped (FR-1.5): silently, for the
 * pcurve-related types that are ignored on purpose, or with a warning, for any other type.
 */
public class SkipPolicy {

    /** The pcurve-related types of FR-1.5. */
    public static final Set<String> PCURVE_TYPES = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
            "PCURVE", "DEFINITIONAL_REPRESENTATION", "PARAMETRIC_REPRESENTATION_CONTEXT",
            "AXIS2_PLACEMENT_2D")));

    private final Set<String> silent;

    /** Creates the policy of FR-1.5: the pcurve-related types are skipped silently. */
    public SkipPolicy() {
        this(PCURVE_TYPES);
    }

    /** Creates a policy that skips the given types silently. */
    public SkipPolicy(Set<String> silentTypes) {
        this.silent = new HashSet<String>(silentTypes);
    }

    /**
     * Returns whether skipping {@code record} needs a warning. A complex instance is skipped
     * silently if any of its type names is silent.
     */
    public boolean warns(InstanceRecord record) {
        for (String type : record.typeNames()) {
            if (silent.contains(type)) {
                return false;
            }
        }
        return true;
    }
}
