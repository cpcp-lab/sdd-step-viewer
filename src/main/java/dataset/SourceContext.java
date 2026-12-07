package dataset;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Where a part comes from: the file {@code parts/<id>/source_context.json} of the dataset. Only
 * the id of the drawing that depicts the part is read.
 */
public final class SourceContext {

    /** The location of the file inside a part's directory. */
    public static final String FILE = "source_context.json";

    private final String drawingId;

    public SourceContext(String drawingId) {
        this.drawingId = drawingId;
    }

    /** Reads {@code source_context.json} of the part in {@code partDir}. */
    public static SourceContext load(File partDir) throws IOException {
        File file = new File(partDir, FILE);
        try {
            return parse(new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8"));
        } catch (IllegalArgumentException e) {
            throw new IOException(file + ": " + e.getMessage(), e);
        }
    }

    /**
     * Reads the text of a source context file: the {@code drawing_id} of the first record that
     * has one.
     *
     * @throws IllegalArgumentException if the text is not JSON, or has no list of records
     */
    @SuppressWarnings("unchecked")
    public static SourceContext parse(String text) {
        Object root = Json.parse(text);
        if (!(root instanceof Map)) {
            throw new IllegalArgumentException("the file is not a JSON object");
        }
        Object records = ((Map<String, Object>) root).get("records");
        if (!(records instanceof List)) {
            throw new IllegalArgumentException("no list of records");
        }
        for (Object r : (List<Object>) records) {
            if (r instanceof Map) {
                Object id = ((Map<String, Object>) r).get("drawing_id");
                if (id instanceof String) {
                    return new SourceContext((String) id);
                }
            }
        }
        return new SourceContext(null);
    }

    /** Returns the id of the drawing, e.g. {@code drawing_f744f57865534fe024b3b5ad}, or {@code null}. */
    public String getDrawingId() {
        return drawingId;
    }

    /**
     * Returns the preview image of the drawing sheet, {@code drawings/<id>/views/view_001.png},
     * where {@code drawings} is next to {@code partsDir}; or {@code null} if there is no drawing.
     */
    public File sheetImage(File partsDir) {
        if (drawingId == null) {
            return null;
        }
        File drawings = new File(partsDir.getAbsoluteFile().getParentFile(), "drawings");
        return new File(new File(new File(drawings, drawingId), "views"), "view_001.png");
    }
}
