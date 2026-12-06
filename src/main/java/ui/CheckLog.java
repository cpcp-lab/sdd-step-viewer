package ui;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import render.Adjustment;

/**
 * The results of a visual check: one entry per (part, view), with a result
 * ({@link #PASS} or {@link #FAIL}), a comment, and the {@link Adjustment} with which the
 * wireframe was lined up with the image. It is stored as a CSV file with the header
 * {@code part,view,result,comment,dx_mm,dy_mm,dz_mm,rz_deg}, in UTF-8. Files of the first
 * version, with only the first four columns, are read with no adjustment. Entries keep the
 * order in which they were first recorded.
 */
public class CheckLog {

    public static final String PASS = "pass";
    public static final String FAIL = "fail";

    static final String HEADER = "part,view,result,comment,dx_mm,dy_mm,dz_mm,rz_deg";
    static final String OLD_HEADER = "part,view,result,comment";

    /** One recorded result. */
    public static final class Entry {
        private final String part;
        private final String view;
        private final String result;
        private final String comment;
        private final Adjustment adjustment;

        public Entry(String part, String view, String result, String comment, Adjustment adjustment) {
            this.part = part;
            this.view = view;
            this.result = result;
            this.comment = comment == null ? "" : comment;
            this.adjustment = adjustment == null ? Adjustment.NONE : adjustment;
        }

        public String getPart() {
            return part;
        }

        public String getView() {
            return view;
        }

        public String getResult() {
            return result;
        }

        public String getComment() {
            return comment;
        }

        public Adjustment getAdjustment() {
            return adjustment;
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<String, Entry>();

    private static String key(String part, String view) {
        return part + "/" + view;
    }

    /** Records a result with no adjustment, replacing any earlier one for the same part and view. */
    public void put(String part, String view, String result, String comment) {
        put(part, view, result, comment, Adjustment.NONE);
    }

    /** Records a result, replacing any earlier one for the same part and view. */
    public void put(String part, String view, String result, String comment, Adjustment adjustment) {
        entries.put(key(part, view), new Entry(part, view, result, comment, adjustment));
    }

    /** Returns the entry for a part and view, or {@code null} if there is none. */
    public Entry get(String part, String view) {
        return entries.get(key(part, view));
    }

    /** Returns all entries, in the order in which they were first recorded. */
    public List<Entry> entries() {
        return new ArrayList<Entry>(entries.values());
    }

    /** Returns the number of entries with the given result. */
    public int count(String result) {
        int n = 0;
        for (Entry e : entries.values()) {
            if (e.getResult().equals(result)) {
                n++;
            }
        }
        return n;
    }

    /** Reads a log. A file that does not exist gives an empty log. */
    public static CheckLog load(File file) throws IOException {
        CheckLog log = new CheckLog();
        if (!file.exists()) {
            return log;
        }
        BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), "UTF-8"));
        try {
            String line = in.readLine();
            if (line == null) {
                return log;
            }
            int columns;
            if (line.equals(HEADER)) {
                columns = 8;
            } else if (line.equals(OLD_HEADER)) {
                columns = 4;
            } else {
                throw new IOException(file + ": expected the header '" + HEADER + "' but found '" + line + "'");
            }
            int lineNo = 1;
            while ((line = in.readLine()) != null) {
                lineNo++;
                if (line.length() == 0) {
                    continue;
                }
                List<String> f = parseCsvLine(line);
                if (f.size() != columns) {
                    throw new IOException(file + ":" + lineNo + ": expected " + columns + " fields but found "
                            + f.size());
                }
                Adjustment a = Adjustment.NONE;
                if (columns == 8) {
                    try {
                        a = new Adjustment(Double.parseDouble(f.get(4)), Double.parseDouble(f.get(5)),
                                Double.parseDouble(f.get(6)), Double.parseDouble(f.get(7)));
                    } catch (NumberFormatException e) {
                        throw new IOException(file + ":" + lineNo + ": not a number: " + e.getMessage(), e);
                    }
                }
                log.put(f.get(0), f.get(1), f.get(2), f.get(3), a);
            }
        } finally {
            in.close();
        }
        return log;
    }

    /** Writes the log, replacing the file. */
    public void save(File file) throws IOException {
        File dir = file.getAbsoluteFile().getParentFile();
        if (dir != null && !dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("cannot create " + dir);
        }
        PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(file), "UTF-8"));
        try {
            out.print(HEADER + "\n");
            for (Entry e : entries.values()) {
                Adjustment a = e.getAdjustment();
                out.print(csv(e.getPart()) + "," + csv(e.getView()) + "," + csv(e.getResult()) + ","
                        + csv(e.getComment()) + "," + a.getDx() + "," + a.getDy() + "," + a.getDz() + ","
                        + a.getRzDegrees() + "\n");
            }
        } finally {
            out.close();
        }
        if (out.checkError()) {
            throw new IOException("cannot write " + file);
        }
    }

    /** Quotes a field if it contains a comma, a quote, or a line break. */
    static String csv(String s) {
        if (s.indexOf(',') < 0 && s.indexOf('"') < 0 && s.indexOf('\n') < 0 && s.indexOf('\r') < 0) {
            return s;
        }
        return "\"" + s.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ") + "\"";
    }

    /** Splits one CSV line into fields; quoted fields may contain commas and doubled quotes. */
    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<String>();
        StringBuilder sb = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        sb.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    sb.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                fields.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        fields.add(sb.toString());
        return fields;
    }
}
