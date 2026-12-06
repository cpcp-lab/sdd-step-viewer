package step.p21;

import java.io.IOException;
import java.io.Reader;

/**
 * Splits the text of a Part 21 file into {@link Token}s.
 *
 * <p>Whitespace, line breaks and comments ({@code /* ... *&#47;}) between tokens are skipped,
 * so an instance may be split over several lines and spaced in any way.
 * Line breaks inside a string are dropped, as ISO 10303-21 requires.
 * The escape {@code ''} inside a string is decoded to {@code '}; other control directives
 * (such as {@code \X2\...\X0\}) are kept as they are.</p>
 */
public class Lexer {

    private static final int NO_CHAR = -2;

    private final Reader in;
    /** One character of look-ahead, or {@link #NO_CHAR}. */
    private int pushedBack = NO_CHAR;
    /** Current line (1-based). */
    private int line = 1;
    /** One token of look-ahead for {@link #peek()}, or null. */
    private Token peeked;

    public Lexer(Reader in) {
        this.in = in;
    }

    /** Returns the next token without consuming it. */
    public Token peek() throws IOException {
        if (peeked == null) {
            peeked = scan();
        }
        return peeked;
    }

    /** Returns the next token and consumes it. At the end of input it returns an EOF token. */
    public Token nextToken() throws IOException {
        Token t = peek();
        peeked = null;
        return t;
    }

    // ------------------------------------------------------------------ scanning

    private Token scan() throws IOException {
        skipSpaceAndComments();
        int startLine = line;
        int c = read();
        if (c < 0) {
            return new Token(TokenType.EOF, "", startLine);
        }
        switch (c) {
            case '(':
                return new Token(TokenType.LPAREN, "(", startLine);
            case ')':
                return new Token(TokenType.RPAREN, ")", startLine);
            case ',':
                return new Token(TokenType.COMMA, ",", startLine);
            case '=':
                return new Token(TokenType.EQUALS, "=", startLine);
            case ';':
                return new Token(TokenType.SEMICOLON, ";", startLine);
            case '$':
                return new Token(TokenType.UNSET, "$", startLine);
            case '*':
                return new Token(TokenType.DERIVED, "*", startLine);
            case '#':
                return scanInstanceName(startLine);
            case '\'':
                return scanString(startLine);
            case '.':
                return scanEnumeration(startLine);
            default:
                break;
        }
        if (isDigit(c) || c == '-' || c == '+') {
            return scanNumber(c, startLine);
        }
        if (isLetter(c) || c == '!') {
            return scanKeyword(c, startLine);
        }
        throw new Part21Exception("unexpected character '" + (char) c + "'", startLine);
    }

    private void skipSpaceAndComments() throws IOException {
        while (true) {
            int c = read();
            if (c < 0) {
                return;
            }
            if (Character.isWhitespace(c)) {
                continue;
            }
            if (c == '/') {
                int d = read();
                if (d == '*') {
                    skipComment();
                    continue;
                }
                unread(d);
            }
            unread(c);
            return;
        }
    }

    private void skipComment() throws IOException {
        int startLine = line;
        int prev = -1;
        while (true) {
            int c = read();
            if (c < 0) {
                throw new Part21Exception("unterminated comment", startLine);
            }
            if (prev == '*' && c == '/') {
                return;
            }
            prev = c;
        }
    }

    private Token scanInstanceName(int startLine) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c = read();
        while (isDigit(c)) {
            sb.append((char) c);
            c = read();
        }
        unread(c);
        if (sb.length() == 0) {
            throw new Part21Exception("'#' must be followed by digits", startLine);
        }
        return new Token(TokenType.INSTANCE_NAME, sb.toString(), startLine);
    }

    private Token scanString(int startLine) throws IOException {
        StringBuilder sb = new StringBuilder();
        while (true) {
            int c = read();
            if (c < 0) {
                throw new Part21Exception("unterminated string", startLine);
            }
            if (c == '\'') {
                int d = read();
                if (d == '\'') {
                    sb.append('\'');
                    continue;
                }
                unread(d);
                return new Token(TokenType.STRING, sb.toString(), startLine);
            }
            if (c == '\n' || c == '\r') {
                continue; // line breaks inside strings are not part of the value
            }
            sb.append((char) c);
        }
    }

    private Token scanEnumeration(int startLine) throws IOException {
        StringBuilder sb = new StringBuilder();
        int c = read();
        while (isLetter(c) || isDigit(c) || c == '_') {
            sb.append((char) c);
            c = read();
        }
        if (c != '.' || sb.length() == 0) {
            throw new Part21Exception("malformed enumeration '." + sb + "'", startLine);
        }
        return new Token(TokenType.ENUMERATION, sb.toString(), startLine);
    }

    private Token scanNumber(int first, int startLine) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append((char) first);
        int c = read();
        int digits = isDigit(first) ? 1 : 0;
        while (isDigit(c)) {
            sb.append((char) c);
            digits++;
            c = read();
        }
        if (digits == 0) {
            throw new Part21Exception("sign must be followed by digits", startLine);
        }
        boolean real = false;
        if (c == '.') {
            real = true;
            sb.append('.');
            c = read();
            while (isDigit(c)) {
                sb.append((char) c);
                c = read();
            }
        }
        if (c == 'E' || c == 'e') {
            real = true;
            sb.append('E');
            c = read();
            if (c == '-' || c == '+') {
                sb.append((char) c);
                c = read();
            }
            if (!isDigit(c)) {
                throw new Part21Exception("malformed exponent in '" + sb + "'", startLine);
            }
            while (isDigit(c)) {
                sb.append((char) c);
                c = read();
            }
        }
        unread(c);
        return new Token(real ? TokenType.REAL : TokenType.INTEGER, sb.toString(), startLine);
    }

    private Token scanKeyword(int first, int startLine) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append((char) first);
        int c = read();
        // '-' is allowed so that ISO-10303-21 and END-ISO-10303-21 are single keywords.
        while (isLetter(c) || isDigit(c) || c == '_' || c == '-') {
            sb.append((char) c);
            c = read();
        }
        unread(c);
        return new Token(TokenType.KEYWORD, sb.toString(), startLine);
    }

    // ------------------------------------------------------------------ characters

    private int read() throws IOException {
        int c;
        if (pushedBack != NO_CHAR) {
            c = pushedBack;
            pushedBack = NO_CHAR;
        } else {
            c = in.read();
        }
        if (c == '\n') {
            line++;
        }
        return c;
    }

    private void unread(int c) {
        if (c == '\n') {
            line--;
        }
        pushedBack = c;
    }

    private static boolean isDigit(int c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isLetter(int c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');
    }
}
