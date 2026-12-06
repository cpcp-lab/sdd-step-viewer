package step.p21;

/** One token of a Part 21 file: its type, its text and the line where it starts. */
public final class Token {

    private final TokenType type;
    private final String text;
    private final int line;

    public Token(TokenType type, String text, int line) {
        this.type = type;
        this.text = text;
        this.line = line;
    }

    public TokenType getType() {
        return type;
    }

    /**
     * Returns the text of the token. For {@link TokenType#STRING} it is the decoded value,
     * for {@link TokenType#INSTANCE_NAME} the number without {@code #}, and for
     * {@link TokenType#ENUMERATION} the name without dots.
     */
    public String getText() {
        return text;
    }

    /** Returns the line (1-based) where the token starts. */
    public int getLine() {
        return line;
    }

    /** Returns true if this token is the keyword {@code word}. */
    public boolean isKeyword(String word) {
        return type == TokenType.KEYWORD && text.equals(word);
    }

    @Override
    public String toString() {
        switch (type) {
            case EOF:
                return "end of file";
            case STRING:
                return "string '" + text + "'";
            case INSTANCE_NAME:
                return "#" + text;
            case ENUMERATION:
                return "." + text + ".";
            default:
                return "'" + text + "'";
        }
    }
}
