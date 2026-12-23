# Project diagrams

![Architecture overview](architecture.png)

![UML class overview](classes.png)

These diagrams describe the Java sources, including unfinished classes. They do not imply that the emulator currently compiles or completes the illustrated calls successfully.

- [UML class overview](classes.svg): rendered overview with selected members and grouped instruction subclasses.
- [PlantUML class diagram](classes.puml): editable UML source containing every concrete instruction subclass, with package-qualified aliases to distinguish repeated names.
- [Graphviz architecture diagram](architecture.svg): dependencies, discovery, and execution calls.
- Graphviz sources: [class overview](classes.dot) and [architecture](architecture.dot).

Regenerate the SVG files from the repository root with Graphviz:

```sh
dot -Tsvg docs/diagrams/classes.dot -o docs/diagrams/classes.svg
dot -Tsvg docs/diagrams/architecture.dot -o docs/diagrams/architecture.svg
```

Render the detailed UML with PlantUML, if installed:

```sh
plantuml -tsvg docs/diagrams/classes.puml
```

PlantUML writes `classes-detailed.svg`, preserving the compact overview.

## Reading the diagrams

Hollow triangles indicate inheritance; dashed hollow triangles indicate interface implementation. The filled diamond marks parser ownership, while the hollow diamond marks the kernel's register collection. Other labeled edges indicate references, dependencies, or calls. Group boxes in the overview summarize multiple classes rather than introducing new Java types.

`Main` selects RV32I, builds a `Kernel32` and `Decoder`, parses a four-byte instruction, and calls its precondition and action. `Decoder` discovers annotations in selected instruction packages. Each format separately scans all of `coreforge.commands`, caches command objects, and sets their arguments during decoding. Commands access the kernel through `KernelCommand<T>`.

Only `RegisterTypeFormat` implements the abstract parsing hooks. Other format subclasses are unfinished. `Kernel32` has stub RAM methods; most `Register32` operations return null. `Console.dump_regs()` and `KernelDebug` are empty. Instruction subclasses are included as declared, without claiming that their actions are fully implemented.

Validation: both DOT sources rendered successfully with Graphviz. PlantUML was unavailable locally, so its source was not renderer-validated. No Java source files were changed.

## Instruction execution sequence

This sequence follows the calls declared in the source, assuming construction and opcode lookup succeed. It illustrates `AddCommand`; unfinished formats can prevent startup.

```mermaid
sequenceDiagram
    participant M as Main
    participant D as Decoder
    participant F as RegisterTypeFormat
    participant C as AddCommand
    participant K as Kernel32
    M->>D: parse(bytes)
    D->>F: decode(bytes)
    F->>F: getOpcodeFromCommand(bytes)
    F->>F: getArgs(args, bytes)
    F->>C: setValue(args)
    F-->>D: cached Command
    D-->>M: Command
    M->>C: startPrecondition()
    Note over C: Empty in AddCommand
    M->>C: startAction()
    C->>K: readReg(register1)
    K-->>C: Register32
    C->>K: readReg(register2)
    K-->>C: Register32
    C->>C: add(...).getVal()
    C->>K: writeReg(resultReg, result)
```
