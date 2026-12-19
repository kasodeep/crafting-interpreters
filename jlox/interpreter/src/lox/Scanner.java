package lox;

import static lox.TokenType.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Turns raw source text into a list of tokens (the "lexer" or "scanner").
 *
 * <h2>Scanning theory</h2>
 * <ul>
 * <li><b>Lexeme:</b> a raw chunk of source text, like {@code "var"} or
 * {@code "123"}. Lexemes are only the raw substrings of the source code.</li>
 * <li><b>Token:</b> a lexeme bundled with extra info: its type, its literal
 * value (for numbers and strings) and its line number.</li>
 * <li><b>Lexical grammar:</b> the rules that say which character sequences form
 * a valid lexeme. For most languages these rules are simple enough to be
 * described with regular expressions.</li>
 * <li><b>How it works:</b> the scanner walks the source one character at a
 * time. {@code start} marks the beginning of the current lexeme and
 * {@code current} is the character we are looking at. When a lexeme ends, we
 * cut {@code source[start..current)} out and make a token from it.</li>
 * <li><b>Lookahead:</b> sometimes one character is not enough to decide what
 * we have. {@code !} could be {@code !} or {@code !=}. So we peek at the next
 * character without consuming it ({@link #peek()}, {@link #peekNext()}).</li>
 * <li><b>Maximal munch:</b> when two lexical rules can both match the text, the
 * one that matches the most characters wins. This is why {@code orchid} is an
 * identifier and not the keyword {@code or} followed by {@code chid}.</li>
 * <li><b>Keywords vs identifiers:</b> we scan a whole word first, then look it
 * up in a table. If it is there, it is a keyword; otherwise it is an
 * identifier.</li>
 * <li><b>Numbers:</b> we use Java's own {@code Double.parseDouble} to turn the
 * lexeme into a real double value.</li>
 * <li><b>Strings:</b> the lexeme includes the quotes, but the literal value
 * does not. Lox has no escape sequences like {@code \n}; if it did, we would
 * unescape them when creating the value.</li>
 * <li><b>Errors:</b> an unexpected character is reported, but scanning
 * continues so the user sees as many errors as possible in one run.</li>
 * </ul>
 */
public class Scanner {

    private final String source;
    private final List<Token> tokens = new ArrayList<>();

    /** Start of the lexeme currently being scanned. */
    private int start = 0;

    /** The character currently being looked at. */
    private int current = 0;

    /** Current line number, used for error messages. */
    private int line = 1;

    /** Reserved words and their token types. */
    private static final Map<String, TokenType> keywords;

    static {
        keywords = new HashMap<>();
        keywords.put("and", AND);
        keywords.put("class", CLASS);
        keywords.put("else", ELSE);
        keywords.put("false", FALSE);
        keywords.put("for", FOR);
        keywords.put("fun", FUN);
        keywords.put("if", IF);
        keywords.put("nil", NIL);
        keywords.put("or", OR);
        keywords.put("print", PRINT);
        keywords.put("return", RETURN);
        keywords.put("super", SUPER);
        keywords.put("this", THIS);
        keywords.put("true", TRUE);
        keywords.put("var", VAR);
        keywords.put("while", WHILE);
    }

    /**
     * Creates a scanner for the given source code.
     *
     * @param source the full text to scan
     */
    public Scanner(String source) {
        this.source = source;
    }

    /**
     * Scans the whole source and returns its tokens, ending with an EOF token.
     *
     * @return the list of tokens
     */
    public List<Token> scanTokens() {
        while (!isAtEnd()) {
            // We are at the beginning of the next lexeme.
            start = current;
            scanToken();
        }

        tokens.add(new Token(EOF, "", null, line));
        return tokens;
    }

    /**
     * Scans a single token starting at the current character.
     */
    private void scanToken() {
        char c = advance();

        switch (c) {
            // Single-character tokens.
            case '(':
                addToken(LEFT_PAREN);
                break;
            case ')':
                addToken(RIGHT_PAREN);
                break;
            case '{':
                addToken(LEFT_BRACE);
                break;
            case '}':
                addToken(RIGHT_BRACE);
                break;
            case ',':
                addToken(COMMA);
                break;
            case '.':
                addToken(DOT);
                break;
            case '-':
                addToken(MINUS);
                break;
            case '+':
                addToken(PLUS);
                break;
            case ';':
                addToken(SEMICOLON);
                break;
            case '*':
                addToken(STAR);
                break;

            // One or two character tokens.
            case '!':
                addToken(match('=') ? BANG_EQUAL : BANG);
                break;
            case '=':
                addToken(match('=') ? EQUAL_EQUAL : EQUAL);
                break;
            case '<':
                addToken(match('=') ? LESS_EQUAL : LESS);
                break;
            case '>':
                addToken(match('=') ? GREATER_EQUAL : GREATER);
                break;

            // Slash is either division or the start of a comment.
            case '/':
                if (match('/')) {
                    // A comment goes until the end of the line.
                    while (peek() != '\n' && !isAtEnd()) {
                        advance();
                    }
                } else if (match('*')) {
                    while (!(peek() == '*' && peekNext() == '/') && !isAtEnd()) {
                        if (peek() == '\n')
                            line++;
                        advance();
                    }
                    if (isAtEnd()) {
                        Lox.error(line, "Unterminated block comment.");
                    } else {
                        advance(); // *
                        advance(); // /
                    }
                } else {
                    addToken(SLASH);
                }
                break;

            // Ignore whitespace.
            case ' ':
            case '\r':
            case '\t':
                break;

            case '\n':
                line++;
                break;

            case '"':
                string();
                break;

            default:
                if (isDigit(c)) {
                    number();
                } else if (isAlpha(c)) {
                    identifier();
                } else {
                    Lox.error(line, "Unexpected character.");
                }
                break;
        }
    }

    /**
     * Consumes the current character and returns it.
     *
     * @return the character that was consumed
     */
    private char advance() {
        return source.charAt(current++);
    }

    /**
     * Consumes the current character only if it equals {@code expected}.
     *
     * @param expected the character we hope to see
     * @return true if it matched (and was consumed)
     */
    private boolean match(char expected) {
        if (isAtEnd()) {
            return false;
        }
        if (source.charAt(current) != expected) {
            return false;
        }

        current++;
        return true;
    }

    /**
     * Lookahead: returns the current character without consuming it.
     *
     * @return the current character, or '\0' at the end of the source
     */
    private char peek() {
        if (isAtEnd()) {
            return '\0';
        }
        return source.charAt(current);
    }

    /**
     * Lookahead: returns the character after the current one without consuming
     * anything.
     *
     * @return the next character, or '\0' if there is none
     */
    private char peekNext() {
        if (current + 1 >= source.length()) {
            return '\0';
        }
        return source.charAt(current + 1);
    }

    /**
     * Scans a string literal. Called after the opening quote is consumed.
     * Strings may span multiple lines.
     */
    private void string() {
        while (peek() != '"' && !isAtEnd()) {
            if (peek() == '\n') {
                line++;
            }
            advance();
        }

        if (isAtEnd()) {
            Lox.error(line, "Unterminated string.");
            return;
        }

        // The closing quote.
        advance();

        // Trim the surrounding quotes.
        String value = source.substring(start + 1, current - 1);
        addToken(STRING, value);
    }

    /**
     * Scans a number literal, with an optional fractional part. Called after the
     * first digit is consumed.
     */
    private void number() {
        while (isDigit(peek())) {
            advance();
        }

        // Look for a fractional part.
        if (peek() == '.' && isDigit(peekNext())) {
            // Consume the ".".
            advance();

            while (isDigit(peek())) {
                advance();
            }
        }

        addToken(NUMBER, Double.parseDouble(source.substring(start, current)));
    }

    /**
     * Scans an identifier or keyword. Called after the first letter is consumed.
     * Uses maximal munch: it reads the whole word, then checks the keyword table.
     */
    private void identifier() {
        while (isAlphaNumeric(peek())) {
            advance();
        }

        String text = source.substring(start, current);
        TokenType type = keywords.get(text);
        if (type == null) {
            type = IDENTIFIER;
        }
        addToken(type);
    }

    /**
     * Checks whether a character is a digit (0-9).
     *
     * @param c the character to test
     * @return true if it is a digit
     */
    private boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    /**
     * Checks whether a character is a letter or underscore.
     *
     * @param c the character to test
     * @return true if it can start an identifier
     */
    private boolean isAlpha(char c) {
        return (c >= 'a' && c <= 'z')
                || (c >= 'A' && c <= 'Z')
                || c == '_';
    }

    /**
     * Checks whether a character is a letter, underscore or digit.
     *
     * @param c the character to test
     * @return true if it can appear inside an identifier
     */
    private boolean isAlphaNumeric(char c) {
        return isAlpha(c) || isDigit(c);
    }

    /**
     * Adds a token that has no literal value.
     *
     * @param type the token type
     */
    private void addToken(TokenType type) {
        addToken(type, null);
    }

    /**
     * Adds a token using the text from {@code start} to {@code current}.
     *
     * @param type    the token type
     * @param literal the runtime value (number or string), or null
     */
    private void addToken(TokenType type, Object literal) {
        String text = source.substring(start, current);
        tokens.add(new Token(type, text, literal, line));
    }

    /**
     * Checks whether we have consumed all characters.
     *
     * @return true if there is nothing left to scan
     */
    private boolean isAtEnd() {
        return current >= source.length();
    }
}