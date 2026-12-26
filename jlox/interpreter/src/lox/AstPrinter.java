package lox;

import java.util.ArrayList;
import java.util.List;

/** Draws each statement of a program as a tree. */
public class AstPrinter implements Expr.Visitor<AstPrinter.Node>, Stmt.Visitor<AstPrinter.Node> {

    /** A drawable node: a label and its children, left to right. */
    record Node(String label, List<Node> children) {
    }

    /** Prints the statements in execution order. */
    void print(List<Stmt> statements) {
        for (int i = 0; i < statements.size(); i++) {
            Node root = build(statements.get(i));
            System.out.println("[" + i + "] " + root.label());
            draw(root, "");
        }
    }

    private void draw(Node node, String prefix) {
        for (int i = 0; i < node.children().size(); i++) {
            boolean last = i == node.children().size() - 1;
            Node child = node.children().get(i);
            System.out.println(prefix + (last ? "└── " : "├── ") + child.label());
            draw(child, prefix + (last ? "    " : "│   "));
        }
    }

    private Node build(Stmt stmt) {
        // parse() leaves null where a declaration failed.
        return stmt == null ? node("<syntax error>") : stmt.accept(this);
    }

    private Node build(Expr expr) {
        return expr.accept(this);
    }

    private static Node node(String label, Node... children) {
        return new Node(label, List.of(children));
    }

    // Statements

    @Override
    public Node visitVarStmt(Stmt.Var stmt) {
        String label = "Var " + stmt.name.lexeme;
        return stmt.initializer == null ? node(label) : node(label, build(stmt.initializer));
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
    public Node visitBlockStmt(Stmt.Block stmt) {
        List<Node> children = new ArrayList<>();
        for (Stmt inner : stmt.statements) {
            children.add(build(inner));
        }
        return new Node("Block", children);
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

    @Override
    public Node visitLogicalExpr(Expr.Logical expr) {
        return node("Logical " + expr.operator.lexeme, build(expr.left), build(expr.right));
    }

    // Expressions

    @Override
    public Node visitAssignExpr(Expr.Assign expr) {
        return node("Assign " + expr.name.lexeme, build(expr.value));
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