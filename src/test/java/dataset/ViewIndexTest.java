package dataset;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import step.build.TestModels;

public class ViewIndexTest {

    private static final String MATRIX = "[[1,0,0,-1],[0,1,0,-2],[0,0,1,-3],[0,0,0,1]]";

    @Test
    public void readsViewRecordsAndSkipsOtherRecords() {
        ViewIndex index = ViewIndex.parse("{\"records\": ["
                + "{\"record_type\": \"note\"},"
                + "{\"record_type\": \"view\", \"view_id\": \"view_002\", \"png_path\": \"views/view_002.png\","
                + " \"view_role\": \"positive_x\", \"view_direction_frame\": \"exported_body\","
                + " \"width_px\": 1000, \"height_px\": 800, \"view_matrix\": " + MATRIX + ","
                + " \"projection_matrix\": " + MATRIX + ", \"extra\": [true, null]}]}");
        assertEquals(1, index.getRecords().size());
        ViewRecord r = index.byRole("positive_x");
        assertEquals("view_002", r.getViewId());
        assertEquals("views/view_002.png", r.getPngPath());
        assertEquals("exported_body", r.getViewDirectionFrame());
        assertEquals(1000, r.getWidth());
        assertEquals(800, r.getHeight());
        assertArrayEquals(new double[] {0, 1, 0, -2}, r.getViewMatrix()[1], 0);
        assertNull(index.byRole("isometric"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsAMatrixOfTheWrongSize() {
        ViewIndex.parse("{\"records\": [{\"record_type\": \"view\", \"view_id\": \"v\", \"png_path\": \"p\","
                + " \"view_role\": \"r\", \"view_direction_frame\": \"f\", \"width_px\": 1, \"height_px\": 1,"
                + " \"view_matrix\": [[1,0,0,0]], \"projection_matrix\": " + MATRIX + "}]}");
    }

    /** Every part of the dataset has the seven views, each with its own image. */
    @Test
    public void everyDatasetPartHasSevenViews() throws IOException {
        File parts = TestModels.datasetParts();
        assumeTrue("dataset not found: " + parts, parts.isDirectory());
        Set<String> roles = new HashSet<String>(Arrays.asList("isometric", "positive_x", "negative_x",
                "positive_y", "negative_y", "positive_z", "negative_z"));
        int checked = 0;
        for (File part : parts.listFiles()) {
            if (!new File(part, ViewIndex.FILE).isFile()) {
                continue;
            }
            ViewIndex index = ViewIndex.load(part);
            assertEquals(part.getName(), 7, index.getRecords().size());
            for (String role : roles) {
                ViewRecord r = index.byRole(role);
                assertEquals(part.getName() + " " + role, true, new File(part, r.getPngPath()).isFile());
            }
            checked++;
        }
        assertEquals(14, checked);
    }
}
