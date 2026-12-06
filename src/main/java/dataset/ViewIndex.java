package dataset;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** The renderings of one part: the file {@code parts/<id>/views/index.json} of the dataset. */
public final class ViewIndex {

    /** The location of the index file inside a part's directory. */
    public static final String FILE = "views/index.json";

    private final List<ViewRecord> records;

    public ViewIndex(List<ViewRecord> records) {
        this.records = Collections.unmodifiableList(new ArrayList<ViewRecord>(records));
    }

    /** Reads {@code views/index.json} of the part in {@code partDir}. */
    public static ViewIndex load(File partDir) throws IOException {
        File file = new File(partDir, FILE);
        try {
            return parse(new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8"));
        } catch (IllegalArgumentException e) {
            throw new IOException(file + ": " + e.getMessage(), e);
        }
    }

    /** Reads the text of an index file. */
    public static ViewIndex parse(String text) {
        Map<String, Object> root = object(Json.parse(text), "the file");
        List<ViewRecord> records = new ArrayList<ViewRecord>();
        for (Object o : list(root.get("records"), "records")) {
            Map<String, Object> r = object(o, "a record");
            if (!"view".equals(r.get("record_type"))) {
                continue;
            }
            records.add(new ViewRecord(string(r, "view_id"), string(r, "png_path"), string(r, "view_role"),
                    string(r, "view_direction_frame"), integer(r, "width_px"), integer(r, "height_px"),
                    matrix(r, "view_matrix"), matrix(r, "projection_matrix")));
        }
        return new ViewIndex(records);
    }

    public List<ViewRecord> getRecords() {
        return records;
    }

    /** Returns the record with the given view role, or {@code null} if there is none. */
    public ViewRecord byRole(String role) {
        for (ViewRecord r : records) {
            if (role.equals(r.getViewRole())) {
                return r;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object o, String what) {
        if (!(o instanceof Map)) {
            throw new IllegalArgumentException(what + " is not an object");
        }
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> list(Object o, String what) {
        if (!(o instanceof List)) {
            throw new IllegalArgumentException(what + " is not an array");
        }
        return (List<Object>) o;
    }

    private static String string(Map<String, Object> r, String key) {
        Object o = r.get(key);
        if (!(o instanceof String)) {
            throw new IllegalArgumentException(key + " is not a string");
        }
        return (String) o;
    }

    private static double number(Object o, String what) {
        if (!(o instanceof Double)) {
            throw new IllegalArgumentException(what + " is not a number");
        }
        return ((Double) o).doubleValue();
    }

    private static int integer(Map<String, Object> r, String key) {
        double d = number(r.get(key), key);
        if (d != Math.rint(d)) {
            throw new IllegalArgumentException(key + " is not an integer");
        }
        return (int) d;
    }

    private static double[][] matrix(Map<String, Object> r, String key) {
        List<Object> rows = list(r.get(key), key);
        if (rows.size() != 4) {
            throw new IllegalArgumentException(key + " does not have 4 rows");
        }
        double[][] m = new double[4][4];
        for (int i = 0; i < 4; i++) {
            List<Object> row = list(rows.get(i), key + " row " + i);
            if (row.size() != 4) {
                throw new IllegalArgumentException(key + " row " + i + " does not have 4 columns");
            }
            for (int j = 0; j < 4; j++) {
                m[i][j] = number(row.get(j), key);
            }
        }
        return m;
    }
}
