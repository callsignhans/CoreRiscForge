#set document(
  title: "CoreRiscForge — Документация изменений (9584c4d..6d9a567)",
  author: "CoreRiscForge",
)

#set page(
  paper: "a4",
  margin: (top: 2.2cm, bottom: 2.2cm, left: 2.0cm, right: 2.0cm),
  header: context {
    if counter(page).get().first() > 1 [
      #set text(size: 8.5pt, fill: luma(110))
      CoreRiscForge — Документация изменений ветки `finish` (`9584c4d..6d9a567`)
      #h(1fr)
      #counter(page).display()
    ]
  },
  footer: context {
    if counter(page).get().first() > 1 [
      #set text(size: 8pt, fill: luma(130))
      Ветка `finish` (коммит `6d9a567`) относительно `9584c4d`
      #h(1fr)
      Сгенерировано Typst
    ]
  },
)

#set text(
  font: ("Libertinus Serif", "Adwaita Sans"),
  lang: "ru",
  size: 10pt,
)
#show raw: set text(font: "DejaVu Sans Mono", size: 8.3pt)
#set par(justify: true, leading: 0.62em)
#set heading(numbering: "1.1.")
#show heading.where(level: 1): it => block(above: 0.9cm, below: 0.4cm, sticky: true)[
  #show raw: set text(size: 0.86em)
  #set text(size: 15pt, weight: "bold", fill: rgb("#162a3f"))
  #it
  #v(-0.18cm)
  #line(length: 100%, stroke: 1.1pt + rgb("#006863"))
]
#show heading.where(level: 2): it => block(above: 0.5cm, below: 0.22cm, sticky: true)[
  #show raw: set text(size: 0.86em)
  #set text(size: 11.8pt, weight: "bold", fill: rgb("#006863"))
  #it
]
#show heading.where(level: 3): it => block(above: 0.35cm, below: 0.16cm, sticky: true)[
  #show raw: set text(size: 0.88em)
  #set text(size: 10.2pt, weight: "bold", fill: rgb("#162a3f"))
  #it
]

#let callout(title, body, color: rgb("#006863"), bg: rgb("#eef7f6")) = block(
  width: 100%,
  inset: (x: 10pt, y: 8pt),
  radius: 4pt,
  fill: bg,
  stroke: (left: 3pt + color),
  breakable: false,
)[
  #text(weight: "bold", fill: color)[#title]
  #v(2pt)
  #body
]

#let codeblock(body) = block(
  width: 100%,
  inset: 8pt,
  radius: 4pt,
  fill: rgb("#f4f6f8"),
  stroke: 0.5pt + rgb("#d0d7de"),
  breakable: true,
)[#body]

#set table(
  stroke: 0.5pt + rgb("#cbd5e1"),
  inset: (x: 6pt, y: 4.5pt),
  fill: (_, row) => if row == 0 { rgb("#162a3f") } else if calc.odd(row) { rgb("#f8fafc") } else { white },
)
#show table.cell.where(y: 0): set text(fill: white, weight: "bold", size: 9pt)
#show table.cell: set text(size: 8.5pt)
#show table.cell: set par(justify: false, leading: 0.52em)

// ========================= ТИТУЛЬНЫЙ ЛИСТ =========================
#page(header: none, footer: none)[
  #v(2.6cm)
  #rect(width: 4.2cm, height: 4pt, fill: rgb("#006863"), stroke: none)
  #v(0.5cm)
  #text(size: 30pt, weight: "bold", fill: rgb("#162a3f"))[CoreRiscForge]
  #v(0.3cm)
  #text(size: 16pt, fill: rgb("#006863"))[
    Документация изменений ветки `finish` (`9584c4d..6d9a567`)
  ]
  #v(0.8cm)
  #text(size: 11.2pt, fill: luma(60))[
    Подробное описание коммита `6d9a567` (*Complete modular RISC-V kernels, ELF debugger,
    extension tests and coverage checks*) относительно его родительского коммита `9584c4d`:
    модульная архитектура ядер `Kernel` / `Kernel32` / `Kernel64` / `Kernel128`,
    регистры `WideRegister` / `Register64` / `Register128`,
    реализация расширений *M, A, F, D, B, C* и экспериментального *RV128I*,
    исправления команд RV32I/RV64I, кэширование сканирования в `Decoder`,
    загрузчик `Program`, графический отладчик `Debugger`, демо-примеры, CI и 100% покрытие JaCoCo.
  ]
  #v(1.6cm)
  #callout("Границы описания (строго по git diff)", [
    Документ описывает *исключительно* изменения коммита `6d9a567` относительно `9584c4d`:
    *50 файлов* (*19 добавлено*, *31 изменён*), *+2 688 / -551* строк.
    Последующие изменения из ветки `finish_vibe` (`Batch64`, `Jit64`, `Kernel.Mmio`,
    подсистема Doom, унификация `KernelDebug` для RV64/RV128) здесь отсутствуют и описаны отдельно.
  ])
  #v(1fr)
  #line(length: 100%, stroke: 0.7pt + rgb("#cbd5e1"))
  #v(0.25cm)
  #text(size: 9.5pt, fill: luma(90))[
    База: `9584c4d` #sym.arrow Коммит: `6d9a567` (`finish`) #sym.bullet 50 файлов #sym.bullet +2 688 / -551
    #h(1fr)
    Декабрь 2026
  ]
]

