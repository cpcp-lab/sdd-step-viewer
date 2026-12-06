package step.p21;

/** The kinds of token produced by {@link Lexer}. */
public enum TokenType {
    /** A keyword such as {@code CARTESIAN_POINT}, {@code DATA} or {@code ISO-10303-21}. */
    KEYWORD,
    /** An entity instance name such as {@code #123}. The token text is the number without {@code #}. */
    INSTANCE_NAME,
    /** An integer such as {@code 2} or {@code -5}. */
    INTEGER,
    /** A real such as {@code 7.}, {@code -0.5} or {@code 1.E-07}. */
    REAL,
    /** A string such as {@code 'abc'}. The token text is the decoded value without quotes. */
    STRING,
    /** An enumeration such as {@code .T.}. The token text is the name without dots. */
    ENUMERATION,
    /** {@code $}: an omitted optional value. */
    UNSET,
    /** {@code *}: a value derived from other attributes. */
    DERIVED,
    /** {@code (} */
    LPAREN,
    /** {@code )} */
    RPAREN,
    /** {@code ,} */
    COMMA,
    /** {@code =} */
    EQUALS,
    /** {@code ;} */
    SEMICOLON,
    /** End of input. */
    EOF
}
