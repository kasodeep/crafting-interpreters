package lox;

import java.util.HashMap;
import java.util.Map;

/**
 * An object created by calling a class.
 *
 * <p>
 * Fields belong to the instance and are created on first assignment. Methods
 * belong to the class and are shared by all its instances.
 */
public class LoxInstance {
    private final LoxClass klass;
    private final Map<String, Object> fields = new HashMap<>();

    LoxInstance(LoxClass klass) {
        this.klass = klass;
    }

    /**
     * Reads a property. A field takes priority over a method with the same name.
     *
     * @return the field's value, or the method bound to this instance
     * @throws RuntimeError if there is neither
     */
    Object get(Token name) {
        if (fields.containsKey(name.lexeme)) {
            return fields.get(name.lexeme);
        }

        LoxFunction method = klass.findMethod(name.lexeme);
        if (method != null)
            return method.bind(this);

        throw new RuntimeError(name, "Undefined property '" + name.lexeme + "'.");
    }

    /** Creates or overwrites a field. */
    void set(Token name, Object value) {
        fields.put(name.lexeme, value);
    }

    @Override
    public String toString() {
        return klass.name + " instance";
    }
}