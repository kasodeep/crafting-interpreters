package lox;

/**
 * A single unit of source code produced by Scanner.
 * It bundles a lexeme with its type, literal value and line number.
 */
public class Token {

    /** What kind of token this is. */
    final TokenType type;

    /** The raw substring of the source code. */
    final String lexeme;

    /** Runtime value of a number or string lexeme; null for other tokens. */
    final Object literal;

    /** Line number where the token appears. */
    final int line;

    /**
     * Creates a token.
     *
     * @param type    the token type
     * @param lexeme  the raw text from the source
     * @param literal the runtime value, or null
     * @param line    the line number
     */
    public Token(TokenType type, String lexeme, Object literal, int line) {
        this.type = type;
        this.lexeme = lexeme;
        this.literal = literal;
        this.line = line;
    }

    /**
     * Returns the token
     *
     * @return a readable form of the token
     */
    @Override
    public String toString() {
        return type + " " + lexeme + " " + literal;
    }
}