package lox;

/**
 * A Visitor that turns an Expr tree into a Lisp-style string:
 * (1 + 2) * -3 -> (* (group (+ 1 2)) (- 3))
 */
public class AstPrinter implements Expr.Visitor<String> {

    /** Entry point; starts the double dispatch. */
    String print(Expr expr) {
        return expr.accept(this);
    }

    @Override
    public String visitBinaryExpr(Expr.Binary expr) {
        return parenthesize(expr.operator.lexeme, expr.left, expr.right);
    }

    @Override
    public String visitGroupingExpr(Expr.Grouping expr) {
        return parenthesize("group", expr.expression);
    }

    @Override
    public String visitLiteralExpr(Expr.Literal expr) {
        return expr.value == null ? "nil" : expr.value.toString();
    }

    @Override
    public String visitUnaryExpr(Expr.Unary expr) {
        return parenthesize(expr.operator.lexeme, expr.right);
    }

    /**
     * Wraps name and children as "(name child child ...)"; recursion happens in
     * accept().
     */
    private String parenthesize(String name, Expr... exprs) {
        StringBuilder builder = new StringBuilder();

        builder.append("(").append(name);
        for (Expr expr : exprs) {
            builder.append(" ").append(expr.accept(this));
        }

        return builder.append(")").toString();
    }
}