// ========================= ОГЛАВЛЕНИЕ =========================
#heading(numbering: none, outlined: false)[Оглавление]
#outline(title: none, indent: 1.2em, depth: 3)
#pagebreak()

// ========================= ГЛАВА 1 =========================
= Обзор коммита `6d9a567` относительно `9584c4d`

Родительский коммит `9584c4d` (*test: rework shift/system checks, add RV64I suite, and reach 100%
method coverage*) содержал рабочее ядро только для RV32 (`Kernel32` на `Map<Integer, Byte>`),
пустые заглушки для `Kernel64`, `Kernel128`, `Register64`, `Register128` и базовые пакеты
команд `RV32I` / `RV64I` без расширений.

Коммит `6d9a567` (*Complete modular RISC-V kernels, ELF debugger, extension tests and coverage
checks*, 21 декабря 2026) меняет *50 файлов* (*19 добавлено*, *31 изменён*, *+2 688 / -551* строк)
и реализует:
+ *Единый абстрактный класс `Kernel<T>`* с разреженной страничной памятью до $2^(128)$ байт,
  фабрикой `Kernel.create(width, extensions)` и полноценными `Kernel64` / `Kernel128`.
+ *Широкие регистры:* `WideRegister<T>`, `Register64` и `Register128` на `BigInteger`.
+ *Расширения процессора и `RV128I`:* `M` (умножение/деление), `A` (атомарные операции и `LR`/`SC`),
  `F`/`D` (IEEE 754 с `BigDecimal` и NaN-boxing), `B` (`Zba`/`Zbb`/`Zbs`), `C` (16-битные сжатые
  инструкции) и экспериментальный `RV128I`.
+ *Исправления декодера и базовых команд:* кэш сканирования классов `Decoder.discover(...)`,
  знаковое расширение смещений/immediate, адаптация сдвигов и `*W`-операций под `XLEN = 128`,
  поддержка выравнивания по 2 байта и `instructionSize()` для `C`.
+ *Загрузчик программ `Program.java`* (плоские бинарники и статические LE RISC-V ELF32/ELF64 EXEC).
+ *Графический отладчик `Debugger.java`* (Swing), обновление `Main.java`, `DEMO.md` и примеры
  `examples/demo.{S,32/64.elf}` + `debugger.png`.
+ *Обновление сборки и тестов:* переход на `application` + `jacoco`, откат JUnit BOM с `6.0.0` на
  `5.12.2`, проверка `MISSEDCOUNT = 0`, GitHub Actions CI и 5 новых/расширенных наборов тестов.

// ========================= ГЛАВА 2 =========================
= Модульная архитектура ядер и широких регистров

== Абстрактный класс `Kernel<T>` (новый, 224 строки)

В `src/main/java/coreforge/Kernel.java` вынесена общая логика одного харта для RV32, RV64 и RV128:

