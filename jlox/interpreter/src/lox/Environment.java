package lox;

import java.util.HashMap;
import java.util.Map;

/**
 * Variable bindings for one lexical scope.
 *
 * <p>
 * Scopes form a chain through {@link #enclosing}, ending at the global scope.
 * {@link #get} and {@link #assign} search outwards by name, and are used for
 * globals. {@link #getAt} and {@link #assignAt} jump straight to the scope that
 * {@link Resolver} picked, and are used for locals. Definition only ever
 * touches the current scope.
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

    // ------------------------------------------------------------------
    // Definition
    // ------------------------------------------------------------------

    /** Binds a name in this scope. Redefining an existing name is allowed. */
    void define(String name, Object value) {
        values.put(name, value);
    }

    // ------------------------------------------------------------------
    // Resolved access (locals)
    // ------------------------------------------------------------------

    /** Returns the scope {@code distance} links outwards; 0 is this one. */
    Environment ancestor(int distance) {
        Environment environment = this;
        for (int i = 0; i < distance; i++) {
            environment = environment.enclosing;
        }

        return environment;
    }

    /** Reads a name from the scope {@code distance} links outwards. */
    Object getAt(int distance, String name) {
        return ancestor(distance).values.get(name);
    }

    /** Writes a name in the scope {@code distance} links outwards. */
    void assignAt(int distance, Token name, Object value) {
        ancestor(distance).values.put(name.lexeme, value);
    }

    // ------------------------------------------------------------------
    // Access by name (globals)
    // ------------------------------------------------------------------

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