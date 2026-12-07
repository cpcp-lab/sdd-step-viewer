package dataset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;

import org.junit.Test;

public class SourceContextTest {

    @Test
    public void drawingIdOfTheFirstRecordThatHasOne() {
        SourceContext c = SourceContext.parse("{\"records\": [{\"record_type\": \"other\"},"
                + " {\"record_type\": \"paired_step_source\", \"drawing_id\": \"drawing_abc\"}]}");
        assertEquals("drawing_abc", c.getDrawingId());
        assertEquals(new File(new File("data/drawings/drawing_abc/views"), "view_001.png").getAbsoluteFile(),
                c.sheetImage(new File("data/parts")));
    }

    @Test
    public void noDrawing() {
        SourceContext c = SourceContext.parse("{\"records\": []}");
        assertNull(c.getDrawingId());
        assertNull(c.sheetImage(new File("parts")));
    }

    @Test(expected = IllegalArgumentException.class)
    public void noRecords() {
        SourceContext.parse("{}");
    }

    @Test
    public void targetPartsOfTheDataset() throws IOException {
        File parts = new File(System.getProperty("dataset.dir", "OrlaMechCAD-Nano"), "parts");
        assumeTrue(parts.isDirectory());
        SourceContext c = SourceContext.load(new File(parts, "part_2478c3bd693ffcf584533590"));
        assertEquals("drawing_f744f57865534fe024b3b5ad", c.getDrawingId());
        assertTrue(c.sheetImage(parts).isFile());
    }
}
