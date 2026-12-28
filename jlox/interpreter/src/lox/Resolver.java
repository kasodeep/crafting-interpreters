package lox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Stack;

/**
 * Static scope resolution, run once after parsing and before interpreting.
 *
 * <p>
 * <b>Static scope:</b> a variable use refers to the preceding declaration with
 * the same name in the innermost scope that encloses the use. The program text
 * alone decides this, not the order in which code runs.
 *
 * <pre>
 * var a = "global";
 * {
 *   fun showA() {
 *     print a;
 *   }
 *
 *   showA();          // global
 *   var a = "block";
 *   showA();          // must still be global
 * }
 * </pre>
 *
 * <p>
 * Looking names up only at runtime gets the second call wrong: by then the
 * block's {@code a} exists, and it is found first. So this pass visits the
 * whole syntax tree, works out which declaration each use refers to, and tells
 * the interpreter how many scopes to hop to reach it.
 *
 * <p>
 * This is <b>semantic analysis</b>. A parser (syntactic analysis) only checks
 * that a program is grammatical; semantic analysis starts working out what its
 * pieces mean.
 *
 * <p>
 * Only these nodes matter for resolution. All others just visit their children.
 * <ul>
 * <li>A block introduces a new scope for its statements.</li>
 * <li>A function declaration introduces a new scope for its parameters and
 * body.</li>
 * <li>A variable declaration adds a name to the current scope.</li>
 * <li>A class declaration adds its name to the current scope, and wraps its
 * methods in a scope that holds {@code this}.</li>
 * <li>Variable, assignment and {@code this} expressions have their names
 * resolved.</li>
 * </ul>
 *
 * <p>
 * Globals are not tracked. A name found in no local scope is left unresolved,
 * and the interpreter looks it up by name in the global scope at runtime.
 *
 * <p>
 * A local name (variable, parameter or function) that is never read is an
 * error. Assigning to it does not count as a read.
 */
public class Resolver implements Expr.Visitor<Void>, Stmt.Visitor<Void> {

    /** What kind of body is being resolved, used to reject stray returns. */
    private enum FunctionType {
        NONE,
        FUNCTION,
        METHOD,
        INITIALIZER
    }

    /** Whether we are inside a class, used to reject stray {@code this}. */
    private enum ClassType {
        NONE,
        CLASS
    }

    /** What the resolver knows about one local name. */
    private static class Variable {
        final Token name;
        boolean defined = false;
        boolean used = false;

        Variable(Token name) {
            this.name = name;
        }
    }

    private final Interpreter interpreter;

    /** Local scopes, innermost on top. */
    private final Stack<Map<String, Variable>> scopes = new Stack<>();

    private FunctionType currentFunction = FunctionType.NONE;

    private ClassType currentClass = ClassType.NONE;

    Resolver(Interpreter interpreter) {
        this.interpreter = interpreter;
    }

    // ------------------------------------------------------------------
    // Entry points
    // ------------------------------------------------------------------

    /** Resolves a list of statements in order. */
    void resolve(List<Stmt> statements) {
        for (Stmt statement : statements) {
            resolve(statement);
        }
    }

    private void resolve(Stmt stmt) {
        stmt.accept(this);
    }

    private void resolve(Expr expr) {
        expr.accept(this);
    }

    // ------------------------------------------------------------------
    // Nodes that create scopes or declare names
    // ------------------------------------------------------------------

    /** Resolves the block's statements in a new scope. */
    @Override
    public Void visitBlockStmt(Stmt.Block stmt) {
        beginScope();
        resolve(stmt.statements);
        endScope();
        return null;
    }

    /**
     * Declares, resolves the initializer, then defines. The gap between the two
     * steps is what catches {@code var a = a;} in a local scope.
     */
    @Override
    public Void visitVarStmt(Stmt.Var stmt) {
        declare(stmt.name);
        if (stmt.initializer != null) {
            resolve(stmt.initializer);
        }
        define(stmt.name);
        return null;
    }

    /**
     * Defines the name before resolving the body, so the function can call
     * itself.
     */
    @Override
    public Void visitFunctionStmt(Stmt.Function stmt) {
        declare(stmt.name);
        define(stmt.name);

        resolveFunction(stmt, FunctionType.FUNCTION);
        return null;
    }

    // ------------------------------------------------------------------
    // Nodes that use names
    // ------------------------------------------------------------------

    /** Rejects reads inside the name's own initializer, then resolves. */
    @Override
    public Void visitVariableExpr(Expr.Variable expr) {
        if (!scopes.isEmpty()) {
            Variable variable = scopes.peek().get(expr.name.lexeme);
            if (variable != null && !variable.defined) {
                Lox.error(expr.name,
                        "Can't read local variable in its own initializer.");
            }
        }

        resolveLocal(expr, expr.name, true);
        return null;
    }

    /** Resolves the assigned value first, then the target name. */
    @Override
    public Void visitAssignExpr(Expr.Assign expr) {
        resolve(expr.value);
        resolveLocal(expr, expr.name, false);
        return null;
    }

