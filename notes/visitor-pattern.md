# Visitor Pattern: Quick Notes

## 1. The problem: a table of types × operations

Picture a table. **Rows are types** (`Binary`, `Unary`, `Literal`, `Grouping`). **Columns are operations** (print, evaluate, resolve...). Every cell is a distinct piece of code: *"do this operation on this type."*

```
              print   evaluate   resolve   ...
Binary          □        □          □
Unary           □        □          □
Literal         □        □          □
Grouping        □        □          □
```

Where you store the cells decides what is easy:

| Style | Code is grouped by | Easy to add | Hard to add |
|-------|--------------------|-------------|-------------|
| **OOP** (Java classes + methods) | **Row**: all operations of a type live in its class | A new **type** (new class, nothing else touched) | A new **operation** (edit every class) |
| **Functional** (ML, Haskell: one function pattern-matches over types) | **Column**: one operation lives in one function | A new **operation** (new function) | A new **type** (edit every function's match) |

Each style has a "grain." Java wants you to cut along rows; functional languages cut along columns. Neither makes adding **both** rows and columns easy. This is the **Expression Problem**, so named because it first bit people modelling expression trees in compilers. Some languages with multimethods (CLOS, Dylan, Julia) get around it but give up static checking or separate compilation.

For a compiler, **operations grow constantly** (print, interpret, resolve, type-check) while **node types stay fairly stable**. So we want columns to be easy, which is against Java's grain.

## 2. What Visitor really is

> **Visitor approximates the functional style inside an OOP language.**

It lets you define a whole new operation (a column) in **one class**, without touching the node classes.

Two common misconceptions:

- **It is not about traversing trees.** The name "visit" misleads. Our AST happens to be tree-shaped, but the pattern works on a single object just as well. Any recursion over children is something *you* write inside the visitor.
- **It does not rely on overloading.** Overloaded methods are picked at *compile time* from the static type, which would not give the dispatch we need. We use **distinct names** (`visitBinaryExpr`, `visitUnaryExpr`) so the routing is explicit, and the pattern also works in languages without overloading.

## 3. How it works (the pastry example, minimal)

Two types: `Beignet` and `Cruller`, both `Pastry`. We want to add operations like *cook*, *eat*, *decorate* without editing the pastry classes each time.

**Step 1: a visitor interface with one method per type**

```java
interface PastryVisitor {
    void visitBeignet(Beignet b);
    void visitCruller(Cruller c);
}
```

**Step 2: every type gets one `accept` method, written once**

```java
abstract class Pastry { abstract void accept(PastryVisitor v); }

class Beignet extends Pastry {
    void accept(PastryVisitor v) { v.visitBeignet(this); }
}
class Cruller extends Pastry {
    void accept(PastryVisitor v) { v.visitCruller(this); }
}
```

**Step 3: each operation is a class implementing the interface**

```java
class Eat implements PastryVisitor {
    public void visitBeignet(Beignet b) { /* eat a beignet */ }
    public void visitCruller(Cruller c) { /* eat a cruller */ }
}
```

**Use it:** `pastry.accept(new Eat());`

Now all the cells of the "eat" column sit together in one class. We touched the pastry classes **once** (to add `accept`) and can add any number of operations afterwards without touching them again.

## 4. Double dispatch (why it works)

```java
expr.accept(visitor);
//  1) Java dispatches on the runtime type of expr
//        -> Binary.accept(visitor)
//        -> visitor.visitBinaryExpr(this)     // 'this' is known to be a Binary
//  2) Java dispatches on the runtime type of the visitor
//        -> AstPrinter.visitBinaryExpr(...)   // or Interpreter's, etc.
```

Two ordinary virtual calls select the code from **both** the node type and the operation. No `instanceof`.

## 5. Parts in this project

| File | Role | Maps to the pastry example |
|------|------|----------------------------|
| `tool/GenerateAst.java` | Generates `Expr.java` | (saves typing every node + `accept`) |
| `lox/Expr.java` | Generated nodes + `Visitor<R>`; **never edit by hand** | `Pastry`, `Beignet`, `Cruller`, `PastryVisitor` |
| `lox/AstPrinter.java` | One operation (a column), returns `String` | `Eat` |

`Visitor<R>`: `R` is what the operation returns, e.g. `String` for printing, `Object` for the interpreter, `Void` for passes with only side effects.

## 6. Trade-off recap

| Change | Cost |
|--------|------|
| New **operation** | Easy: one new visitor class, no node touched |
| New **node type** | Add one line to the generator; every visitor then fails to compile until it handles the node (a safety net, not just a chore) |

## 7. Writing a new visitor

1. `class X implements Expr.Visitor<R>`
2. Implement every `visitXxxExpr` method
3. Add an entry method: `return expr.accept(this);`
4. If a node has children, recurse with `child.accept(this)`

## 8. Applications

### 8.1 Prefix printer (`AstPrinter`)

`(1 + 2) * -3` becomes `(* (group (+ 1 2)) (- 3))`.

### 8.2 RPN printer

RPN is **post-order**: left, right, then the operator. Recursion already acts as the stack, so printing needs no explicit stack.

```java
public class RpnPrinter implements Expr.Visitor<String> {
    String print(Expr e) { return e.accept(this); }

    public String visitBinaryExpr(Expr.Binary e) {
        return e.left.accept(this) + " " + e.right.accept(this) + " " + e.operator.lexeme;
    }
    public String visitGroupingExpr(Expr.Grouping e) {
        return e.expression.accept(this);            // parens vanish in RPN
    }
    public String visitLiteralExpr(Expr.Literal e) {
        return e.value == null ? "nil" : e.value.toString();
    }
    public String visitUnaryExpr(Expr.Unary e) {
        String op = e.operator.lexeme.equals("-") ? "neg" : e.operator.lexeme;
        return e.right.accept(this) + " " + op;      // "neg" avoids clashing with binary -
    }
}
```

`(1 + 2) * (4 - 3)` becomes `1 2 + 4 3 - *`.

### 8.3 Evaluating RPN (this is where a stack is needed)

Scan tokens left to right:

- **Number:** push it.
- **Binary operator:** pop `b` (right operand), pop `a` (left), push `a op b`.
- **Unary operator:** pop one value, push the result.
- At the end the stack holds one value: the answer.

```java
static double evalRpn(String rpn) {
    Deque<Double> st = new ArrayDeque<>();
    for (String t : rpn.trim().split("\\s+")) {
        switch (t) {
            case "+": { double b = st.pop(), a = st.pop(); st.push(a + b); break; }
            case "-": { double b = st.pop(), a = st.pop(); st.push(a - b); break; }
            case "*": { double b = st.pop(), a = st.pop(); st.push(a * b); break; }
            case "/": { double b = st.pop(), a = st.pop(); st.push(a / b); break; }
            case "neg": st.push(-st.pop()); break;
            default: st.push(Double.parseDouble(t));
        }
    }
    return st.pop();
}
```

Trace of `1 2 + 4 3 - *`:

| Token | Action | Stack |
|-------|--------|-------|
| 1, 2 | push | `[1, 2]` |
| `+` | 1+2 | `[3]` |
| 4, 3 | push | `[3, 4, 3]` |
| `-` | 4-3 (pop `b` first!) | `[3, 1]` |
| `*` | 3*1 | `[3]` |

### 8.4 The interpreter (next step)

`Interpreter implements Expr.Visitor<Object>` evaluates a tree directly by returning values from recursion. It is the same pattern with a different `R`.

## 9. One-line summary

> Visitor = a layer of indirection (`accept` → `visitXxx`) that lets you add operations to a class family without modifying it, giving you the functional "one function per operation" style in Java.

*Source of the framing: Robert Nystrom, "Crafting Interpreters", section 5.3 (Representing Code).*