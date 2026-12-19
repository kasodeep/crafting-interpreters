package lox;

import java.util.List;

/**
 * A recursive descent parser for Lox expressions.
 *
 * <p>
 * Each method corresponds to one rule of the (unambiguous) expression grammar,
 * ordered from lowest to highest precedence:
 *
 * <pre>
 * expression  → equality ;
 * equality    → comparison ( ( "!=" | "==" ) comparison )* ;
 * comparison  → term ( ( ">" | ">=" | "<" | "<=" ) term )* ;
 * term        → factor ( ( "-" | "+" ) factor )* ;
 * factor      → unary ( ( "/" | "*" ) unary )* ;
 * unary       → ( "!" | "-" ) unary | primary ;
 * primary     → NUMBER | STRING | "true" | "false" | "nil"
 *             | "(" expression ")" ;
 * </pre>
 *
 * <p>
 * Binary rules are left-associative (implemented with loops); the unary rule
 * is right-associative (implemented with recursion).
 */
public class Parser {

    /** The token stream produced by the scanner. It ends with an EOF token. */
    private final List<Token> tokens;

    /** Index of the next token waiting to be consumed. */
    private int current = 0;

    /**
     * Creates a parser over the given tokens.
     *
     * @param tokens the scanned tokens, terminated by an EOF token
     */
    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    /**
     * Parses a single expression from the token stream.
     *
     * @return the root of the syntax tree, or {@code null} if a syntax error
     *         occurred (the error has already been reported)
     */
    public Expr parse() {
        try {
            return expression();
        } catch (ParseError error) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Grammar rules (lowest to highest precedence)
    // ------------------------------------------------------------------

    /**
     * {@code expression → equality ;}
     */
    private Expr expression() {
        return equality();
    }

    /**
     * {@code equality → comparison ( ( "!=" | "==" ) comparison )* ;}
     *
     * <p>
     * Left-associative: {@code a == b == c} is {@code (a == b) == c}.
     */
    private Expr equality() {
        Expr expr = comparison();

        while (match(TokenType.BANG_EQUAL, TokenType.EQUAL_EQUAL)) {
            Token operator = previous();
            Expr right = comparison();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    /**
     * {@code comparison → term ( ( ">" | ">=" | "<" | "<=" ) term )* ;}
     */
    private Expr comparison() {
        Expr expr = term();

        while (match(TokenType.GREATER, TokenType.GREATER_EQUAL,
                TokenType.LESS, TokenType.LESS_EQUAL)) {
            Token operator = previous();
            Expr right = term();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    /**
     * {@code term → factor ( ( "-" | "+" ) factor )* ;}
     */
    private Expr term() {
        Expr expr = factor();

        while (match(TokenType.MINUS, TokenType.PLUS)) {
            Token operator = previous();
            Expr right = factor();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    /**
     * {@code factor → unary ( ( "/" | "*" ) unary )* ;}
     */
    private Expr factor() {
        Expr expr = unary();

        while (match(TokenType.SLASH, TokenType.STAR)) {
            Token operator = previous();
            Expr right = unary();
            expr = new Expr.Binary(expr, operator, right);
        }

        return expr;
    }

    /**
     * {@code unary → ( "!" | "-" ) unary | primary ;}
     *
     * <p>
     * Right-associative: {@code !!a} is {@code !(!a)}.
     */
    private Expr unary() {
        if (match(TokenType.BANG, TokenType.MINUS)) {
            Token operator = previous();
            Expr right = unary();
            return new Expr.Unary(operator, right);
        }

        return primary();
    }

    /**
     * <pre>
     * primary → NUMBER | STRING | "true" | "false" | "nil"
     *         | "(" expression ")" ;
     * </pre>
     *
     * @throws ParseError if the current token cannot start an expression
     */
    private Expr primary() {
        if (match(TokenType.FALSE)) {
            return new Expr.Literal(false);
        }
        if (match(TokenType.TRUE)) {
            return new Expr.Literal(true);
        }
        if (match(TokenType.NIL)) {
            return new Expr.Literal(null);
        }

        if (match(TokenType.NUMBER, TokenType.STRING)) {
            return new Expr.Literal(previous().literal);
        }

        if (match(TokenType.LEFT_PAREN)) {
            Expr expr = expression();
            consume(TokenType.RIGHT_PAREN, "Expect ')' after expression.");
            return new Expr.Grouping(expr);
        }

        throw error(peek(), "Expect expression.");
    }

    // ------------------------------------------------------------------
    // Error handling
    // ------------------------------------------------------------------

    /**
     * Consumes the current token if it has the expected type.
     *
     * @param type    the required token type
     * @param message the error message to report if the type does not match
     * @return the consumed token
     * @throws ParseError if the current token is not of the expected type
     */
    private Token consume(TokenType type, String message) {
        if (check(type)) {
            return advance();
        }

        throw error(peek(), message);
    }

    /**
     * Reports a syntax error and returns an exception for the caller to throw.
     *
     * <p>
     * The exception is returned rather than thrown so the caller decides
     * whether to unwind the stack (panic mode) or keep going.
     *
     * @param token   the token at which the error occurred
     * @param message a description of the error
     * @return a new {@link ParseError}
     */
    private ParseError error(Token token, String message) {
        Lox.error(token, message);
        return new ParseError();
    }

    /**
     * Recovers from a syntax error by discarding tokens until a likely
     * statement boundary is reached ("panic mode" synchronization).
     *
     * <p>
     * Stops after a semicolon, or just before a keyword that normally begins a
     * statement. Not called yet: it becomes useful once the parser handles
     * statements.
     */
    private void synchronize() {
        advance();

        while (!isAtEnd()) {
            if (previous().type == TokenType.SEMICOLON) {
                return;
            }

            switch (peek().type) {
                case CLASS:
                case FUN:
                case VAR:
                case FOR:
                case IF:
                case WHILE:
                case PRINT:
                case RETURN:
                    return;
                default:
                    break;
            }

            advance();
        }
    }

    // ------------------------------------------------------------------
    // Token helpers
    // ------------------------------------------------------------------

    /**
     * Consumes the current token if it matches any of the given types.
     *
     * @param types the token types to look for
     * @return {@code true} if a token was consumed
     */
    private boolean match(TokenType... types) {
        for (TokenType type : types) {
            if (check(type)) {
                advance();
                return true;
            }
        }

        return false;
    }

    /**
     * Tests the current token's type without consuming it.
     *
     * @param type the type to test for
     * @return {@code true} if the current token has that type; always
     *         {@code false} at the end of input
     */
    private boolean check(TokenType type) {
        if (isAtEnd()) {
            return false;
        }
        return peek().type == type;
    }

    /**
     * Consumes the current token and returns it.
     *
     * @return the token that was just consumed
     */
    private Token advance() {
        if (!isAtEnd()) {
            current++;
        }
        return previous();
    }

    /**
     * @return {@code true} if the only token left is EOF
     */
    private boolean isAtEnd() {
        return peek().type == TokenType.EOF;
    }

    /**
     * @return the current token, without consuming it
     */
    private Token peek() {
        return tokens.get(current);
    }

    /**
     * @return the most recently consumed token
     */
    private Token previous() {
        return tokens.get(current - 1);
    }

    /**
     * Marker exception used to unwind the parser after a syntax error.
     */
    private static class ParseError extends RuntimeException {
    }
}