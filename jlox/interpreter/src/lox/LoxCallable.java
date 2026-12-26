package lox;

import java.util.List;

/**
 * A value that can be called with {@code ()}, such as a user-defined function
 * or
 * a native function.
 */
public interface LoxCallable {

    /**
     * Returns the number of arguments this callable expects. The interpreter
     * checks it before calling {@link #call}.
     *
     * @return the number of parameters
     */
    int arity();

    /**
     * Invokes this callable.
     *
     * @param interpreter the interpreter making the call
     * @param arguments   the evaluated arguments, in source order; their count
     *                    equals {@link #arity()}
     * @return the result of the call, or {@code null} for Lox {@code nil}
     */
    Object call(Interpreter interpreter, List<Object> arguments);
}