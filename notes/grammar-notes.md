# Lox Expression Grammar: From Ambiguous to Precedence-Aware

Notes on designing the expression grammar for Lox and turning it into a recursive descent parser.

---

## 1. The First Grammar (Naive)

### 1.1 How it is developed

Start from the question: *what kinds of expressions does the language have?* Each kind becomes one production.

| Kind of expression | Example | Production |
|---|---|---|
| Literal | `123`, `"hi"`, `true`, `nil` | `literal` |
| Unary (prefix) | `-x`, `!done` | `unary` |
| Binary (infix) | `a + b`, `x == y` | `binary` |
| Grouping | `(a + b)` | `grouping` |

Then fill in the details:

1. **Literals** are terminals: numbers, strings, booleans, `nil`.
2. **Grouping** wraps any expression in parentheses, so it refers back to `expression` (this is the recursion that makes the grammar powerful).
3. **Unary** is a prefix operator followed by an operand that is itself an expression.
4. **Binary** is an expression, an operator, and another expression.
5. **Operator** lists every infix operator in one place.
6. **`expression`** is the alternation of all four forms.

### 1.2 The grammar

```
expression     → literal
               | unary
               | binary
               | grouping ;

literal        → NUMBER | STRING | "true" | "false" | "nil" ;
grouping       → "(" expression ")" ;
unary          → ( "-" | "!" ) expression ;
binary         → expression operator expression ;
operator       → "==" | "!=" | "<" | "<=" | ">" | ">="
               | "+"  | "-"  | "*" | "/" ;
```

It is compact and easy to read, and it matches the shape of the syntax tree classes (`Literal`, `Unary`, `Binary`, `Grouping`) one to one.

---

## 2. Why the First Grammar Is Ambiguous

A grammar is **ambiguous** when at least one string has **more than one valid parse tree**. Different trees can mean different programs.

### 2.1 Proof by example

Take the input:

```
6 / 3 - 1
```

The rule `binary → expression operator expression` lets either operator be the root.

**Derivation A: `-` at the root** (divide first)

```
        (-)
       /   \
     (/)    1
    /   \
   6     3        =  (6 / 3) - 1  =  1
```

**Derivation B: `/` at the root** (subtract first)

```
        (/)
       /   \
      6    (-)
          /   \
         3     1  =  6 / (3 - 1)  =  3
```

Both trees are valid under the grammar, but they evaluate to different results (`1` vs `3`). Since one string has two parse trees, **the grammar is ambiguous**.

### 2.2 The two missing pieces

The grammar has no way to say:

- **Precedence**: which operator binds tighter, e.g. `/` before `-`. Higher-precedence operators are evaluated first and are said to "bind tighter".
- **Associativity**: which operator goes first in a run of the same operator, e.g. `5 - 3 - 1`. A left-associative operator evaluates left to right, so this is `(5 - 3) - 1 = 1`, not `5 - (3 - 1) = 3`.

### 2.3 Unary is ambiguous too

`unary → ( "-" | "!" ) expression` lets the operand swallow a whole binary expression. `-a + b` can parse as `(-a) + b` or as `-(a + b)`.

---

## 3. Fixing It: Precedence and Associativity Rules

Lox follows C's rules. From **lowest** to **highest** precedence:

| Name | Operators | Associates |
|---|---|---|
| Equality | `==` `!=` | Left |
| Comparison | `>` `>=` `<` `<=` | Left |
| Term | `-` `+` | Left |
| Factor | `/` `*` | Left |
| Unary | `!` `-` | Right |

---

## 4. Creating the Second Grammar (Stratified)

### 4.1 The grammar

```
expression     → equality ;
equality       → comparison ( ( "!=" | "==" ) comparison )* ;
comparison     → term ( ( ">" | ">=" | "<" | "<=" ) term )* ;
term           → factor ( ( "-" | "+" ) factor )* ;
factor         → unary ( ( "/" | "*" ) unary )* ;
unary          → ( "!" | "-" ) unary
               | primary ;
primary        → NUMBER | STRING | "true" | "false" | "nil"
               | "(" expression ")" ;
```

### 4.2 Re-checking `6 / 3 - 1`

- `term` parses a `factor` (`6 / 3`), sees `-`, then parses another `factor` (`1`).
- `/` is inside `factor`, which sits *below* `term`, so `6 / 3` is grouped first.
- The only possible tree is `(6 / 3) - 1`.

Because every string now has exactly one tree, **the grammar is unambiguous**.

### 4.3 Why the loop is the same as left recursion

The "natural" left-associative rule would be `term → term ( "-" | "+" ) factor`, but a recursive descent parser would recurse forever on it (left recursion). The `( ... )*` loop form describes the same language and can be coded with a `while` loop.

---

## 5. From Grammar to Code (Recursive Descent)

Each grammar rule becomes one method, and the call order mirrors the precedence order.

| Grammar rule | Java method | Shape |
|---|---|---|
| `expression` | `expression()` | calls `equality()` |
| `equality` | `equality()` | `while (match(...))` loop |
| `comparison` | `comparison()` | `while (match(...))` loop |
| `term` | `term()` | `while (match(...))` loop |
| `factor` | `factor()` | `while (match(...))` loop |
| `unary` | `unary()` | `if (match(...))` then recurse |
| `primary` | `primary()` | `match` on literals, or `(`; else error |

Every binary level has the same skeleton:

```java
Expr expr = nextHigherLevel();
while (match(OP1, OP2)) {
    Token operator = previous();
    Expr right = nextHigherLevel();
    expr = new Expr.Binary(expr, operator, right);   // left-associative
}
return expr;
```

Reassigning `expr` on each pass is what builds a **left-leaning** tree.

---

## 6. Error Handling: Panic Mode

Of the recovery techniques devised over the years, the one that has stood the test of time is **panic mode**.

- As soon as the parser detects an error, it **enters panic mode**. It knows at least one token does not make sense given its current state in the middle of some stack of grammar productions.
- Before parsing can continue, the parser must get its state and the upcoming tokens **aligned** so the next token matches the rule being parsed. This is called **synchronization**.

### How synchronization works here

1. Throw a `ParseError`. This unwinds out of the nested grammar methods.
2. Catch it at a **synchronization point**, which is normally a statement boundary.
3. Discard tokens until one is found that likely begins a new statement:
   - the previous token was a `;`, **or**
   - the next token is a statement keyword: `class`, `fun`, `var`, `for`, `if`, `while`, `print`, `return`.

Tokens skipped during recovery are not parsed, so a **cascade of bogus errors** from one real mistake is avoided.

> **Note:** At this stage `parse()` parses a single expression and returns `null` on error. `synchronize()` is written but not yet called. It becomes useful once statements are added and a statement-level loop can catch `ParseError`.

---

## 7. Summary

| | Grammar 1 | Grammar 2 |
|---|---|---|
| Structure | One flat `binary` rule | One rule per precedence level |
| Precedence | Not expressed | Encoded by rule nesting |
| Associativity | Not expressed | Encoded by loops (left) and recursion (right) |
| Ambiguous? | **Yes** (`6 / 3 - 1` has two trees) | **No** |
| Parser-friendly? | No | Yes: maps directly to recursive descent |