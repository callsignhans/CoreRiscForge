# CoreRiscForge debugger

Use JDK 21. Run `./gradlew clean build` then `./gradlew run`. On headless Linux use `xvfb-run -a ./gradlew clean build`. Open build/reports/jacoco/test/html/index.html for coverage and build/docs/javadoc/index.html for the API.

![Compiled demo after Run](examples/debugger.png)

Press **Run**. Both examples/demo32.elf and examples/demo64.elf execute examples/demo.S in 19 steps. MUL sets x12 to 42. AMOADD.W returns 42 in x13 and writes 49 (31 hex) at 400 hex. SH1ADD gives x14 = 19. Floating conversion and addition give x15 = 84. EBREAK stops execution.

Use **Open ELF / BIN** for static little-endian RISC-V ELF executables or flat machine code. ELF selects width and entry automatically. For raw code choose width and hexadecimal base first. Select extensions and press **Reset / Apply**. D requires F. Use **Step**, **Run**, **Pause** and **PC** to inspect execution. Memory displays bytes in ascending address order.

Program loads a fresh Kernel with sparse RAM. Compressed expands halfwords. Extensions handles M, A, B (Zba, Zbb, Zbs), F/D and wide operations. Decoder dispatches base commands through annotated format classes.

Single hart, no OS, dynamic linker or privileged mode. Initialize the stack in guest code. ECALL and EBREAK halt. RV128 is experimental, using raw binaries, OP-64 0x7b, OP-IMM-64 0x5b and MISC-MEM funct3 2 for LQ. Coverage measures Java execution, not ISA certification.
