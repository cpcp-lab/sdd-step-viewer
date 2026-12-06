package step.build;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import step.model.ManifoldSolidBrep;
import step.model.Representation;
import step.model.RepresentationItem;
import step.model.StepEntity;
import step.p21.InstanceRecord;
import step.p21.Parameter;
import step.p21.Part21Exception;
import step.p21.Part21File;

/**
 * Builds a {@link StepModel} from a {@link Part21File}.
 *
 * <p>It starts from each {@code ADVANCED_BREP_SHAPE_REPRESENTATION}, and builds only what
 * is reachable from there. References are resolved on demand by {@link #resolve}, which
 * caches each entity: an instance that is referred to many times becomes one Java object,
 * and forward references need no special handling.</p>
 *
 * <p>A builder is used for one file at a time.</p>
 */
public class ModelBuilder {

    /** The type of the roots from which the model is built. */
    public static final String ROOT_TYPE = "ADVANCED_BREP_SHAPE_REPRESENTATION";

    private final EntityFactory factory;
    private final SkipPolicy skipPolicy;

    private Part21File file;
    private Map<Integer, StepEntity> cache;
    private Set<Integer> skipped;
    private Set<Integer> inProgress;
    private List<String> warnings;

    /** Creates a builder with the standard builders and the skip policy of FR-1.5. */
    public ModelBuilder() {
        this(EntityFactory.standard(), new SkipPolicy());
    }

    public ModelBuilder(EntityFactory factory, SkipPolicy skipPolicy) {
        this.factory = factory;
        this.skipPolicy = skipPolicy;
    }

    /**
     * Builds the model of {@code p21}.
     *
     * @throws ModelBuildException if the content is broken
     */
    public StepModel build(Part21File p21) {
        file = p21;
        cache = new LinkedHashMap<Integer, StepEntity>();
        skipped = new HashSet<Integer>();
        inProgress = new HashSet<Integer>();
        warnings = new ArrayList<String>();
        try {
            List<ManifoldSolidBrep> solids = new ArrayList<ManifoldSolidBrep>();
            List<InstanceRecord> roots = file.findByType(ROOT_TYPE);
            if (roots.isEmpty()) {
                warnings.add("no " + ROOT_TYPE + " found");
            }
            for (InstanceRecord root : roots) {
                Representation rep = resolve(root.getId(), Representation.class);
                if (rep == null) {
                    continue;
                }
                for (RepresentationItem item : rep.getItems()) {
                    if (item instanceof ManifoldSolidBrep) {
                        solids.add((ManifoldSolidBrep) item);
                    }
                }
            }
            return new StepModel(file.getHeader(), solids, cache, warnings);
        } finally {
            file = null;
            cache = null;
            skipped = null;
            inProgress = null;
            warnings = null;
        }
    }

    /**
     * Returns the entity of instance {@code id}, building it the first time. Returns
     * {@code null} if the instance was skipped because its type has no builder, or because
     * its builder returned {@code null}.
     *
     * @throws ModelBuildException if the instance does not exist, is not of type
     *         {@code expected}, or is part of a cycle
     */
    public <T extends StepEntity> T resolve(int id, Class<T> expected) {
        Integer key = Integer.valueOf(id);
        StepEntity entity = cache.get(key);
        if (entity == null) {
            if (skipped.contains(key)) {
                return null;
            }
            if (inProgress.contains(key)) {
                throw new ModelBuildException("cycle of references", id);
            }
            InstanceRecord record = file.get(id);
            if (record == null) {
                throw new ModelBuildException("reference to an instance that does not exist", id);
            }
            EntityBuilder builder = factory.get(record.key());
            if (builder == null) {
                skip(record);
                return null;
            }
            inProgress.add(key);
            try {
                entity = builder.build(record, this);
            } catch (Part21Exception e) {
                throw new ModelBuildException(record.key() + ": " + e.getMessage(), id, e);
            } finally {
                inProgress.remove(key);
            }
            if (entity == null) {
                skipped.add(key);
                return null;
            }
            cache.put(key, entity);
        }
        if (!expected.isInstance(entity)) {
            throw new ModelBuildException("expected " + expected.getSimpleName() + " but was "
                    + entity.getStepType(), id);
        }
        return expected.cast(entity);
    }

    /**
     * Resolves a reference that must not be skipped.
     *
     * @throws ModelBuildException if the referenced instance is skipped
     */
    public <T extends StepEntity> T require(int ownerId, Parameter ref, Class<T> expected) {
        T entity = resolve(ref.asReference(), expected);
        if (entity == null) {
            throw new ModelBuildException("required " + expected.getSimpleName() + " #" + ref.asReference()
                    + " was skipped", ownerId);
        }
        return entity;
    }

    /** Resolves a reference that may be skipped; returns {@code null} if it is. */
    public <T extends StepEntity> T optional(Parameter ref, Class<T> expected) {
        return resolve(ref.asReference(), expected);
    }

    /** Resolves a list of references. Skipped elements are left out of the result. */
    public <T extends StepEntity> List<T> resolveList(Parameter list, Class<T> expected) {
        List<T> result = new ArrayList<T>();
        for (Parameter p : list.asList()) {
            T entity = resolve(p.asReference(), expected);
            if (entity != null) {
                result.add(entity);
            }
        }
        return result;
    }

    /** Adds a warning to the model. */
    public void warn(String message) {
        warnings.add(message);
    }

    private void skip(InstanceRecord record) {
        skipped.add(Integer.valueOf(record.getId()));
        if (skipPolicy.warns(record)) {
            warnings.add("#" + record.getId() + " " + record.key() + ": unsupported type, skipped");
        }
    }
}
