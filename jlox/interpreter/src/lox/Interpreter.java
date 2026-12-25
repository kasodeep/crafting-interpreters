package lox;

/**
 * Evaluates Lox expressions and executes them.
 *
 * Implements the Expr.Visitor interface to evaluate different expression
 * types and return their runtime values.
 */
public class Interpreter implements Expr.Visitor<Object> {

    /**
     * Evaluates an expression and prints its result.
     * Handles runtime errors by reporting them through Lox.
     *
     * @param expression the expression to interpret
     */
    void interpret(Expr expression) {
        try {
            Object value = evaluate(expression);
            System.out.println(stringify(value));
        } catch (RuntimeError error) {
            Lox.runtimeError(error);
        }
    }

    /**
     * Converts a runtime value into its Lox string representation.
     * Removes the trailing decimal part from whole numbers.
     *
     * @param object the value to convert
     * @return the string representation of the value
     */
    private String stringify(Object object) {
        if (object == null)
            return "nil";

        if (object instanceof Double) {
            String text = object.toString();
            if (text.endsWith(".0")) {
                text = text.substring(0, text.length() - 2);
            }
            return text;
        }

        return object.toString();
    }

    /**
     * Evaluates a literal expression by returning its runtime value.
     *
     * @param expr the literal expression
     * @return the literal value
     */
    @Override
    public Object visitLiteralExpr(Expr.Literal expr) {
        return expr.value;
    }

    /**
     * Evaluates a grouping expression by evaluating its inner expression.
     *
     * @param expr the grouping expression
     * @return the evaluated value
     */
    @Override
    public Object visitGroupingExpr(Expr.Grouping expr) {
        return evaluate(expr.expression);
    }

    /**
     * Evaluates a unary expression such as negation or logical NOT.
     *
     * @param expr the unary expression
     * @return the result of the unary operation
     * @throws RuntimeError if the operand has an invalid type
     */
    @Override
    public Object visitUnaryExpr(Expr.Unary expr) {
        Object right = evaluate(expr.right);

        switch (expr.operator.type) {
            case BANG:
                return !isTruthy(right);
            case MINUS:
                checkNumberOperand(expr.operator, right);
                return -(double) right;
            default:
                break;
        }

        // Unreachable.
        return null;
    }

    /**
     * Evaluates a binary expression, performing arithmetic,
     * comparison, equality, or string concatenation.
     *
     * @param expr the binary expression
     * @return the result of the binary operation
     * @throws RuntimeError if operands have invalid types
     */
    @Override
    public Object visitBinaryExpr(Expr.Binary expr) {
        Object left = evaluate(expr.left);
        Object right = evaluate(expr.right);

        switch (expr.operator.type) {
            case MINUS:
                checkNumberOperands(expr.operator, left, right);
                return (double) left - (double) right;
            case SLASH:
                checkNumberOperands(expr.operator, left, right);
                return (double) left / (double) right;
            case STAR:
                checkNumberOperands(expr.operator, left, right);
                return (double) left * (double) right;
            case PLUS:
                if (left instanceof Double && right instanceof Double) {
                    return (double) left + (double) right;
                }

                if (left instanceof String && right instanceof String) {
                    return (String) left + (String) right;
                }

                throw new RuntimeError(expr.operator, "Operands must be two numbers or two strings.");
            case GREATER:
                checkNumberOperands(expr.operator, left, right);
                return (double) left > (double) right;
            case GREATER_EQUAL:
                checkNumberOperands(expr.operator, left, right);
                return (double) left >= (double) right;
            case LESS:
                checkNumberOperands(expr.operator, left, right);
                return (double) left < (double) right;
            case LESS_EQUAL:
                checkNumberOperands(expr.operator, left, right);
                return (double) left <= (double) right;
            case BANG_EQUAL:
                return !isEqual(left, right);
            case EQUAL_EQUAL:
                return isEqual(left, right);
        }

        // Unreachable.
        return null;
    }

    /**
     * Ensures that a unary operand is a number.
     *
     * @param operator the operator token
     * @param operand  the operand to validate
     * @throws RuntimeError if the operand is not a number
     */
    private void checkNumberOperand(Token operator, Object operand) {
        if (operand instanceof Double)
            return;
        throw new RuntimeError(operator, "Operand must be a number.");
    }

    /**
     * Ensures that both binary operands are numbers.
     *
     * @param operator the operator token
     * @param left     the left operand
     * @param right    the right operand
     * @throws RuntimeError if either operand is not a number
     */
    private void checkNumberOperands(Token operator, Object left, Object right) {
        if (left instanceof Double && right instanceof Double)
            return;

        throw new RuntimeError(operator, "Operands must be numbers.");
    }

    /**
     * Determines whether a value is truthy according to Lox rules.
     * Only false and nil are considered falsey.
     *
     * @param object the value to evaluate
     * @return true if the value is truthy, false otherwise
     */
    private boolean isTruthy(Object object) {
        if (object == null)
            return false;
        if (object instanceof Boolean)
            return (boolean) object;
        return true;
    }

    /**
     * Compares two runtime values for equality.
     *
     * @param a the first value
     * @param b the second value
     * @return true if both values are equal
     */
    private boolean isEqual(Object a, Object b) {
        if (a == null && b == null)
            return true;
        if (a == null)
            return false;

        return a.equals(b);
    }

    /**
     * Evaluates an expression using the visitor pattern.
     *
     * @param expr the expression to evaluate
     * @return the evaluated runtime value
     */
    private Object evaluate(Expr expr) {
        return expr.accept(this);
    }
}