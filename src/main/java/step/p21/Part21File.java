package step.p21;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The result of parsing a Part 21 file: the header and the instance records of the
 * DATA section(s), keyed by id. The records keep the order of the file.
 */
public final class Part21File {

    private final Header header;
    private final Map<Integer, InstanceRecord> records = new LinkedHashMap<Integer, InstanceRecord>();

    public Part21File(Header header) {
        this.header = header;
    }

    /** Adds a record. Used by {@link Part21Reader}. Throws if the id is already used. */
    void add(InstanceRecord record) {
        Integer id = Integer.valueOf(record.getId());
        if (records.containsKey(id)) {
            throw new Part21Exception("duplicate instance #" + id, record.getLine());
        }
        records.put(id, record);
    }

    public Header getHeader() {
        return header;
    }

    /** Returns the record with the given id, or null if there is none. */
    public InstanceRecord get(int id) {
        return records.get(Integer.valueOf(id));
    }

    /** Returns the number of instances. */
    public int size() {
        return records.size();
    }

    /** Returns the instance ids, in file order. */
    public Set<Integer> ids() {
        return Collections.unmodifiableSet(records.keySet());
    }

    /** Returns all records, in file order. */
    public Collection<InstanceRecord> records() {
        return Collections.unmodifiableCollection(records.values());
    }

    /**
     * Returns the records that have the entity type {@code typeName}: simple instances of
     * that type, and complex instances that include it.
     */
    public List<InstanceRecord> findByType(String typeName) {
        List<InstanceRecord> result = new ArrayList<InstanceRecord>();
        for (InstanceRecord r : records.values()) {
            if (r.hasType(typeName)) {
                result.add(r);
            }
        }
        return result;
    }
}
