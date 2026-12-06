package step.p21;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The HEADER section of a Part 21 file. It holds the parameters of each header entity
 * ({@code FILE_DESCRIPTION}, {@code FILE_NAME}, {@code FILE_SCHEMA}, and any others),
 * and offers accessors for the common fields.
 */
public final class Header {

    private final Map<String, List<Parameter>> entries = new LinkedHashMap<String, List<Parameter>>();

    /** Adds a header entity. Used by {@link Part21Reader}. */
    void put(String name, List<Parameter> params) {
        entries.put(name, Collections.unmodifiableList(new ArrayList<Parameter>(params)));
    }

    /** Returns the parameters of a header entity, or null if the header does not have it. */
    public List<Parameter> entry(String name) {
        return entries.get(name);
    }

    /** Returns the names of the header entities, in the order written. */
    public List<String> entryNames() {
        return new ArrayList<String>(entries.keySet());
    }

    /** {@code FILE_DESCRIPTION.description}: the list of description strings. */
    public List<String> getDescription() {
        return stringList("FILE_DESCRIPTION", 0);
    }

    /** {@code FILE_NAME.name}. */
    public String getFileName() {
        return string("FILE_NAME", 0);
    }

    /** {@code FILE_NAME.time_stamp}. */
    public String getTimeStamp() {
        return string("FILE_NAME", 1);
    }

    /** {@code FILE_NAME.preprocessor_version}: usually the exporter, e.g. "Open CASCADE STEP processor 7.6". */
    public String getPreprocessorVersion() {
        return string("FILE_NAME", 4);
    }

    /** {@code FILE_NAME.originating_system}: the CAD system, e.g. "FreeCAD". */
    public String getOriginatingSystem() {
        return string("FILE_NAME", 5);
    }

    /** {@code FILE_SCHEMA.schema_identifiers}, e.g. "AUTOMOTIVE_DESIGN { 1 0 10303 214 1 1 1 1 }". */
    public List<String> getSchemaNames() {
        return stringList("FILE_SCHEMA", 0);
    }

    private String string(String entity, int index) {
        List<Parameter> params = entries.get(entity);
        if (params == null || index >= params.size() || params.get(index).isUnset()) {
            return null;
        }
        return params.get(index).asString();
    }

    private List<String> stringList(String entity, int index) {
        List<String> result = new ArrayList<String>();
        List<Parameter> params = entries.get(entity);
        if (params != null && index < params.size()) {
            for (Parameter p : params.get(index).asList()) {
                result.add(p.asString());
            }
        }
        return result;
    }
}
