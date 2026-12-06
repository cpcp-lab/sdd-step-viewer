package step.p21;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;

import org.junit.Test;

/** Each malformed input must raise Part21Exception with the line of the error. */
public class Part21ReaderErrorTest {

    /** Line of "DATA;" in {@link Part21ReaderTest#file(String)}; the data starts on the next line. */
    private static final int DATA_LINE = Part21ReaderTest.HEADER.split("\n").length + 1;

    private static Part21Exception parseError(String text) throws IOException {
        try {
            Part21ReaderTest.parse(text);
        } catch (Part21Exception e) {
            return e;
        }
        fail("expected Part21Exception");
        return null;
    }

    private static void assertDataError(String data, int lineInData, String messagePart) throws IOException {
        Part21Exception e = parseError(Part21ReaderTest.file(data));
        assertEquals("line for: " + data + " (" + e.getMessage() + ")", DATA_LINE + lineInData, e.getLine());
        assertTrue("message '" + e.getMessage() + "' should contain '" + messagePart + "'",
            e.getMessage().contains(messagePart));
    }

    @Test
    public void unbalancedParentheses() throws IOException {
        assertDataError("#1 = A((1,2);", 1, "expected ',' or ')'");
        assertDataError("#1 = A(1));", 1, "expected ';'");
    }

    @Test
    public void missingSemicolon() throws IOException {
        assertDataError("#1 = A(1)\n#2 = B(2);", 2, "expected ';' but found #2");
    }

    @Test
    public void missingDataSection() throws IOException {
        Part21Exception e = parseError(Part21ReaderTest.HEADER + "END-ISO-10303-21;");
        assertEquals(DATA_LINE, e.getLine());
        assertTrue(e.getMessage().contains("expected DATA"));
    }

    @Test
    public void missingEndsec() throws IOException {
        Part21Exception e = parseError(Part21ReaderTest.HEADER + "DATA;\n#1 = A();\nEND-ISO-10303-21;");
        assertEquals(DATA_LINE + 2, e.getLine());
        assertTrue(e.getMessage().contains("ENDSEC"));
    }

    @Test
    public void missingHeaderEndsec() throws IOException {
        Part21Exception e = parseError("ISO-10303-21;\nHEADER;\nFILE_SCHEMA(('X'));\nDATA;\nENDSEC;\nEND-ISO-10303-21;");
        assertEquals(4, e.getLine());
    }

    @Test
    public void missingMagicLine() throws IOException {
        Part21Exception e = parseError("HEADER;\nENDSEC;\n");
        assertEquals(1, e.getLine());
        assertTrue(e.getMessage().contains("ISO-10303-21"));
    }

    @Test
    public void duplicateInstanceId() throws IOException {
        assertDataError("#1 = A();\n#2 = B();\n#1 = C();", 3, "duplicate instance #1");
    }

    @Test
    public void unterminatedString() throws IOException {
        assertDataError("#1 = A('abc);", 1, "unterminated string");
    }

    @Test
    public void unexpectedTokens() throws IOException {
        assertDataError("#1 A();", 1, "expected '='");
        assertDataError("#1 = 5;", 1, "expected an entity type name");
        assertDataError("#1 = ( );", 1, "expected an entity type name");
        assertDataError("#1 = A(=);", 1, "expected a parameter value");
        assertDataError("A();", 1, "expected an instance");
        assertDataError("#1 = A(B 1);", 1, "expected '('");
    }

    @Test
    public void endOfFileInsideInstance() throws IOException {
        Part21Exception e = parseError(Part21ReaderTest.HEADER + "DATA;\n#1 = A(1,\n");
        assertTrue(e.getMessage().contains("end of file"));
    }
}
