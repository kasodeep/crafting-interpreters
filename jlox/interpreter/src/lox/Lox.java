package lox;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * Entry point of the Lox interpreter.
 * Runs a script file, or an interactive prompt (REPL) if no file is given.
 */
public class Lox {

    private static final Interpreter interpreter = new Interpreter();

    /** Set when any error is reported, so we don't run broken code. */
    static boolean hadError = false;

    static boolean hadRuntimeError = false;

    /**
     * Starts the interpreter.
     *
     * @param args zero arguments for the prompt, or one script path
     * @throws IOException if reading input fails
     */
    public static void main(String[] args) throws IOException {
        if (args.length > 1) {
            System.out.println("Usage: jlox [script]");
            System.exit(64);
        } else if (args.length == 1) {
            runFile(args[0]);
        } else {
            runPrompt();
        }
    }

    /**
     * Reads a file and runs it. Exits with code 65 if there was an error.
     *
     * @param path path to the script
     * @throws IOException if the file cannot be read
     */
    private static void runFile(String path) throws IOException {
        byte[] bytes = Files.readAllBytes(Paths.get(path));
        run(new String(bytes, Charset.defaultCharset()));

        if (hadError) {
            System.exit(65);
        }

        if (hadRuntimeError)
            System.exit(70);
    }

    /**
     * Runs an interactive prompt, executing one line at a time until the user
     * ends input (Ctrl+D).
     *
     * @throws IOException if reading input fails
     */
    private static void runPrompt() throws IOException {
        InputStreamReader input = new InputStreamReader(System.in);
        BufferedReader reader = new BufferedReader(input);

        for (;;) {
            System.out.print("> ");

            String line = reader.readLine();
            if (line == null) {
                break;
            }

            run(line);
            // A mistake in one line should not stop the whole session.
            hadError = false;
        }
    }

    /**
     * Scans the source and parses it to print the AST.
     *
     * @param source the code to run
     */
    private static void run(String source) {
        Scanner scanner = new Scanner(source);
        List<Token> tokens = scanner.scanTokens();

        Parser parser = new Parser(tokens);
        List<Stmt> statements = parser.parse();

        // Stop if there was a syntax error.
        if (hadError)
            return;

        Resolver resolver = new Resolver(interpreter);
        resolver.resolve(statements);

        // Stop if there was a resolution error.
        if (hadError)
            return;

        interpreter.interpret(statements);
    }

    /**
     * Reports an error at a given line.
     *
     * @param line    the line number
     * @param message what went wrong
     */
    static void error(int line, String message) {
        report(line, "", message);
    }

    /**
     * Prints an error message and remembers that an error happened.
     *
     * @param line    the line number
     * @param where   extra location info, may be empty
     * @param message what went wrong
     */
    private static void report(int line, String where, String message) {
        System.err.println("[line " + line + "] Error" + where + ": " + message);
        hadError = true;
    }

    /**
     * Reports an error for a token, with the given message.
     *
     * @param line    the line number
     * @param message what went wrong
     */
    static void error(Token token, String message) {
        if (token.type == TokenType.EOF) {
            report(token.line, " at end", message);
        } else {
            report(token.line, " at '" + token.lexeme + "'", message);
        }
    }

    /**
     * Reports and prints the runtime error.
     * 
     * @param error
     */
    static void runtimeError(RuntimeError error) {
        System.err.println(error.getMessage() +
                "\n[line " + error.token.line + "]");
        hadRuntimeError = true;
    }
}