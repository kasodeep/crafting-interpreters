## Map of the Territory
- You start off at the bottom with the program as raw source text, literally just a string of characters.
- Each phase analyzes the program and transforms it to some higher-level representation where the semantics—what the author wants the computer to do—become more apparent.
- We have a bird’s-eye view of the user’s program and can see what their code means.
- We begin our descent down the other side of the mountain.
- We transform this highest-level representation down to successively lower-level forms to get closer and closer to something we know how to make the CPU actually execute.

### Scanning

- A scanner (or lexer) takes in the linear stream of characters and chunks them together into a series of something more akin to “words”. In programming languages, each of these words is called a 'token'.

### Parsing

- This is where our syntax gets a grammar—the ability to compose larger expressions and statements out of smaller parts.
- A parser takes the flat sequence of tokens and builds a tree structure that mirrors the nested nature of the grammar. These trees have a couple of different names—parse tree or abstract syntax tree.
- Alas, we flawed humans still manage to use those simple grammars incorrectly, so the parser’s job also includes letting us know when we do by reporting syntax errors.

### Static Analysis

- In an expression like a + b, we know we are adding a and b, but we don’t know what those names refer to. Are they local variables? Global? Where are they defined?
- The first bit of analysis that most languages do is called binding or resolution. For each identifier, we find out where that name is defined and wire the two together. This is where scope comes into play—the region of source code where a certain name can be used to refer to a certain declaration.
- If the language is statically typed, this is when we type check. Once we know where a and b are declared, we can also figure out their types. Then if those types don’t support being added to each other, we report a type error.

> All this semantic insight that is visible to us from analysis needs to be stored somewhere.

1. Often, it gets stored right back as attributes on the syntax tree itself—extra fields in the nodes that aren’t initialized during parsing but get filled in later.
2. Other times, we may store data in a lookup table off to the side. Typically, the keys to this table are identifiers—names of variables and declarations. In that case, we call it a symbol table and the values it associates with each key tell us what that identifier refers to

### Intermediate Representation

- You write one front end for each source language that produces the IR. Then one back end for each target architecture. Now you can mix and match those to get every combination.

### Optimization

- Once we understand what the user’s program means, we are free to swap it out with a different program that has the same semantics but implements them more efficiently—we can optimize it.

### Code Generation

- In other words, generating code (or code gen), where “code” here usually refers to the kind of primitive assembly-like instructions a CPU runs and not the kind of “source code” a human might want to read.
- For real CPU or for virtual machine.
- Instead of instructions for some real chip, they produced code for a hypothetical, idealized machine. Wirth called this p-code for portable, but today, we generally call it bytecode because each instruction is often a single byte long.

### Virtual Machine

- Or you can write a virtual machine (VM), a program that emulates a hypothetical chip supporting your virtual architecture at runtime. Running bytecode in a VM is slower than translating it to native code ahead of time because every instruction must be simulated at runtime each time it executes. 

### Runtime

- If we compiled it to machine code, we simply tell the operating system to load the executable and off it goes. If we compiled it to bytecode, we need to start up the VM and load the program into that.
- In a fully compiled language, the code implementing the runtime gets inserted directly into the resulting executable. In, say, Go, each compiled application has its own copy of Go’s runtime directly embedded in it.

## Shortcuts and Alternate Routes

1. Single-pass compilers.
2. Tree walk interpreters.
3. Transpilers.
4. Just-in-time compilers.

## Compilers vs Interpreters

- Compiling is an implementation technique that involves translating a source language to some other—usually lower-level—form. When you generate bytecode or machine code, you are compiling. When you transpile to another high-level language, you are compiling too.

- Conversely, when we say an implementation “is an interpreter”, we mean it takes in source code and executes it immediately. It runs programs “from source”.


## Challenges

1. Why not JIT for dynamic languages?
- Platform restrictions. Some platforms forbid generating executable code at runtime. iOS is the classic example, and some game consoles and hardened environments are similar. A JIT simply cannot run there.
- Warm-up cost. JITs start slow, interpreting first and compiling hot code later. For short-lived scripts (CLI tools, quick commands), startup time matters more than peak speed.
- Predictability. Interpreters have consistent performance. A JIT can suddenly deoptimize and cause latency spikes.
