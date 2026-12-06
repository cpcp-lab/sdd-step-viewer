package step.p21;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;

/**
 * Reads a Part 21 (ISO 10303-21) file into a {@link Part21File}.
 *
 * <p>The reader checks the syntax only. It does not know which entity types exist, and it
 * does not resolve references between instances. The grammar it accepts is:</p>
 *
 * <pre>
 * file      = "ISO-10303-21" ";" header data+ "END-ISO-10303-21" ";"
 * header    = "HEADER" ";" { KEYWORD "(" [ params ] ")" ";" } "ENDSEC" ";"
 * data      = "DATA" [ "(" params ")" ] ";" { instance } "ENDSEC" ";"
 * instance  = "#n" "=" ( simple | "(" simple { simple } ")" ) ";"
 * simple    = KEYWORD "(" [ params ] ")"
 * params    = param { "," param }
 * param     = INTEGER | REAL | STRING | ENUMERATION | "#n" | "$" | "*"
 *           | "(" [ params ] ")" | KEYWORD "(" param ")"
 * </pre>
 *
 * <p>Errors are reported as {@link Part21Exception} with the line number.</p>
 */
public class Part21Reader {

    private Lexer lexer;

    /** Reads a file. The text is decoded as ISO-8859-1, which keeps every byte. */
    public Part21File read(File file) throws IOException {
        Reader r = new BufferedReader(new InputStreamReader(new FileInputStream(file), "ISO-8859-1"));
        try {
            return read(r);
        } finally {
            r.close();
        }
    }

    /** Reads from a character stream. The stream is not closed. */
    public Part21File read(Reader reader) throws IOException {
        lexer = new Lexer(reader);
        expectKeyword("ISO-10303-21");
        expect(TokenType.SEMICOLON);
        Header header = parseHeader();
        Part21File file = new Part21File(header);
        if (!lexer.peek().isKeyword("DATA")) {
            throw unexpected(lexer.peek(), "DATA");
        }
        while (lexer.peek().isKeyword("DATA")) {
            parseDataSection(file);
        }
        expectKeyword("END-ISO-10303-21");
        expect(TokenType.SEMICOLON);
        return file;
    }

    // ------------------------------------------------------------------ sections

    private Header parseHeader() throws IOException {
        expectKeyword("HEADER");
        expect(TokenType.SEMICOLON);
        Header header = new Header();
        while (true) {
            Token t = lexer.nextToken();
            if (t.isKeyword("ENDSEC")) {
                expect(TokenType.SEMICOLON);
                return header;
            }
            if (t.getType() != TokenType.KEYWORD) {
                throw unexpected(t, "a header entity or ENDSEC");
            }
            expect(TokenType.LPAREN);
            List<Parameter> params = parseParamsUntilRParen();
            expect(TokenType.SEMICOLON);
            header.put(t.getText(), params);
        }
    }

    private void parseDataSection(Part21File file) throws IOException {
        expectKeyword("DATA");
        if (lexer.peek().getType() == TokenType.LPAREN) {
            lexer.nextToken();
            parseParamsUntilRParen(); // section parameters (Part 21 edition 3) are ignored
        }
        expect(TokenType.SEMICOLON);
        while (true) {
            Token t = lexer.nextToken();
            if (t.isKeyword("ENDSEC")) {
                expect(TokenType.SEMICOLON);
                return;
            }
            if (t.getType() != TokenType.INSTANCE_NAME) {
                throw unexpected(t, "an instance (#n = ...) or ENDSEC");
            }
            file.add(parseInstance(t));
        }
    }

    // ------------------------------------------------------------------ instances

