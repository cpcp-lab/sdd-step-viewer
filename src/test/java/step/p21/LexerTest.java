package step.p21;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class LexerTest {

    private static List<Token> tokens(String text) throws IOException {
        Lexer lexer = new Lexer(new StringReader(text));
        List<Token> result = new ArrayList<Token>();
        while (true) {
            Token t = lexer.nextToken();
            if (t.getType() == TokenType.EOF) {
                return result;
            }
            result.add(t);
        }
    }

    private static Token single(String text) throws IOException {
        List<Token> ts = tokens(text);
        assertEquals("number of tokens in " + text, 1, ts.size());
        return ts.get(0);
    }

    private static void assertToken(TokenType type, String text, Token t) {
        assertEquals(type, t.getType());
        assertEquals(text, t.getText());
    }

    @Test
    public void keywords() throws IOException {
        assertToken(TokenType.KEYWORD, "CARTESIAN_POINT", single("CARTESIAN_POINT"));
        assertToken(TokenType.KEYWORD, "ISO-10303-21", single("ISO-10303-21"));
        assertToken(TokenType.KEYWORD, "END-ISO-10303-21", single("END-ISO-10303-21"));
        assertToken(TokenType.KEYWORD, "B_SPLINE_CURVE_WITH_KNOTS", single("B_SPLINE_CURVE_WITH_KNOTS"));
    }

    @Test
    public void instanceName() throws IOException {
        assertToken(TokenType.INSTANCE_NAME, "123", single("#123"));
    }

    @Test
    public void integers() throws IOException {
        assertToken(TokenType.INTEGER, "2", single("2"));
        assertToken(TokenType.INTEGER, "-5", single("-5"));
        assertToken(TokenType.INTEGER, "+7", single("+7"));
    }

    @Test
    public void reals() throws IOException {
        assertToken(TokenType.REAL, "7.", single("7."));
        assertToken(TokenType.REAL, "-0.996545758245", single("-0.996545758245"));
        assertToken(TokenType.REAL, "1.E-07", single("1.E-07"));
        assertToken(TokenType.REAL, "3.592566E+06", single("3.592566E+06"));
        assertToken(TokenType.REAL, "7.291877683466E+03", single("7.291877683466E+03"));
    }

    @Test
    public void strings() throws IOException {
        assertToken(TokenType.STRING, "", single("''"));
        assertToken(TokenType.STRING, "a'b", single("'a''b'"));
        assertToken(TokenType.STRING, "a,b(c);d", single("'a,b(c);d'"));
        assertToken(TokenType.STRING, "2;1", single("'2;1'"));
        assertToken(TokenType.STRING, "Context #1", single("'Context #1'"));
        // a line break inside a string is not part of its value
        assertToken(TokenType.STRING, "abcdef", single("'abc\ndef'"));
    }

    @Test
    public void controlDirectivesAreKeptRaw() throws IOException {
        assertToken(TokenType.STRING, "\\X2\\30AB\\X0\\", single("'\\X2\\30AB\\X0\\'"));
    }

    @Test
    public void enumerations() throws IOException {
        assertToken(TokenType.ENUMERATION, "T", single(".T."));
        assertToken(TokenType.ENUMERATION, "F", single(".F."));
        assertToken(TokenType.ENUMERATION, "UNSPECIFIED", single(".UNSPECIFIED."));
        assertToken(TokenType.ENUMERATION, "PCURVE_S1", single(".PCURVE_S1."));
    }

    @Test
    public void unsetDerivedAndPunctuation() throws IOException {
        List<Token> ts = tokens("$*(),=;");
        TokenType[] expected = {TokenType.UNSET, TokenType.DERIVED, TokenType.LPAREN, TokenType.RPAREN,
            TokenType.COMMA, TokenType.EQUALS, TokenType.SEMICOLON};
        assertEquals(expected.length, ts.size());
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], ts.get(i).getType());
        }
    }

    @Test
    public void instanceInCompactAndSpacedStyles() throws IOException {
        List<Token> compact = tokens("#27=EDGE_CURVE('',#24,#26,#22,.T.);");
        List<Token> spaced = tokens("#27 = EDGE_CURVE( '', #24,\n  #26 , #22, .T. ) ;");
        assertEquals(compact.size(), spaced.size());
        for (int i = 0; i < compact.size(); i++) {
            assertEquals(compact.get(i).getType(), spaced.get(i).getType());
            assertEquals(compact.get(i).getText(), spaced.get(i).getText());
        }
    }

    @Test
    public void commentsAndLineBreaksAreSkipped() throws IOException {
        List<Token> ts = tokens("/* a comment\n over two lines */ #1 /**/ =\n\n X ( ) ;");
        assertEquals(6, ts.size());
        assertToken(TokenType.INSTANCE_NAME, "1", ts.get(0));
        assertToken(TokenType.KEYWORD, "X", ts.get(2));
    }

    @Test
    public void lineNumbers() throws IOException {
        List<Token> ts = tokens("ISO-10303-21;\nHEADER;\n\n#5 = A(\n'x\ny', 1);");
        assertEquals(1, ts.get(0).getLine()); // ISO-10303-21
        assertEquals(2, ts.get(2).getLine()); // HEADER
        assertEquals(4, ts.get(4).getLine()); // #5
        assertEquals(5, ts.get(8).getLine()); // 'x y' starts on line 5
        assertEquals(6, ts.get(10).getLine()); // 1 is on line 6
    }

    @Test
    public void peekDoesNotConsume() throws IOException {
        Lexer lexer = new Lexer(new StringReader("A B"));
        assertEquals("A", lexer.peek().getText());
        assertEquals("A", lexer.peek().getText());
        assertEquals("A", lexer.nextToken().getText());
        assertEquals("B", lexer.nextToken().getText());
        assertEquals(TokenType.EOF, lexer.nextToken().getType());
    }

    @Test
    public void errors() throws IOException {
        assertLexError("'abc", 1);
        assertLexError("\n/* abc", 2);
        assertLexError("#", 1);
        assertLexError(".T", 1);
        assertLexError("1.E", 1);
        assertLexError("\n\n@", 3);
    }

    private static void assertLexError(String text, int line) throws IOException {
        try {
            tokens(text);
            fail("expected Part21Exception for: " + text);
        } catch (Part21Exception e) {
            assertEquals("line of the error for: " + text, line, e.getLine());
        }
    }
}
