package step.p21;

/**
 * Signals a syntax error in a Part 21 file, or an access to a parameter of the wrong kind.
 *
 * <p>This is an unchecked exception, so that code that reads parameters
 * (for example the entity builders) does not have to declare it everywhere.</p>
 */
public class Part21Exception extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Line number of the error, or -1 if it is not known. */
    private final int line;

    /** Creates an exception without a line number. */
    public Part21Exception(String message) {
        this(message, -1);
    }

    /** Creates an exception for the given line (1-based). */
    public Part21Exception(String message, int line) {
        super(line > 0 ? "line " + line + ": " + message : message);
        this.line = line;
    }

    /** Returns the line number of the error (1-based), or -1 if it is not known. */
    public int getLine() {
        return line;
    }
}
