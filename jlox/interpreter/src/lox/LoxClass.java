package lox;

import java.util.List;
import java.util.Map;

/**
 * Runtime representation of a class. A class is callable: calling it creates an
 * instance, so {@code Cake()} needs no {@code new} keyword.
 */
public class LoxClass implements LoxCallable {
    final String name;
    private final Map<String, LoxFunction> methods;

    LoxClass(String name, Map<String, LoxFunction> methods) {
        this.name = name;
        this.methods = methods;
    }

    /**
     * Creates an instance and, if the class has an {@code init} method, runs it
     * on the new instance with the call's arguments.
     */
    @Override
    public Object call(Interpreter interpreter, List<Object> arguments) {
        LoxInstance instance = new LoxInstance(this);

        LoxFunction initializer = findMethod("init");
        if (initializer != null) {
            initializer.bind(instance).call(interpreter, arguments);
        }

        return instance;
    }

    /** A class takes as many arguments as its {@code init} method. */
    @Override
    public int arity() {
        LoxFunction initializer = findMethod("init");
        if (initializer == null)
            return 0;

        return initializer.arity();
    }

    /** @return the unbound method with this name, or {@code null} */
    LoxFunction findMethod(String name) {
        return methods.get(name);
    }

    @Override
    public String toString() {
        return name;
    }
}