    private InstanceRecord parseInstance(Token name) throws IOException {
        int id = parseId(name);
        expect(TokenType.EQUALS);
        Token t = lexer.nextToken();
        InstanceRecord record;
        if (t.getType() == TokenType.KEYWORD) {
            record = parseSimpleRecord(id, t);
        } else if (t.getType() == TokenType.LPAREN) {
            List<SimpleRecord> parts = new ArrayList<SimpleRecord>();
            while (lexer.peek().getType() == TokenType.KEYWORD) {
                parts.add(parseSimpleRecord(id, lexer.nextToken()));
            }
            if (parts.isEmpty()) {
                throw unexpected(lexer.peek(), "an entity type name");
            }
            expect(TokenType.RPAREN);
            record = new ComplexRecord(id, parts, name.getLine());
        } else {
            throw unexpected(t, "an entity type name or '('");
        }
        expect(TokenType.SEMICOLON);
        return record;
    }

    private SimpleRecord parseSimpleRecord(int id, Token typeName) throws IOException {
        expect(TokenType.LPAREN);
        List<Parameter> params = parseParamsUntilRParen();
        return new SimpleRecord(id, typeName.getText(), params, typeName.getLine());
    }

    // ------------------------------------------------------------------ parameters

    /** Parses {@code [ param { "," param } ] ")"}; the opening parenthesis is already consumed. */
    private List<Parameter> parseParamsUntilRParen() throws IOException {
        List<Parameter> params = new ArrayList<Parameter>();
        if (lexer.peek().getType() == TokenType.RPAREN) {
            lexer.nextToken();
            return params;
        }
        while (true) {
            params.add(parseParam());
            Token t = lexer.nextToken();
            if (t.getType() == TokenType.RPAREN) {
                return params;
            }
            if (t.getType() != TokenType.COMMA) {
                throw unexpected(t, "',' or ')'");
            }
        }
    }

    private Parameter parseParam() throws IOException {
        Token t = lexer.nextToken();
        switch (t.getType()) {
            case INTEGER:
                return NumberParam.ofInteger(parseLong(t));
            case REAL:
                return NumberParam.ofReal(Double.parseDouble(t.getText()));
            case STRING:
                return new StringParam(t.getText());
            case ENUMERATION:
                return new EnumParam(t.getText());
            case INSTANCE_NAME:
                return new ReferenceParam(parseId(t));
            case UNSET:
                return UnsetParam.INSTANCE;
            case DERIVED:
                return DerivedParam.INSTANCE;
            case LPAREN:
                return new ListParam(parseParamsUntilRParen());
            case KEYWORD:
                expect(TokenType.LPAREN);
                Parameter value = parseParam();
                expect(TokenType.RPAREN);
                return new TypedParam(t.getText(), value);
            default:
                throw unexpected(t, "a parameter value");
        }
    }

    // ------------------------------------------------------------------ helpers

    private Token expect(TokenType type) throws IOException {
        Token t = lexer.nextToken();
        if (t.getType() != type) {
            throw unexpected(t, describe(type));
        }
        return t;
    }

    private void expectKeyword(String word) throws IOException {
        Token t = lexer.nextToken();
        if (!t.isKeyword(word)) {
            throw unexpected(t, word);
        }
    }

    private static Part21Exception unexpected(Token t, String expected) {
        return new Part21Exception("expected " + expected + " but found " + t, t.getLine());
    }

    private static String describe(TokenType type) {
        switch (type) {
            case LPAREN:
                return "'('";
            case RPAREN:
                return "')'";
            case SEMICOLON:
                return "';'";
            case EQUALS:
                return "'='";
            case COMMA:
                return "','";
            default:
                return type.name();
        }
    }

    private static int parseId(Token t) {
        try {
            return Integer.parseInt(t.getText());
        } catch (NumberFormatException e) {
            throw new Part21Exception("instance id out of range: #" + t.getText(), t.getLine());
        }
    }

    private static long parseLong(Token t) {
        String s = t.getText();
        if (s.startsWith("+")) {
            s = s.substring(1);
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            throw new Part21Exception("integer out of range: " + t.getText(), t.getLine());
        }
    }
}