#table(
  columns: (4.2cm, 1fr),
  [Компонент / метод], [Реализация],
  [Конструктор и валидация], [Проверяет строку расширений по `[MAFDBC]*` и правило `D -> F` (`IllegalArgumentException`). Вычисляет `limit = mask(width)`, создаёт 33 регистра (`x0..x31`, `pc = 32`) и `Decoder` (`["RV32I"]` для RV32, `["RV32I", "RV64I"]` для RV64/RV128).],
  [`Kernel.create(width, ext)`], [Фабрика для `width` #sym.in `{32, 64, 128}` (`Kernel32`, `Kernel64`, `Kernel128`).],
  [Метаданные харта], [`extensions()`, `xlen()`, `alignment()` (`2` с `C`, иначе `4`), `instructionSize()` (`2` или `4`), `stopReason()`, `retired()`, `floating(i)`, `fcsr()`.],
  [Регистры], [`readReg`/`writeReg` (запись в `x0` игнорируется; запись в `32` выставляет `jumped = true`), беззнаковые снимки `x(i)` и запись `set(i, BigInteger)`.],
  [Разреженная память], [`Map<BigInteger, byte[]> pages` со страницами по *4096 байт*. `load(a, bytes)` и `store(a, bytes, v)` поддерживают 1–16 байт LE и проверяют границы `[a, a + bytes - 1]` через `check(a, bytes)`. Любой `store` сбрасывает `reservation = null`.],
  [Резервации и биты], [`reserve(a, bytes)` / `consume(a, bytes)` для `LR`/`SC`; `readRamBits`/`writeRamBits` от `1` до `XLEN` бит с сохранением нетронутых старших бит при некратной 8 ширине.],
  [Пошаговый цикл `step()`], [При непустом `stop` сразу возвращается. Проверяет выравнивание `pc` по `alignment()`. Читает младшие 2 байта: если `(low & 3) == 3`, длина 4, иначе 2 (`require("C")`, `Compressed.expand`). Сначала вызывает `Extensions.execute(this, word)`, затем базовый `decoder.parse(...)`. При `0x73`/`0x100073` ставит `stop = "ECALL"` / `"EBREAK"`. При `!jumped` увеличивает `pc` на `size`; инкрементирует `retired`.],
)

== Изменения в `Kernel32`, `Kernel64`, `Kernel128` и `KernelCommand`

- *`Kernel32` (+29 / -153 строк):* переведён на `extends Kernel<Register32> implements KernelDebug`,
  удалена собственная реализация RAM (`Map<Integer, Byte>`), регистров и декодера.
  Добавлен конструктор `Kernel32(String extensions)`.
  *(Методы `getNumberPC()`, `dumpRegisters()`, `dumpMemory(...)` и `step()` на этом коммите
  ещё остаются внутри `Kernel32`; их унификация в `Kernel` выполнена позже, в `5ff208f`.)*
