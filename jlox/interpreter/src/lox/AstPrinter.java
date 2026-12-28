package lox;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws each statement of a program as a tree, for debugging the parser.
 *
 * <p>
 * The tree reflects what the parser produced, so a {@code for} loop appears as
 * its desugared {@code while} form.
 */
public class AstPrinter implements Expr.Visitor<AstPrinter.Node>, Stmt.Visitor<AstPrinter.Node> {

    /** A drawable node: a label and its children, left to right. */
    record Node(String label, List<Node> children) {
    }

    /**
     * Prints one tree per top-level statement, in source order.
     *
     * @param statements the parsed program
     */
    void print(List<Stmt> statements) {
        for (int i = 0; i < statements.size(); i++) {
            Node root = build(statements.get(i));
            System.out.println("[" + i + "] " + root.label());
            draw(root, "");
        }
    }

    /** Recursively prints the children of a node, indented by {@code prefix}. */
    private void draw(Node node, String prefix) {
        for (int i = 0; i < node.children().size(); i++) {
            boolean last = i == node.children().size() - 1;
            Node child = node.children().get(i);
            System.out.println(prefix + (last ? "└── " : "├── ") + child.label());
            draw(child, prefix + (last ? "    " : "│   "));
        }
    }

    /** Converts a statement to a drawable node. */
    private Node build(Stmt stmt) {
        // parse() leaves null where a declaration failed.
        return stmt == null ? node("<syntax error>") : stmt.accept(this);
    }

    /** Converts an expression to a drawable node. */
    private Node build(Expr expr) {
        return expr.accept(this);
    }

    /** Creates a node with a fixed set of children. */
    private static Node node(String label, Node... children) {
        return new Node(label, List.of(children));
    }

    /** Creates a node whose children are a list of statements. */
    private Node statementsNode(String label, List<Stmt> statements) {
        List<Node> children = new ArrayList<>();
        for (Stmt inner : statements) {
            children.add(build(inner));
        }
        return new Node(label, children);
    }

    // ------------------------------------------------------------------
    // Statements
    // ------------------------------------------------------------------

    @Override
    public Node visitVarStmt(Stmt.Var stmt) {
        String label = "Var " + stmt.name.lexeme;
        return stmt.initializer == null ? node(label) : node(label, build(stmt.initializer));
    }

    /** A class node has one Function child per method. */
    @Override
    public Node visitClassStmt(Stmt.Class stmt) {
        List<Node> methods = new ArrayList<>();
        for (Stmt.Function method : stmt.methods) {
            methods.add(build(method));
        }
        return new Node("Class " + stmt.name.lexeme, methods);
    }

    @Override
    public Node visitFunctionStmt(Stmt.Function stmt) {
        List<String> params = new ArrayList<>();
        for (Token param : stmt.params) {
            params.add(param.lexeme);
        }
        String label = "Function " + stmt.name.lexeme + "(" + String.join(", ", params) + ")";
        return statementsNode(label, stmt.body);
    }

    @Override
    public Node visitExpressionStmt(Stmt.Expression stmt) {
        return node("Expression", build(stmt.expression));
    }

    @Override
    public Node visitPrintStmt(Stmt.Print stmt) {
        return node("Print", build(stmt.expression));
    }

    @Override
    public Node visitReturnStmt(Stmt.Return stmt) {
        return stmt.value == null ? node("Return") : node("Return", build(stmt.value));
    }

    @Override
    public Node visitBlockStmt(Stmt.Block stmt) {
        return statementsNode("Block", stmt.statements);
    }

    @Override
    public Node visitIfStmt(Stmt.If stmt) {
        List<Node> children = new ArrayList<>();
        children.add(node("Condition", build(stmt.condition)));
        children.add(node("Then", build(stmt.thenBranch)));
        if (stmt.elseBranch != null) {
            children.add(node("Else", build(stmt.elseBranch)));
        }
        return new Node("If", children);
    }

    @Override
    public Node visitWhileStmt(Stmt.While stmt) {
        return node("While",
                node("Condition", build(stmt.condition)),
                node("Body", build(stmt.body)));
    }

    // ------------------------------------------------------------------
    // Expressions
    // ------------------------------------------------------------------

    @Override
    public Node visitAssignExpr(Expr.Assign expr) {
        return node("Assign " + expr.name.lexeme, build(expr.value));
    }

    @Override
    public Node visitLogicalExpr(Expr.Logical expr) {
        return node("Logical " + expr.operator.lexeme, build(expr.left), build(expr.right));
    }

    @Override
    public Node visitBinaryExpr(Expr.Binary expr) {
        return node("Binary " + expr.operator.lexeme, build(expr.left), build(expr.right));
    }

    @Override
    public Node visitUnaryExpr(Expr.Unary expr) {
        return node("Unary " + expr.operator.lexeme, build(expr.right));
    }

    @Override
    public Node visitCallExpr(Expr.Call expr) {
        List<Node> children = new ArrayList<>();
        children.add(node("Callee", build(expr.callee)));
        for (Expr argument : expr.arguments) {
            children.add(node("Argument", build(argument)));
        }
        return new Node("Call", children);
    }

    /** Property read: the object is a child, the name is part of the label. */
    @Override
    public Node visitGetExpr(Expr.Get expr) {
        return node("Get " + expr.name.lexeme, build(expr.object));
    }

    /** Property write: children are the target object, then the value. */
    @Override
    public Node visitSetExpr(Expr.Set expr) {
        return node("Set " + expr.name.lexeme,
                node("Object", build(expr.object)),
                node("Value", build(expr.value)));
    }

    @Override
    public Node visitThisExpr(Expr.This expr) {
        return node("This");
    }

    @Override
    public Node visitGroupingExpr(Expr.Grouping expr) {
        return node("Grouping", build(expr.expression));
    }

    @Override
    public Node visitVariableExpr(Expr.Variable expr) {
        return node("Variable " + expr.name.lexeme);
    }

    @Override
    public Node visitLiteralExpr(Expr.Literal expr) {
        Object v = expr.value;
        String text = v == null ? "nil" : v instanceof String ? "\"" + v + "\"" : v.toString();
        return node("Literal " + text);
    }
}