package step.build;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import step.model.ManifoldSolidBrep;
import step.model.StepEntity;
import step.p21.Header;

/** The result of building: the solids, every built entity by id, the header, and the warnings. */
public class StepModel {

    private final Header header;
    private final List<ManifoldSolidBrep> solids;
    private final Map<Integer, StepEntity> entities;
    private final List<String> warnings;

    public StepModel(Header header, List<ManifoldSolidBrep> solids, Map<Integer, StepEntity> entities,
            List<String> warnings) {
        this.header = header;
        this.solids = Collections.unmodifiableList(new ArrayList<ManifoldSolidBrep>(solids));
        this.entities = Collections.unmodifiableMap(new TreeMap<Integer, StepEntity>(entities));
        this.warnings = Collections.unmodifiableList(new ArrayList<String>(warnings));
    }

    public Header getHeader() {
        return header;
    }

    /** Returns the solids, in file order. Every file of the dataset has one. */
    public List<ManifoldSolidBrep> getSolids() {
        return solids;
    }

    /** Returns the entity built for instance {@code id}, or {@code null} if it was not built. */
    public StepEntity getEntity(int id) {
        return entities.get(Integer.valueOf(id));
    }

    /** Returns all built entities, sorted by id. */
    public Map<Integer, StepEntity> getEntities() {
        return entities;
    }

    /** Returns the warnings about skipped instances. */
    public List<String> getWarnings() {
        return warnings;
    }
}
