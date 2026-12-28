package lox;

import java.util.List;

/**
 * Runtime representation of a function or method declared in Lox.
 *
 * <p>
 * A function is a closure: it holds on to the environment in which it was
 * declared, so its body can still use those variables after the enclosing scope
 * has finished executing.
 *
 * <p>
 * A method is a function stored on a class. Before it can run it must be
 * {@linkplain #bind bound} to an instance, which gives it a value for
 * {@code this}.
 */
public class LoxFunction implements LoxCallable {

    /** The syntax tree of the function: its name, parameters and body. */
    private final Stmt.Function declaration;

    /** The environment that was active when the function was declared. */
    private final Environment closure;

    /** True for a class's {@code init} method, which always returns this. */
    private final boolean isInitializer;

    /**
     * @param declaration   the parsed function declaration
     * @param closure       the environment to close over
     * @param isInitializer whether this is a class's {@code init} method
     */
    LoxFunction(Stmt.Function declaration, Environment closure, boolean isInitializer) {
        this.declaration = declaration;
        this.closure = closure;
        this.isInitializer = isInitializer;
    }

    /**
     * Runs the body in a new environment, enclosed by the closure, with each
     * parameter bound to its argument. Every call gets its own environment, which
     * makes recursion work.
     *
     * @return the instance if this is an initializer; otherwise the value of the
     *         {@code return} statement that ended the call, or {@code null} if
     *         the body finished without one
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
            // A bare "return;" inside init still yields the instance.
            if (isInitializer)
                return closure.getAt(0, "this");
            return returnValue.value;
        }

        if (isInitializer)
            return closure.getAt(0, "this");
        return null;
    }

    /**
     * Creates a copy of this method whose closure has one extra scope holding
     * {@code this}. The resolver creates a matching scope for each class, so the
     * two stay in step.
     *
     * @param instance the object the method was accessed on
     */
    LoxFunction bind(LoxInstance instance) {
        Environment environment = new Environment(closure);
        environment.define("this", instance);
        return new LoxFunction(declaration, environment, isInitializer);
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