    /**
     * Defines the class name, then resolves each method inside a scope that holds
     * {@code this}. That scope mirrors the environment created by
     * {@code LoxFunction.bind} at runtime.
     */
    @Override
    public Void visitClassStmt(Stmt.Class stmt) {
        ClassType enclosingClass = currentClass;
        currentClass = ClassType.CLASS;
        declare(stmt.name);
        define(stmt.name);

        beginScope();
        // "this" is implicit, so mark it ready and used: it must never be
        // reported as an unused variable.
        Variable thisVariable = new Variable(stmt.name);
        thisVariable.defined = true;
        thisVariable.used = true;
        scopes.peek().put("this", thisVariable);

        for (Stmt.Function method : stmt.methods) {
            FunctionType declaration = FunctionType.METHOD;
            if (method.name.lexeme.equals("init")) {
                declaration = FunctionType.INITIALIZER;
            }

            resolveFunction(method, declaration);
        }

        endScope();
        currentClass = enclosingClass;
        return null;
    }

    // ------------------------------------------------------------------
    // Other statements: visit every child
    // ------------------------------------------------------------------

    @Override
    public Void visitExpressionStmt(Stmt.Expression stmt) {
        resolve(stmt.expression);
        return null;
    }

    /** Resolves both branches, since either one might run. */
    @Override
    public Void visitIfStmt(Stmt.If stmt) {
        resolve(stmt.condition);
        resolve(stmt.thenBranch);
        if (stmt.elseBranch != null)
            resolve(stmt.elseBranch);
        return null;
    }

    @Override
    public Void visitPrintStmt(Stmt.Print stmt) {
        resolve(stmt.expression);
        return null;
    }

    /**
     * Also reports a {@code return} outside any function, and a {@code return}
     * with a value inside an initializer. A bare {@code return;} is allowed
     * there.
     */
    @Override
    public Void visitReturnStmt(Stmt.Return stmt) {
        if (currentFunction == FunctionType.NONE) {
            Lox.error(stmt.keyword, "Can't return from top-level code.");
        }

        if (stmt.value != null) {
            if (currentFunction == FunctionType.INITIALIZER) {
                Lox.error(stmt.keyword,
                        "Can't return a value from an initializer.");
            }
            resolve(stmt.value);
        }

        return null;
    }

    /** Resolves the body once, however often it runs. */
    @Override
    public Void visitWhileStmt(Stmt.While stmt) {
        resolve(stmt.condition);
        resolve(stmt.body);
        return null;
    }

    // ------------------------------------------------------------------
    // Other expressions: visit every child
    // ------------------------------------------------------------------

    @Override
    public Void visitBinaryExpr(Expr.Binary expr) {
        resolve(expr.left);
        resolve(expr.right);
        return null;
    }

    @Override
    public Void visitCallExpr(Expr.Call expr) {
        resolve(expr.callee);

        for (Expr argument : expr.arguments) {
            resolve(argument);
        }

        return null;
    }

    /** Only the object is resolved; properties are looked up at runtime. */
    @Override
    public Void visitGetExpr(Expr.Get expr) {
        resolve(expr.object);
        return null;
    }

    /** Resolves the value and the object, but not the property name. */
    @Override
    public Void visitSetExpr(Expr.Set expr) {
        resolve(expr.value);
        resolve(expr.object);
        return null;
    }

    /** Resolves {@code this} like any other local variable. */
    @Override
    public Void visitThisExpr(Expr.This expr) {
        if (currentClass == ClassType.NONE) {
            Lox.error(expr.keyword,
                    "Can't use 'this' outside of a class.");
            return null;
        }

        resolveLocal(expr, expr.keyword, true);
        return null;
    }

    @Override
    public Void visitGroupingExpr(Expr.Grouping expr) {
        resolve(expr.expression);
        return null;
    }

    /** A literal mentions no names. */
    @Override
    public Void visitLiteralExpr(Expr.Literal expr) {
        return null;
    }

    /** Resolves both sides, ignoring short-circuiting. */
    @Override
    public Void visitLogicalExpr(Expr.Logical expr) {
        resolve(expr.left);
        resolve(expr.right);
        return null;
    }

    @Override
    public Void visitUnaryExpr(Expr.Unary expr) {
        resolve(expr.right);
        return null;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private void beginScope() {
        scopes.push(new LinkedHashMap<>());
    }

    /** Closes the scope, reporting names that were never read. */
    private void endScope() {
        for (Variable variable : scopes.pop().values()) {
            if (!variable.used) {
                Lox.error(variable.name, "Local variable is never used.");
            }
        }
    }

    /** Adds the name to the current local scope, marked not ready. */
    private void declare(Token name) {
        if (scopes.isEmpty())
            return;

        Map<String, Variable> scope = scopes.peek();

        if (scope.containsKey(name.lexeme)) {
            Lox.error(name, "Already a variable with this name in this scope.");
        }
        scope.put(name.lexeme, new Variable(name));
    }

    /** Marks the name as ready to use. */
    private void define(Token name) {
        if (scopes.isEmpty())
            return;
        scopes.peek().get(name.lexeme).defined = true;
    }

    /**
     * Searches from the innermost scope outwards. On a match, records the
     * number of scopes between the use and the declaration (0 = same scope).
     * A read also marks the variable as used.
     */
    private void resolveLocal(Expr expr, Token name, boolean isRead) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            Variable variable = scopes.get(i).get(name.lexeme);
            if (variable != null) {
                if (isRead)
                    variable.used = true;
                interpreter.resolve(expr, scopes.size() - 1 - i);
                return;
            }
        }
    }

    /** Resolves parameters and body together in one new scope. */
    private void resolveFunction(Stmt.Function function, FunctionType type) {
        FunctionType enclosingFunction = currentFunction;
        currentFunction = type;

        beginScope();
        for (Token param : function.params) {
            declare(param);
            define(param);
        }
        resolve(function.body);
        endScope();
        currentFunction = enclosingFunction;
    }
}