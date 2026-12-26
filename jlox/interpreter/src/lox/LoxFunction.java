package lox;

import java.util.List;

/**
 * Runtime representation of a function declared in Lox.
 *
 * <p>
 * A function is a closure: it holds on to the environment in which it was
 * declared, so its body can still use those variables after the enclosing scope
 * has finished executing.
 */
public class LoxFunction implements LoxCallable {

    /** The syntax tree of the function: its name, parameters and body. */
    private final Stmt.Function declaration;

    /** The environment that was active when the function was declared. */
    private final Environment closure;

    /**
     * @param declaration the parsed function declaration
     * @param closure     the environment to close over
     */
    LoxFunction(Stmt.Function declaration, Environment closure) {
        this.declaration = declaration;
        this.closure = closure;
    }

    /**
     * Runs the body in a new environment, enclosed by the closure, with each
     * parameter bound to its argument. Every call gets its own environment, which
     * makes recursion work.
     *
     * @return the value of the {@code return} statement that ended the call, or
     *         {@code null} if the body finished without one
     */
    @Override
    public Object call(Interpreter interpreter, List<Object> arguments) {
        Environment environment = new Environment(closure);
        for (int i = 0; i < declaration.params.size(); i++) {
            environment.define(declaration.params.get(i).lexeme, arguments.get(i));
        }

        try {
            interpreter.executeBlock(declaration.body, environment);
        } catch (Return returnValue) {
            return returnValue.value;
        }

        return null;
    }

    @Override
    public int arity() {
        return declaration.params.size();
    }

    @Override
    public String toString() {
        return "<fn " + declaration.name.lexeme + ">";
    }
}