- *`Kernel64` (ранее пустой #sym.arrow 12 строк):* `final class Kernel64 extends Kernel<Register64>`,
  конструкторы `Kernel64()` и `Kernel64(String extensions)`.
- *`Kernel128` (ранее пустой #sym.arrow 12 строк):* `final class Kernel128 extends Kernel<Register128>`,
  конструкторы `Kernel128()` и `Kernel128(String extensions)`.
- *`KernelCommand<T>` (+115 / -100, в основном форматирование):* добавлены три `default`-метода:
  `alignment()` (возвращает `4`), `instructionSize()` (`4`) и `xlen()` (`32`).

== Широкие регистры: `WideRegister`, `Register64`, `Register128`

- *`WideRegister<T>` (новый, 101 строка):* общий базовый класс для `Register64` (`width = 64`) и
  `Register128` (`width = 128`). Хранит знаковое значение `BigInteger value`, обрезанное функцией
  `signed(bits, width)`. Содержит утилиты `mask(width)`, `signed(value, width)` и полный набор
  операций интерфейса `Register<T>`: `createFromSignImmutable`, `createFromUnsignImmutable`,
  `compareZero`, `getHightBit`, `compareTo`, `negate`, `not`, `shiftLeft`, `shiftRight`,
  `shiftRightUnsigned` (с предварительным маскированием по `width`), `add`, `subtract`, `multiply`,
  `divide`, `modulus`, `and`, `or`, `xor`. Дистанция сдвига маскируется по `width - 1`.
- *`Register64` и `Register128` (ранее пустые #sym.arrow по 27 строк):* неизменяемые финальные
  классы с конструкторами от `long` и `BigInteger`, фабрикой `make(...)`, `getVal()` и
  `signedValue()`.

// ========================= ГЛАВА 3 =========================
= Новые расширения процессора и поддержка `RV128I`

== Диспетчер `Extensions.java` (новый, 151 строка)

Вызывается из `Kernel.step()` *до* `Decoder.parse(...)`, поскольку расширения делят базовые
опкоды (`OP = 51`, `OP-32 = 59`, `OP-IMM = 19`, `OP-IMM-32 = 27`, `SYSTEM = 115`,
`MISC-MEM = 15`) и добавляют новые (`LOAD-FP = 7`, `STORE-FP = 39`, `FMADD..FNMADD = 67..79`,
`OP-FP = 83`, `AMO = 47`). Также мгновенно принимает `0x100f` (`FENCE`) как no-op.

=== Расширение M (умножение и деление)
Активируется при `opcode` #sym.in `{51, 59, 123}`, `!immediate`, `funct7 == 1`, требует `"M"`.
Для узких операций (`width < n`) старшие произведения `funct3 = 1, 2, 3` запрещены (`illegal()`).
Арифметика выполняется в `BigInteger` на произвольной ширине `n` (32, 64, 128 бит):
- `0` `MUL`/`MULW`, `1` `MULH`, `2` `MULHSU`, `3` `MULHU`;
- `4` `DIV`/`DIVW` (деление на 0 #sym.arrow `-1`), `5` `DIVU`/`DIVUW` (деление на 0 #sym.arrow `mask(n)`);
- `6` `REM`/`REMW` (деление на 0 #sym.arrow `x`), `7` `REMU`/`REMUW` (деление на 0 #sym.arrow `a`).

=== Расширение A (атомарные операции)
Активируется при `opcode = 47`, требует `"A"`. Ширина `bytes = 1 << funct3` (`f >= 2`,
`8 * bytes <= xlen()`: `W` = 4 байта, `D` = 8 байт, `Q` = 16 байт на RV128).
Адрес обязан быть выровнен по `bytes`.
- `LR` (`fn = 2`): требует `rs2 == 0`, вызывает `k.reserve(addr, bytes)`.
- `SC` (`fn = 3`): вызывает `k.consume(addr, bytes)`; при успехе пишет `b` и возвращает `0`, иначе `1`.
- `AMO`: `0` `AMOADD`, `1` `AMOSWAP`, `4` `AMOXOR`, `8` `AMOOR`, `12` `AMOAND`,
  `16` `AMOMIN`, `20` `AMOMAX`, `24` `AMOMINU`, `28` `AMOMAXU`.

=== Экспериментальное расширение `RV128I`
Выполняется внутри `Extensions.execute(...)` при `n == 128` (плюс адаптация команд в `RV32I`/`RV64I`):
- `LQ` (`op = 15`, `f3 = 2`) — загрузка 16 байт;
- `SQ` (`op = 35`, `f3 = 4`) — запись 16 байт;
- `LDU` (`op = 3`, `f3 = 7`) — беззнаковая загрузка 8 байт;
- `LD` (`op = 3`, `f3 = 3`) — знаковая загрузка 8 байт;
- `OP-64` (`op = 123` / `0x7b`) и `OP-IMM-64` (`op = 91` / `0x5b`) — 64-битные `*D`-варианты
  (`ADDI`, `ADD`, `SUB`, сдвиги) со знаковым расширением до 128 бит;
- 7-битные сдвиги `op = 19`, `f3 = 1, 5` для `RV128I`.

== Расширения F и D — `FloatingPoint.java` (новый, 277 строк)

- *Регистры и CSR:* 32 регистра `long[] regs`, *NaN-boxing* для `float` (старшие 32 бита
  `0xFFFFFFFF`; при несоответствии возвращается канонический quiet NaN). Регистр `int csr`
  хранит флаги `NV = 16`, `DZ = 8`, `OF = 4`, `UF = 2`, `NX = 1` и режим округления `frm` (сдвиг 5).
  Метод `control(...)` реализует `CSRRW`/`CSRRS`/`CSRRC`/`*I` для адресов `1` (`fflags`),
  `2` (`frm`) и `3` (`fcsr`).
- *Точность и округление:* арифметика и FMA выполняются через `BigDecimal` с `MathContext(120)`
  (метод `round(...)` и `integer(...)`). Поддерживаются все 5 режимов RISC-V: `0` `RNE`,
  `1` `RTZ`, `2` `RDN`, `3` `RUP`, `4` `RMM` и динамический `7` (из `fcsr.frm`), включая
  знак нуля при полном сокращении в режиме `RDN`.
- *Операции:* `FLW`, `FLD`, `FSW`, `FSD`; `FSGNJ`/`FSGNJN`/`FSGNJX` (`fn = 4`);
  `FMIN`/`FMAX` (`fn = 5`); `FLE`/`FLT`/`FEQ` (`fn = 20`); `FCLASS`, `FMV.X.*` (`fn = 28`),
  `FMV.*.X` (`fn = 30`); `FCVT.{W,WU,L,LU,T,TU}.{S,D}` и обратные (`fn = 24, 26`);
  `FCVT.S.D` / `FCVT.D.S` (`fn = 8`); `+`, `-`, `*`, `/`, `sqrt` (`fn = 11`),
  `FMADD`/`FMSUB`/`FNMSUB`/`FNMADD` (`fn = -1`).

== Расширение B — `BitManipulation.java` (новый, 88 строк)

Вызывается из `Extensions.execute(...)` при `k.has("B")`; если кодировка не относится к B,
возвращает `null` для дальнейшего разбора.
- *Zba:* `SH1ADD`, `SH2ADD`, `SH3ADD` (и `.UW` для 64/128 бит), `ADD.UW`, `SLLI.UW`.
- *Zbb:* `CLZ`, `CTZ`, `CPOP` (+ `*W`), `SEXT.B`, `SEXT.H`, `ZEXT.H`, `ANDN`, `ORN`, `XNOR`,
  `MIN`, `MINU`, `MAX`, `MAXU`, `ROL`, `ROR`, `RORI` (+ `*W`), `ORC.B` (`0x287`), `REV8` (`0x680 + n - 8`).
- *Zbs:* `BSET`/`BSETI`, `BCLR`/`BCLRI`, `BINV`/`BINVI`, `BEXT`/`BEXTI`.
- Для `SLLI.UW` и `ZEXT.H` в `Extensions.execute(...)` результат не расширяется знаком
  (`unsignedWord = true`).

== Расширение C — `Compressed.java` (новый, 154 строки)

Декомпрессирует 16-битные инструкции (с младшими битами `!= 0b11`) в стандартные 32-битные
слова перед передачей в `Extensions.execute` / `Decoder.parse`:
- *Квадрант `q = 0`:* `C.ADDI4SPN` (`off == 0` запрещён), `C.LW`/`C.SW`, `C.FLW`/`C.FSW` (RV32),
  `C.LD`/`C.SD`, `C.FLD`/`C.FSD` (RV64), `C.LQ`/`C.SQ` (RV128).
- *Квадрант `q = 1`:* `C.ADDI`/`C.NOP`, `C.JAL` (RV32) / `C.ADDIW` (RV64/128), `C.LI`,
  `C.ADDI16SP`/`C.LUI`, `C.ANDI`, `C.SRLI`/`C.SRAI`, `C.SUB`/`C.XOR`/`C.OR`/`C.AND`,
  `C.SUBW`/`C.ADDW` (RV64/128), `C.J`, `C.BEQZ`, `C.BNEZ`.
- *Квадрант `q = 2`:* `C.SLLI`, `C.JR`, `C.MV`, `C.EBREAK`, `C.JALR`, `C.ADD`, стековые
  загрузки/записи от `sp` (`x2`) с проверкой `rd != 0` для целых загрузок.

// ========================= ГЛАВА 4 =========================
= Исправления `Decoder`, `TypeCommandFormat` и базовых команд

== `Decoder.java` и `TypeCommandFormat.java`

- В `Decoder` добавлен глобальный кэш `ConcurrentHashMap<String, Set<Class<? extends Command>>>`
  и публичный метод `discover(String name)`: сканирование classpath библиотекой Reflections
  выполняется один раз на пакет, а сами мутабельные экземпляры команд по-прежнему создаются заново
  на каждое ядро.
- Упрощена обработка рефлексивных исключений: вместо длинного `catch` с ручной распаковкой
  `InvocationTargetException` используется единый `catch (ReflectiveOperationException e)` #sym.arrow
  `IllegalArgumentException`.
- `TypeCommandFormat` переведён на вызов `Decoder.discover("coreforge.commands." + pack)` вместо
  создания `new Reflections(...)` на каждый формат.

== Правки базовых команд `RV32I`, `BranchCompareCommand` и `RV64I`

#table(
  columns: (4.4cm, 1fr),
  inset: (x: 5.5pt, y: 3.6pt),
  [Файлы], [Суть изменения относительно `9584c4d`],
  [`BranchCompareCommand`], [Перед переходом добавлена проверка `(argumentTwo & (cpu.alignment() - 1)) != 0` (`"Misaligned branch"`).],
  [`AuipcCommand`], [`createFromUnsignImmutable(argument << 12)` заменён на `createFromSignImmutable(argument << 12, 32)` для корректной работы на RV64/RV128.],
  [`SbCommand`, `ShCommand`, `SwCommand`], [Смещение `argumentTwo` переведено с беззнакового на знаковое расширение 12 бит: `createFromSignImmutable(argumentTwo, 12)`.],
  [`SllCommand`, `SrlCommand`, `SraCommand`], [Маска величины сдвига изменена с `0b11111` (31) на `cpu.xlen() - 1` (поддержка 6- и 7-битных сдвигов на RV64/RV128).],
  [`JalCommand`, `JalrCommand`], [Выравнивание цели проверяется через `cpu.alignment()` (в `JalrCommand` добавлен `startPrecondition()` с маской `cpu.alignment() - 2`). Адрес возврата сохраняется как `pc + cpu.instructionSize()` (для `C.JAL`/`C.JALR` = `pc + 2`).],
  [`EcallCommand`], [В `startPrecondition()` добавлена проверка `result != 0 || argumentOne != 0 || argumentTwo > 1` (разрешены только `ECALL` и `EBREAK`).],
  [`RV64I/SlliCommand`], [В `startPrecondition()` добавлена проверка `argumentTwo >= 64`.],
  [`RV64I/SlliwCommand`], [В `startPrecondition()` добавлена проверка `argumentTwo >= 32`; `wordShift` изменён на `cpu.xlen() == 128 ? 96 : 32`.],
  [`RV64I/` `Addiw`, `Addw`, `Subw`, `Sllw`, `Sraw`, `Sriw`, `Srlw`], [Величина `wordShift` для знакового расширения 32-битного результата изменена с фиксированного `32` на `cpu.xlen() == 128 ? 96 : 32`.],
)

// ========================= ГЛАВА 5 =========================
= Загрузчик `Program`, отладчик `Debugger`, `Main` и примеры

== `Program.java` (новый, 79 строк)

Статический метод `Program.load(byte[] image, int width, String extensions, BigInteger base)`:
- *Плоские бинарные образы* (без сигнатуры `0x7F 'E' 'L' 'F'`, длина от 2 байт): создаётся
  `Kernel.create(width, extensions)`, образ копируется по `base`, `pc` ставится в `base`.
- *Статические little-endian RISC-V ELF32/ELF64 EXEC:* проверяет `EI_CLASS` (1 или 2,
  переопределяя `width` на 32/64), `EI_DATA = 1`, `EI_VERSION = 1`, `e_type = 2`,
  `e_machine = 243`, `e_version = 1`.
- Отклоняет сегменты `PT_DYNAMIC` (2) и `PT_INTERP` (3), проверяет `p_filesz <= p_memsz`,
  границы файла и `k.limit`, и требует попадания `e_entry` хотя бы в один `PF_X`-сегмент.
- Копирование данных выполняется функцией `copy(...)` блоками до *16 байт* через `BigInteger` и `k.store(...)`.
  *(Постраничная оптимизация через `System.arraycopy` добавлена позже, в `0075c99`.)*

== `Debugger.java` (новый, 238 строк) и обновление `Main.java`

- `Main.java` (+39 / -24): без аргументов открывает `JFrame("CoreRiscForge")` с панелью `Debugger`
  на Swing EDT; при передаче `--demo` запускает микробенчмарк декодирования `ADD` (`benchmark`,
  100 000 итераций).
- `Debugger.java` (Swing `1120x730`):
  - выбор разрядности `Raw RV` (`32`, `64`, `128`), `Base 0x`, 6 чекбоксов `MAFDBC`;
  - кнопки `Open ELF / BIN`, `Demo` (запускает встроенный `demo64.elf`), `Reset / Apply`,
    `Step`, `Run` (таймер Swing 35 мс, по 500 шагов), `Pause`, `View`, `PC`;
  - вкладки с таблицами целых регистров `x0..x31` (ABI-имя, hex, знаковое) и FP-регистров
    `f0..f31` (сырые биты, значение с учётом NaN-boxing);
  - панель дампа памяти (20 строк по 8 байт).

#figure(
  image("../examples/debugger.png", width: 88%),
  caption: [Скриншот `examples/debugger.png`, добавленный вместе с `DEMO.md` в коммите `6d9a567`.],
)

== Добавленные примеры и документация

- `DEMO.md` (13 строк) — краткое руководство по запуску отладчика и проверке демо-программ.
- `examples/demo.S` (19 строк) — bare-metal проверка `MUL`, `SW`, `AMOADD.W`, `SH1ADD`,
  `FCVT.S.W`, `FCVT.D.S`, `FADD.D`, `FCVT.W.D`, цикла на `ADDI`/`BNEZ` и `EBREAK`.
- `examples/demo32.elf` (436 B) и `examples/demo64.elf` (640 B) — скомпилированные ELF32/ELF64
  образы `demo.S`, выполняющиеся ровно за 19 шагов (`x12=42`, `x13=42`, `[0x400]=49`, `x14=19`, `x15=84`).

// ========================= ГЛАВА 6 =========================
= Сборка, CI и новые тесты (`9584c4d..6d9a567`)

== `build.gradle` (+33 / -3) и `.github/workflows/build.yml` (20 строк)

- Плагин `java` заменён на `application` (`mainClass = 'org.Main'`) + подключён `jacoco`.
- Зависимость `org.junit:junit-bom` изменена с `6.0.0` на `5.12.2`.
- Настроен toolchain Java 21, UTF-8 для компиляции/запуска/Javadoc/тестов, включение `examples/*.elf`
  через `processResources`.
- Добавлена задача `jacocoTestCoverageVerification` с порогом *`MISSEDCOUNT = 0`* по метрикам
  `LINE`, `BRANCH` и `METHOD`; задача `check` теперь зависит от `jacocoTestReport`, `javadoc` и
  `jacocoTestCoverageVerification`.
- Добавлен workflow GitHub Actions (`.github/workflows/build.yml`), запускающий
  `xvfb-run -a ./gradlew clean build` на `ubuntu-latest` (Temurin JDK 21) с загрузкой `build/reports`.

== Новые и обновлённые тесты

#table(
  columns: (4.9cm, 1.8cm, 1fr),
  [Тестовый файл], [Diff], [Проверяемые сценарии],
  [`coreforge/IntegerExtensionTest.java`], [A (+324)], [`M` (`MUL*`/`DIV*`/`REM*`), `A` (`AMO*`, `LR`/`SC` резервации), `B` (`Zba`/`Zbb`/`Zbs`), `RV128I` (`draft128`, `realWideRegisters`), перебор *всех 65 536* сжатых кодов `compressedEncodingSpace` для RV32/64/128, трапы и граничные случаи.],
  [`coreforge/FloatingPointTest.java`], [A (+223)], [Арифметика, FMA, сравнения и `FCLASS`, исключения (`NV`/`DZ`/`OF`/`UF`/`NX`), CSR/конверсии, `FLW`/`FLD`/`FSW`/`FSD`, зарезервированные кодировки, особые значения и 5 режимов округления.],
  [`coreforge/ProgramTest.java`], [A (+65)], [Выполнение `examples/demo32.elf` и `demo64.elf` за 19 шагов, плоский бинарник на адресе `1 << 100` (RV128), повреждённые и усечённые ELF-заголовки.],
  [`.../conflict/Conflict.java` +\ `.../invalid/RegistrationTest.java`], [A (+13)\ A (+39)], [Отказ при некорректных опкодах, отсутствующем конструкторе, дублях и конфликтах формата (`opcode = 19`).],
  [`org/MainSmokeTest.java`], [M (+96 / -3)], [Тесты `constructsAndRunsMain` и `interact` (проверка `Main`, Swing-компонентов `Debugger` и демо-сеанса).],
)

// ========================= ГЛАВА 7 =========================
#pagebreak()
= Полный перечень файлов в diff `9584c4d..6d9a567`

#table(
  columns: (0.7cm, 1fr, 2.6cm),
  inset: (x: 5pt, y: 3.4pt),
  [Ст.], [Путь], [Строки / размер],
  [A], [`.github/workflows/build.yml`], [+20],
  [A], [`DEMO.md`], [+13],
  [M], [`build.gradle`], [+33 / -3],
  [A], [`examples/debugger.png`], [bin 76 005 B],
  [A], [`examples/demo.S`], [+19],
  [A], [`examples/demo32.elf`], [bin 436 B],
  [A], [`examples/demo64.elf`], [bin 640 B],
  [A], [`src/main/java/coreforge/BitManipulation.java`], [+88],
  [A], [`src/main/java/coreforge/Compressed.java`], [+154],
  [M], [`src/main/java/coreforge/Decoder.java`], [+18 / -22],
  [A], [`src/main/java/coreforge/Extensions.java`], [+151],
  [A], [`src/main/java/coreforge/FloatingPoint.java`], [+277],
  [A], [`src/main/java/coreforge/Kernel.java`], [+224],
  [M], [`src/main/java/coreforge/Kernel128.java`], [+12],
  [M], [`src/main/java/coreforge/Kernel32.java`], [+29 / -153],
  [M], [`src/main/java/coreforge/Kernel64.java`], [+12],
  [M], [`src/main/java/coreforge/KernelCommand.java`], [+115 / -100],
  [A], [`src/main/java/coreforge/Program.java`], [+79],
  [M], [`src/main/java/coreforge/Register128.java`], [+27],
  [M], [`src/main/java/coreforge/Register64.java`], [+27],
  [A], [`src/main/java/coreforge/WideRegister.java`], [+101],
  [M], [`src/main/java/coreforge/commands/BranchCompareCommand.java`], [+2],
  [M], [`src/main/java/coreforge/commands/RV32I/AuipcCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV32I/EcallCommand.java`], [+17 / -20],
  [M], [`src/main/java/coreforge/commands/RV32I/JalCommand.java`], [+3 / -2],
  [M], [`src/main/java/coreforge/commands/RV32I/JalrCommand.java`], [+8 / -2],
  [M], [`src/main/java/coreforge/commands/RV32I/SbCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV32I/ShCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV32I/SllCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV32I/SraCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV32I/SrlCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV32I/SwCommand.java`], [+1 / -1],
  [M], [`src/main/java/coreforge/commands/RV64I/AddiwCommand.java`], [+20 / -22],
  [M], [`src/main/java/coreforge/commands/RV64I/AddwCommand.java`], [+18 / -20],
  [M], [`src/main/java/coreforge/commands/RV64I/SlliCommand.java`], [+13 / -13],
  [M], [`src/main/java/coreforge/commands/RV64I/SlliwCommand.java`], [+25 / -19],
  [M], [`src/main/java/coreforge/commands/RV64I/SllwCommand.java`], [+25 / -23],
  [M], [`src/main/java/coreforge/commands/RV64I/SrawCommand.java`], [+25 / -23],
  [M], [`src/main/java/coreforge/commands/RV64I/SriwCommand.java`], [+36 / -25],
  [M], [`src/main/java/coreforge/commands/RV64I/SrlwCommand.java`], [+27 / -24],
  [M], [`src/main/java/coreforge/commands/RV64I/SubwCommand.java`], [+19 / -23],
  [M], [`src/main/java/coreforge/typesFormat/TypeCommandFormat.java`], [+7 / -23],
  [A], [`src/main/java/org/Debugger.java`], [+238],
  [M], [`src/main/java/org/Main.java`], [+39 / -24],
  [A], [`src/test/java/coreforge/FloatingPointTest.java`], [+223],
  [A], [`src/test/java/coreforge/IntegerExtensionTest.java`], [+324],
  [A], [`src/test/java/coreforge/ProgramTest.java`], [+65],
  [A], [`src/test/java/coreforge/commands/conflict/Conflict.java`], [+13],
  [A], [`src/test/java/coreforge/commands/invalid/RegistrationTest.java`], [+39],
  [M], [`src/test/java/org/MainSmokeTest.java`], [+96 / -3],
)
