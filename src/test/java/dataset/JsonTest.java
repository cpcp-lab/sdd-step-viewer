package dataset;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.Test;

public class JsonTest {

    @Test
    public void readsScalars() {
        assertEquals(Double.valueOf(-12.5e-3), Json.parse("-12.5e-3"));
        assertEquals(Double.valueOf(0), Json.parse(" 0 "));
        assertEquals(Boolean.TRUE, Json.parse("true"));
        assertEquals(Boolean.FALSE, Json.parse("false"));
        assertNull(Json.parse("null"));
        assertEquals("a\"b\\c/\n\u00e9", Json.parse("\"a\\\"b\\\\c\\/\\n\\u00e9\""));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void readsNestedValuesInOrder() {
        Map<String, Object> m = (Map<String, Object>) Json.parse(
                "{ \"z\": [1, [2, 3], {}], \"a\": {\"b\": []} , \"m\": \"x\" }");
        assertEquals(Arrays.asList("z", "a", "m"), Arrays.asList(m.keySet().toArray()));
        List<Object> z = (List<Object>) m.get("z");
        assertEquals(Double.valueOf(1), z.get(0));
        assertEquals(Arrays.<Object>asList(2.0, 3.0), z.get(1));
        assertTrue(((Map<?, ?>) z.get(2)).isEmpty());
        assertTrue(((List<?>) ((Map<?, ?>) m.get("a")).get("b")).isEmpty());
    }

    @Test
    public void rejectsBadText() {
        for (String bad : new String[] {"", "{", "[1,]", "{\"a\" 1}", "{a: 1}", "1 2", "-", "1.", "tru",
                "\"abc", "\"\\x\"", "[1 2]"}) {
            try {
                Json.parse(bad);
                fail("accepted " + bad);
            } catch (IllegalArgumentException e) {
                assertTrue(e.getMessage(), e.getMessage().startsWith("JSON, offset "));
            }
        }
    }
}
