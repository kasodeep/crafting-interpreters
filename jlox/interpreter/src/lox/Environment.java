package lox;

import java.util.HashMap;
import java.util.Map;

/**
 * Variable bindings for one lexical scope.
 *
 * <p>
 * Scopes form a chain through {@link #enclosing}, ending at the global scope.
 * Lookup and assignment search from the innermost scope outwards, which gives
 * shadowing. Definition only ever touches the current scope.
 */
public class Environment {

    /** The surrounding scope, or {@code null} for the global scope. */
    final Environment enclosing;

    private final Map<String, Object> values = new HashMap<>();

    /** Creates the global scope. */
    Environment() {
        enclosing = null;
    }

    /** Creates a scope nested inside {@code enclosing}. */
    Environment(Environment enclosing) {
        this.enclosing = enclosing;
    }

    /** Binds a name in this scope. Redefining an existing name is allowed. */
    void define(String name, Object value) {
        values.put(name, value);
    }

    /**
     * Returns the value of the nearest binding. A stored {@code null} is Lox
     * {@code nil}, hence {@code containsKey} rather than a null check.
     *
     * @throws RuntimeError if no scope in the chain defines the name
     */
    Object get(Token name) {
        if (values.containsKey(name.lexeme)) {
            return values.get(name.lexeme);
        }

        if (enclosing != null) {
            return enclosing.get(name);
        }

        throw undefined(name);
    }

    /**
     * Updates the nearest existing binding. Never creates a new one.
     *
     * @throws RuntimeError if no scope in the chain defines the name
     */
    void assign(Token name, Object value) {
        if (values.containsKey(name.lexeme)) {
            values.put(name.lexeme, value);
            return;
        }

        if (enclosing != null) {
            enclosing.assign(name, value);
            return;
        }

        throw undefined(name);
    }

    private RuntimeError undefined(Token name) {
        return new RuntimeError(name, "Undefined variable '" + name.lexeme + "'.");
    }
}