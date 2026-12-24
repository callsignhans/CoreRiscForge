#set document(
  title: "CoreRiscForge — Документация изменений (6d9a567..5ff208f)",
  author: "CoreRiscForge",
)

#set page(
  paper: "a4",
  margin: (top: 2.2cm, bottom: 2.2cm, left: 2.0cm, right: 2.0cm),
  header: context {
    if counter(page).get().first() > 1 [
      #set text(size: 8.5pt, fill: luma(110))
      CoreRiscForge — Документация разницы finish_vibe (`6d9a567..5ff208f`)
      #h(1fr)
      #counter(page).display()
    ]
  },
  footer: context {
    if counter(page).get().first() > 1 [
      #set text(size: 8pt, fill: luma(130))
      Ветка `finish_vibe` (коммит `5ff208f`) относительно `6d9a567`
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
    Документация изменений ветки `finish_vibe` (`6d9a567..5ff208f`)
  ]
  #v(0.8cm)
  #text(size: 11.2pt, fill: luma(60))[
    Подробное описание разницы между базовым коммитом `6d9a567` (модульные ядра,
    расширения *MAFDBC*, RV128, загрузчик `Program` и графический отладчик)
    и текущим состоянием ветки `finish_vibe` (`5ff208f`):
    ускоренный движок `Batch64` и байткод-JIT `Jit64`, интерфейс `Kernel.Mmio`,
    подсистема запуска bare-metal Doom (графика, часы, звук, сохранения, редактор переменных),
    вывод консольного лога при останове, унификация `KernelDebug` и `getNumberPC()`
    между `Kernel32`/`Kernel64`/`Kernel128`, диаграммы и тесты.
  ]
  #v(1.6cm)
  #callout("Границы описания (строго по git diff)", [
    Документ описывает *исключительно* изменения в диапазоне коммитов `6d9a567..5ff208f`
    (коммиты `0075c99`, `cf03a2b`, `5ff208f`): *27 файлов*, *+4 314 / -103* строк.
    Базовые расширения *M/A/F/D/B/C*, `WideRegister`, `Kernel128`, `Decoder` и исходная версия
    `Debugger` были добавлены ранее в коммите `6d9a567` и задокументированы в ветке `finish`.
  ])
  #v(1fr)
  #line(length: 100%, stroke: 0.7pt + rgb("#cbd5e1"))
  #v(0.25cm)
  #text(size: 9.5pt, fill: luma(90))[
    База: `6d9a567` #sym.arrow Голова: `5ff208f` (`finish_vibe`) #sym.bullet 3 коммита #sym.bullet 27 файлов #sym.bullet +4 314 / -103
    #h(1fr)
    Декабрь 2026
  ]
]

// ========================= ОГЛАВЛЕНИЕ =========================
#heading(numbering: none, outlined: false)[Оглавление]
#outline(title: none, indent: 1.2em, depth: 3)
#pagebreak()

// ========================= ГЛАВА 1 =========================
= Обзор диапазона коммитов `6d9a567..5ff208f`

Ветка `finish_vibe` (`5ff208f`) опережает коммит `6d9a567` (*Complete modular RISC-V kernels,
ELF debugger, extension tests and coverage checks*) на три коммита. Совокупное изменение
затрагивает *27 файлов*: *18 добавлено*, *8 изменено*, *1 удалён* (`DEMO.md`),
всего *+4 314* вставок и *-103* удалений.

#table(
  columns: (2cm, 2.3cm, 2.3cm, 1fr),
  [Коммит], [Дата], [Объём], [Краткое содержание],
  [`0075c99`], [23 дек 2026], [25 файлов\ +4 159 / -44], [Добавлены `Batch64`/`Jit64`, `Kernel.Mmio`, подсистема Doom (`DoomDemo`, `DoomDevices`, `DoomAudio`, `DoomStorage`, `DoomCheatSheet`), ускорение `Program.copy`, интеграция Doom в `Debugger`, удаление `DEMO.md`, обновление `README.md`, `docs/diagrams/*` и тесты.],
  [`cf03a2b`], [24 дек 2026], [4 файла\ +72 / -7], [Чтение хвоста консольного лога Doom (`0x11000000`) при останове на `EBREAK`/`ECALL`, логирование в `stderr`, передача строки статуса в снимок и разрешение финального non-`Running` снимка в `Debugger.applySnapshot`.],
  [`5ff208f`], [24 дек 2026], [3 файла\ +90 / -59], [Унификация `KernelDebug`, `getNumberPC()`, `dumpRegisters()` и `dumpMemory()` в базовом `Kernel` для `Kernel32`, `Kernel64` и `Kernel128`; беззнаковые 64-битные адреса в дампе RV64/RV128; упрощение `Kernel32` и расширение `ConsoleTest`.],
)

== Основные направления изменений

+ *Инфраструктура быстрого выполнения RV64IM:* добавлены `Batch64` (кэширование страниц 512 МиБ,
  ленивое предекодирование, доступ через `VarHandle`) и `Jit64` (компиляция горячих циклов в
  скрытые JVM-классы classfile v49).
+ *Подключение MMIO и ускорение загрузки:* в `Kernel` добавлены интерфейс `Mmio` и пакетные
  методы для `Batch64`/`Program`; `Program.copy` переведён на постраничный `System.arraycopy`.
+ *Среда запуска bare-metal RV64 Doom:* добавлены 5 новых классов в пакете `org` — виртуальный
  VGA-экран/клавиатура (`DoomDemo`), устройства звука/часов/хранилища (`DoomDevices`),
  программный DMX-микшер и MIDI (`DoomAudio`), постоянные сохранения (`DoomStorage`) и
  неблокирующий редактор переменных (`DoomCheatSheet`).
+ *Диагностика останова Doom (`cf03a2b`):* при `EBREAK`, `ECALL` или `RuntimeException`
  последняя непустая строка из `0x11000000` отображается в заголовке окна, `stderr` и отладчике.
+ *Унификация отладочного API (`5ff208f`):* `KernelDebug` и `getNumberPC()` подняты из `Kernel32`
  в абстрактный `Kernel<T>`, поэтому `Console` теперь работает одинаково с RV32, RV64 и RV128.
+ *Документация и диаграммы:* удалён `DEMO.md`, в `README.md` добавлена ссылка на `docs/diagrams/`,
  закоммичены 8 файлов диаграмм и описание.

// ========================= ГЛАВА 2 =========================
= Изменения в ядре: `Kernel`, `Kernel32` и `Program`

== `Kernel.Mmio` и маршрутизация обращений к устройствам (`0075c99`)

В `src/main/java/coreforge/Kernel.java` добавлен вложенный интерфейс и поле `private Mmio mmio`
с сеттером `public void setMmio(Mmio mmio)`:

#codeblock[```java
public interface Mmio {
  boolean handles(long address);
  long read(long address, int bytes);
  void write(long address, int bytes, long value);
}
```]

Изменения в `load(BigInteger a, int bytes)` и `store(BigInteger a, int bytes, BigInteger v)`:
- после проверки диапазона `check(a, bytes)`, если `mmio != null && a.bitLength() <= 64 && mmio.handles(a.longValue())`, обращение перенаправляется в `mmio.read(...)` (результат маскируется по `bytes * 8` бит) либо `mmio.write(...)` (страницы RAM не выделяются);
- в `store(...)` сброс резервации `reservation = null` выполняется до проверки MMIO, поэтому запись в устройство также сбрасывает `LR`/`SC`.

== Вспомогательные методы для `Batch64` и `Program` (`0075c99`)

В `Kernel` добавлены три package-private метода:
- *`byte[] page(BigInteger index)`* — возвращает (при необходимости создаёт) массив страницы `byte[4096]`. Ссылки остаются неизменными в течение жизни харта, что позволяет `Batch64` и `Program` безопасно работать с ними напрямую.
- *`void finishBatch(long[] registers, long pc, int count)`* — переносит регистры `x1..x31` и `pc` (слот `32`) из примитивного массива обратно в `Kernel`, выставляет `size = 4` и прибавляет `count` к `retired`.
- *`void invalidateReservation()`* — сбрасывает резервацию `LR`/`SC`, если за пакет `Batch64` была хотя бы одна запись в память.

== Унификация `KernelDebug` и `getNumberPC()` (`5ff208f`)

В `6d9a567` интерфейс `KernelDebug`, метод `getNumberPC()` и реализации `dumpRegisters()` /
`dumpMemory(...)` оставались только в `Kernel32`, из-за чего `Kernel64` и `Kernel128` нельзя
было передать в `Console`. В коммите `5ff208f` контракт поднят в базовый `Kernel`:

#table(
  columns: (3.8cm, 1fr),
  [Файл / метод], [Что изменилось по сравнению с `6d9a567`],
  [`Kernel`], [Объявляет `implements KernelCommand<T>, KernelDebug` (вместо только `KernelCommand<T>`). Добавляет `getNumberPC()`, `dumpRegisters()`, `dumpMemory(...)`.],
  [`Kernel.getNumberPC()`], [Возвращает `REGISTER_COUNT - 1` (`32`) для RV32, RV64 и RV128.],
  [`Kernel.dumpRegisters()`], [Возвращает `List.copyOf(...)` из 33 `RegisterValue(index, x(index).longValue())`. Для RV32 сохраняется беззнаковое значение (`0..0xFFFFFFFF`), для RV64 — точные 64 бита, для RV128 — младшие 64 бита (полное значение остаётся в `x(index)`).],
  [`Kernel.dumpMemory(...)`], [Проверяет `count < 0` (`"Dump count must not be negative"`). Для RV32 (`this.width == 32`) отрицательный `startAddress` отклоняется. Для RV64/RV128 отрицательный `long` трактуется как беззнаковый 64-битный адрес (`valueOf(startAddress).add(ONE.shiftLeft(64))`). Проверяет `start + count * cellSize <= limit + 1`. Читает ячейки через `load(address, cellSize)`, поэтому корректно отражает и MMIO.],
  [`Kernel32`], [Удалены дублирующиеся `implements KernelDebug`, `getNumberPC()`, `step()`, `dumpRegisters()`, `dumpMemory(...)` и константа `ADDRESS_SPACE_SIZE` (+2 / -58 строк). Оставлены только конструкторы `Kernel32()` и `Kernel32(String extensions)`.],
)

== Ускорение загрузки сегментов в `Program.java` (`0075c99`)

Ранее `Program.copy(...)` разворачивал каждый блок до 16 байт в обратном порядке, создавал
`BigInteger` и вызывал `k.store(...)`. В `0075c99` цикл переписан на постраничный `System.arraycopy`:
для каждого сегмента вычисляется смещение `start = a.intValue() & 4095`, размер фрагмента до конца
страницы `Math.min(4096 - start, size - i)` и выполняется прямая копия в `k.page(a.shiftRight(12))`.
Семантика проверки границ (`k.check(address, size)`) и порядок байт не изменились, но загрузка
крупных ELF-образов стала на порядки быстрее.

// ========================= ГЛАВА 3 =========================
= Новый движок быстрого выполнения: `Batch64` и `Jit64`

Оба класса добавлены в коммите `0075c99` и отсутствовали в `6d9a567`.

== Интерпретатор `Batch64` (`src/main/java/coreforge/Batch64.java`, 501 строка)

`Batch64` обслуживает один экземпляр `Kernel64`, выполняя до `budget` инструкций за вызов
`run(int budget)` на примитивных типах Java без обращений к `BigInteger` и `Decoder`.

=== Кэш страниц и примитивный доступ к памяти
- Массивы `cache`, `decoded`, `loopPages`, `pageHits` размером `1 << 17` покрывают первые
  *512 МиБ* адресного пространства (`addr >>> 29 == 0`).
- Чтение/запись halfword/word/doubleword идут через `MethodHandles.byteArrayViewVarHandle`
  в порядке `ByteOrder.LITTLE_ENDIAN` (`I16`, `I32`, `I64`).
- `alignmentMask` берётся из `cpu.alignment() - 1`, `multiply` — из `cpu.has("M")`.
- На входе в `execute(pc, budget)` регистры `x1..x31` копируются из `cpu` в `long[] x`;
  на выходе вызываются `cpu.invalidateReservation()` (если `wrote == true`) и
  `cpu.finishBatch(x, pc, count)`.

=== Ленивое предекодирование и набор инструкций
При первом заходе на страницу `decodePage(index)` разбирает 1024 32-битных слова в `int[2048]`:
чётный индекс хранит `op | (rd << 6) | (rs1 << 11) | (rs2 << 16)`, нечётный — готовый знаковый `imm`.

Покрываются все операции *RV64I* и (при `has("M")`) *RV64M*:
- *Управление и верхние immediate:* `OP_LUI`, `OP_AUIPC`, `OP_JAL`, `OP_JALR`, `OP_BEQ`, `OP_BNE`, `OP_BLT`, `OP_BGE`, `OP_BLTU`, `OP_BGEU`.
- *Память:* `OP_LB`, `OP_LH`, `OP_LW`, `OP_LD`, `OP_LBU`, `OP_LHU`, `OP_LWU`, `OP_SB`, `OP_SH`, `OP_SW`, `OP_SD`.
- *ALU и `*W`:* `ADD`/`SUB`/`SLL`/`SLT`/`SLTU`/`XOR`/`SRL`/`SRA`/`OR`/`AND`, immediate-аналоги, `ADDW`/`SUBW`/`SLLW`/`SRLW`/`SRAW`, `ADDIW`/`SLLIW`/`SRLIW`/`SRAIW`.
- *Расширение M:* `MUL`, `MULH`, `MULHSU`, `MULHU`, `DIV`, `DIVU`, `REM`, `REMU`, `MULW`, `DIVW`, `DIVUW`, `REMW`, `REMUW` (с точной семантикой деления на 0 и `Math.multiplyHigh`/`unsignedMultiplyHigh`).

Любой неподдерживаемый опкод (`OP_FALLBACK`), выход за 512 МиБ (включая MMIO), пересечение границы
страницы или невыровненный переход прерывают пакет и передают одну инструкцию в `cpu.step()`.
Если запись попадает в уже декодированную страницу (`decoded[dIdx] != null`), вызывается
`invalidatePage(dIdx)` (сброс `decoded`, `loopPages` и `pageHits`), обеспечивая поддержку
самомодифицирующегося кода.

=== Копирование видеобуфера
- `readPixels(int address, int[] pixels)` — постранично копирует 32-битные RGB-слова из нижней памяти.
- `readIndexedPixels(int address, int paletteAddress, int[] palette, int[] pixels)` — считывает
  палитру из 256 RGB-слов и преобразует 8-битные индексы пикселей (модель VGA RAMDAC).

== Компилятор горячих циклов `Jit64` (`src/main/java/coreforge/Jit64.java`, 511 строк)

Когда условный переход назад внутри одной страницы (`next < pc && (next >>> 12) == pIdx`)
срабатывает *64 раза*, `Batch64` помечает слот `hits[hSlot] = -1` и вызывает
`Jit64.compile(code, (int) next, (int) pc, alignmentMask)`.

#table(
  columns: (4cm, 1fr),
  [Аспект], [Реализация],
  [Ограничения цикла], [Одна страница 4 КиБ; длина от `2` до `96` (`MAX_INSNS`) инструкций; все цели внутренних ветвлений выровнены по `alignmentMask`.],
  [Поддерживаемые опкоды], [`LUI`, `AUIPC`, ветвления `BEQ..BGEU`, загрузки/записи `LB..SD`, ALU/`*W`/`SRAIW`, `MUL`, `MULW`. Не компилируются `JAL`, `JALR`, `DIV*`, `REM*` и `OP_FALLBACK`.],
  [Формат байткода], [Ручная сборка JVM classfile *v49* (без `StackMapTable`), реализующего пакетный интерфейс `Batch64.Loop` (`int run(long[] x, int budget, Batch64 self)`).],
  [Загрузка класса], [`MethodHandles.lookup().defineHiddenClass(bytes, true)` — скрытый класс с последующей оптимизацией HotSpot C2.],
  [Регистры и бюджет], [Используемые регистры `x1..x31` выносятся в локальные `long`-слоты (начиная с индекса 5); проверка `budget < len` в прологе исключает перерасход лимита на первой итерации.],
  [Выходы и ошибки], [Операции памяти вызывают `self.jitLb..jitSd(...)`. При выходе за 512 МиБ, пересечении границы страницы или перезаписи исполняемой страницы выбрасывается синглтон `Batch64.JitExit.INSTANCE` (без stack trace), сохраняются регистры и возвращаются `trapPc`/`jitCount`.],
)

// ========================= ГЛАВА 4 =========================
= Подсистема bare-metal Doom (`org.Doom*`)

Все пять классов добавлены в `0075c99`, а обработка консольного лога в `DoomDemo` доработана в `cf03a2b`.

== Карта адресов MMIO и экрана, используемая в коде

#table(
  columns: (4.6cm, 1fr),
  [Адрес / константа], [Назначение],
  [`0x10000000` (`FB_ADDR`)], [Фреймбуфер 320#sym.times 200 (8-бит индексы или 32-бит RGB).],
  [`0x10010000` (`PALETTE_ADDR`)], [VGA-палитра из 256 32-битных RGB-записей.],
  [`0x10040000` (`FRAME`)], [Счётчик готовых кадров (4 байта).],
  [`0x10040004` (`KEY`)], [Очередь клавиш для гостевой программы (бит 8 = press).],
  [`0x1004000C` (`FORMAT`)], [Формат кадра (`1` = 8-битный VGA `CMAP256`, иначе 32-бит RGB).],
  [`0x11000000` (`CONSOLE`)], [Нуль-терминированный текстовый лог до 65 536 байт (`cf03a2b`).],
  [`0x20000000` (`AUDIO_BASE`)], [6 32-битных регистров аудио: `CMD`, `STAT`, `ARG0..ARG3`.],
  [`0x20000018` (`CLOCK_ADDR`)], [Монотонные часы в миллисекундах (32/64-битное чтение; `+0x1c` = старшие 32 бита).],
  [`0x20001000` (`STORE_BASE`)], [6 32-битных регистров хранилища: `CMD`, `STAT`, `ERRNO`, `ARG0..ARG2`.],
)

== `DoomDemo` (`src/main/java/org/DoomDemo.java`, 318 строк)

- Создаёт `JFrame` (`960x600`, заголовок `"CoreRiscForge • Doom"`), `BufferedImage` `320x200`
  (`TYPE_INT_RGB`, масштабирование `KEY_INTERPOLATION_NEAREST_NEIGHBOR`), `Batch64` и `DoomDevices`
  (подключается через `cpu.setMmio(devices)`).
- Работает в отдельном daemon-потоке `"RV64 Doom"`, выполняя пакеты `fast.run(16384)` под
  синхронизацией `runLock`.
- Снимает `record Snapshot(pc, nextWord, fcsr, retired, status, regs, floating, memBase, memBytes)`
  не чаще раза в *66 мс* (`SNAPSHOT_NANOS = 66_000_000L`), читая 160 байт памяти вокруг `watchAddress`.
- Транслирует нажатия и отпускания клавиатуры (`W/S/↑/↓`, `A/D`, `←/→`, `Ctrl`, `Space`, `Shift`,
  `Esc`, `Enter`, `Tab`, `Backspace`, `0–9`, `Y`, `N`) в коды Doom; при потере фокуса автоматически
  добавляет release-события для всех удерживаемых клавиш.
- Методы `pause()`, `resume()`, `withCpu(...)`, `close()` позволяют безопасно останавливать поток
  и читать/править состояние ядра с EDT.
- *Изменение `cf03a2b` (`consoleTail()` и обработка останова):* при выходе из цикла из-за
  `stopReason()` (`EBREAK`/`ECALL`) метод `consoleTail()` читает до `65536` байт из `0x11000000`
  до первого нулевого байта, берёт последнюю непустую строку, печатает `"[Doom] " + status` в
  `System.err`, отправляет финальный `Snapshot` с этим статусом и обновляет заголовок окна.
  Аналогично при `RuntimeException` формируется `"Stopped • " + e.getMessage()`, выводится stack trace
  в `stderr` и отправляется финальный снимок.

== `DoomDevices` (`src/main/java/org/DoomDevices.java`, 193 строки)

Реализует `Kernel.Mmio` и `AutoCloseable`, перехватывая диапазон `(address & ~0x1fffL) == 0x20000000L`:
- *Аудио (8 команд `CMD`):* `1` `START_SFX(channel, ptr, len, vol | sep<<8)`, `2` `stopSfx`,
  `3` `updateSfx`, `4` `isSfxPlaying`, `5` `playMusic(ptr, len, loop)`, `6` `stopMusic`,
  `7` `setPaused`, `8` `setMusicVolume`.
- *Монотонные часы:* `elapsedMillis()` вычитает время на паузе (`pausedNanos`), сохраняя согласованность
  внутриигрового времени при паузе отладчика.
- *Хранилище (8 команд `CMD`):* `1` `open`, `2` `close`, `3` `read`, `4` `write`, `5` `lseek`,
  `6` `size`, `7` `unlink`, `8` `link`. Передача данных идёт чанками по *64 КиБ* (`IO_CHUNK = 65536`),
  ошибки записываются в `storeRegs[2]` (`ERRNO`), кроме `PASSTHROUGH = -2`. C-строки из памяти гостя
  читаются как `US_ASCII` (до 256 байт).

== `DoomAudio` (`src/main/java/org/DoomAudio.java`, 253 строки)

- *SFX-микшер:* 44 100 Гц (`MIX_RATE`), 16-бит стерео LE, 8 голосов (`CHANNELS = 8`), буфер
  `512` фреймов, отдельный daemon-поток `"Doom Audio"`. Декодирует DMX-заголовки; усиление каналов
  рассчитывается как `clampedVol * pan * 16384 / (127 * 255)` (~0.5 на голос для предотвращения
  клиппинга) с последующим ограничением к `[-32768, 32767]`.
- *MIDI-плеер:* `javax.sound.midi` (`Synthesizer` + `Sequencer` с перехватом `Receiver` для
  `CONTROL_CHANGE` CC7, масштабирующего громкость каналов по `musicVolume / 127`). При паузе
  `sequencer` и микшер останавливаются; `close()` аккуратно завершает поток (`join(500)`) и
  освобождает аудиолинию и MIDI-ресурсы.

== `DoomStorage` (`src/main/java/org/DoomStorage.java`, 189 строк)

- Корневой каталог по умолчанию: `~/.coreriscforge/doom-saves` (`defaultRoot()`).
- Таблица до `MAX_FILES = 8` открытых `FileChannel`, дескрипторы начинаются с `FIRST_FD = 10`.
- `resolve(...)` отрезает префикс пути по `/` или `\`, отклоняет пустые имена, `.`, `..` и
  `doom2.wad` (возвращает `PASSTHROUGH = -2`, чтобы гость читал WAD из встроенной памяти).
- Поддерживает флаги `O_WRONLY`, `O_RDWR`, `O_APPEND`, `O_CREAT`, `O_TRUNC` и коды ошибок
  `ENOENT = 2`, `EBADF = 9`, `EINVAL = 22`, `EMFILE = 24`.

== `DoomCheatSheet` (`src/main/java/org/DoomCheatSheet.java`, 196 строк)

Отдельное окно `JFrame` с таблицей из *28* переменных Doom (`ENTRIES`):
- `God / Noclip` (`0x01c0d7f0`), `Health (HUD)` (`0x01c0d74c`), `Health (live mo->hp)`
  (через указатель `0x01c0d720` со смещением `+0xa4`), `Armor` / `Armor type`,
  `Fire Rate` (`0x01c0d838`), 4 типа патронов, `Backpack`, 7 видов оружия, 3 ключ-карты,
  `Invuln`, `Berserk`, `Map (1–32)`, `Skill (0–4)`, `No Monsters`, `Fast Monsters`, `Level Time`.
- Изменения с UI помещаются в `ConcurrentLinkedQueue<Pending>` (поддержка десятичного и `0x...`
  форматов), замороженные значения хранятся в `LinkedHashMap<Long, Integer>`.
- На рабочем потоке `tick(cpu)` применяет правки и заморозку, `capture(cpu)` формирует `State`,
  а `applyState(state)` на EDT обновляет только изменившиеся ячейки без захвата `runLock`.

// ========================= ГЛАВА 5 =========================
= Изменения в `Debugger`, `README.md`, `DEMO.md` и `docs/diagrams/`

== Интеграция Doom в `Debugger.java` (`0075c99`, `cf03a2b`)

В `src/main/java/org/Debugger.java` внесено *+143 / -24* строк (167 затронутых):
- Кнопка `Demo` заменена на *`Doom`*; добавлены поля `doomPath` (по умолчанию
  `~/Downloads/doom-rv64-baremetal.elf` с fallback на `JFileChooser`), `session`, `cheatSheet`
  и `lastPc`.
- `button(panel, label, task, halt)` получил флаг `halt`: кнопки `View` и `PC` больше не ставят
  Doom на паузу; `Run` при открытой сессии вызывает `session.resume()`; `Open ELF / BIN` и
  `Reset / Apply` сначала вызывают `stopSession()` (закрывает `DoomCheatSheet` и `DoomDemo`).
- При запуске Doom выставляются флаг `M` (остальные сбрасываются), `base = 0`, `address = 10000000`,
  проверяется `cpu instanceof Kernel64 k64`, запускается `DoomDemo.launch(...)` и рядом открывается
  `DoomCheatSheet` с коллбеком перехода в просмотр памяти по клику.
- *`applySnapshot(DoomDemo.Snapshot s)`* обновляет метку `PC`, статус, таблицы 32 целых/FP
  регистров и 160 байт памяти из снимка. В коммите `cf03a2b` условие отбрасывания ослаблено с
  `!session.isRunning()` до `!session.isOpen() || !session.isRunning() && "Running".equals(s.status())`,
  чтобы финальный снимок при останове/ошибке гарантированно отобразился в отладчике.
- Добавлен `unsigned64(long)` для корректного hex-вывода старших 64-битных адресов; `showMemory()`
  и кнопка `PC` синхронизируются с `session.watch(...)` и `lastPc`.
- *(Примечание: старый приватный метод `demo()` остался в файле.)*

== Удаление `DEMO.md`, обновление `README.md` и добавление `docs/diagrams/`

- `DEMO.md` (13 строк, добавленный в `6d9a567`) удалён.
- В `README.md` добавлен раздел `## Diagrams` со ссылкой на `docs/diagrams/README.md`.
- В `docs/diagrams/` добавлены 8 файлов: `README.md` (66 строк), `architecture.dot` / `.svg` / `.png`,
  `classes.dot` / `.svg` / `.png` и `classes.puml` (228 строк).

#figure(
  image("diagrams/architecture.png", width: 62%),
  caption: [Диаграмма из `docs/diagrams/architecture.png`, добавленная в коммите `0075c99`.],
)

#figure(
  image("diagrams/classes.png", width: 96%),
  caption: [Диаграмма классов из `docs/diagrams/classes.png`, добавленная в коммите `0075c99`.],
)

#callout("Ограничение добавленных диаграмм", [
  В самих файлах `docs/diagrams/` зафиксировано, что они описывают *раннее* состояние проекта
  (когда незавершёнными считались `Kernel32`, `Register32`, `Console` и часть форматов).
  Актуальные изменения `Batch64`, `Jit64`, `Kernel.Mmio`, `Doom*` и унифицированного `KernelDebug`
  на этих изображениях не отражены.
], color: rgb("#b45309"), bg: rgb("#fffbeb"))

// ========================= ГЛАВА 6 =========================
= Новые и изменённые тесты (`6d9a567..5ff208f`)

Все три коммита поддерживают жёсткую проверку JaCoCo (`MISSEDCOUNT = 0` по строкам, ветвлениям
и методам). В тестах добавлено *1 154* строки и удалено *3*.

#table(
  columns: (4.9cm, 1.8cm, 1fr),
  [Тестовый файл], [Diff], [Проверяемые сценарии],
  [`coreforge/Batch64Test.java`], [A (+403)], [7 тестов: `arithmetic`, `transfer`, `control`, `mmioDispatch`, `jitCompilesAndMatchesReference`, `jitFaultAndSelfModifyingAndValidation`, `fallback` (включая `readPixels`/`readIndexedPixels`).],
  [`org/DoomDemoTest.java`], [A (+226)], [2 теста (`keyboard`, `renderAndLifecycle`), включая проверку `consoleTail()` и обработки останова с логом/исключением (`cf03a2b`).],
  [`org/DoomSupportTest.java`], [A (+338)], [3 теста: `storageLifecycle`, `audioMixerAndMidi`, `mmioDevicesEndToEnd` (`DoomStorage`, `DoomAudio`, `DoomDevices`, часы с паузой).],
  [`org/MainSmokeTest.java`], [M (+145 / -3)], [Добавлен тест `doomSessionCallbacks` и проверка отображения финального non-`Running` снимка в `Debugger.applySnapshot` (`cf03a2b`).],
  [`coreforge/ConsoleTest.java`], [M (+40)], [`supportsKernelDebugAndConsoleEquallyAcrossAllKernels`: единая проверка `getNumberPC()`, `dumpRegisters()`, `dumpMemory()` и `Console` на RV32, RV64 и RV128, включая `topByte = -1L` (`0xFFFFFFFFFFFFFFFF`) и переполнение диапазона (`5ff208f`).],
  [`.../invalid/RegistrationTest.java`], [M (+2)], [Проверка конфликта регистрации в обратном порядке `List.of("conflict", "RV32I")`.],
)

// ========================= ГЛАВА 7 =========================
#pagebreak()
= Полный перечень файлов в diff `6d9a567..5ff208f`

#table(
  columns: (0.7cm, 6.9cm, 2.2cm, 1fr),
  [Ст.], [Путь], [Строки], [Коммит],
  [D], [`DEMO.md`], [-13], [`0075c99`],
  [M], [`README.md`], [+5], [`0075c99`],
  [A], [`docs/diagrams/README.md`], [+66], [`0075c99`],
  [A], [`docs/diagrams/architecture.dot`], [+23], [`0075c99`],
  [A], [`docs/diagrams/architecture.png`], [bin 174 257 B], [`0075c99`],
  [A], [`docs/diagrams/architecture.svg`], [+139], [`0075c99`],
  [A], [`docs/diagrams/classes.dot`], [+36], [`0075c99`],
  [A], [`docs/diagrams/classes.png`], [bin 284 189 B], [`0075c99`],
  [A], [`docs/diagrams/classes.puml`], [+228], [`0075c99`],
  [A], [`docs/diagrams/classes.svg`], [+269], [`0075c99`],
  [A], [`src/main/java/coreforge/Batch64.java`], [+501], [`0075c99`],
  [A], [`src/main/java/coreforge/Jit64.java`], [+511], [`0075c99`],
  [M], [`src/main/java/coreforge/Kernel.java`], [+84 / -1], [`0075c99`, `5ff208f`],
  [M], [`src/main/java/coreforge/Kernel32.java`], [+2 / -58], [`5ff208f`],
  [M], [`src/main/java/coreforge/Program.java`], [+4 / -4], [`0075c99`],
  [M], [`src/main/java/org/Debugger.java`], [+143 / -24], [`0075c99`, `cf03a2b`],
  [A], [`src/main/java/org/DoomAudio.java`], [+253], [`0075c99`],
  [A], [`src/main/java/org/DoomCheatSheet.java`], [+196], [`0075c99`],
  [A], [`src/main/java/org/DoomDemo.java`], [+318], [`0075c99`, `cf03a2b`],
  [A], [`src/main/java/org/DoomDevices.java`], [+193], [`0075c99`],
  [A], [`src/main/java/org/DoomStorage.java`], [+189], [`0075c99`],
  [A], [`src/test/java/coreforge/Batch64Test.java`], [+403], [`0075c99`],
  [M], [`src/test/java/coreforge/ConsoleTest.java`], [+40], [`5ff208f`],
  [M], [`src/test/java/coreforge/commands/invalid/RegistrationTest.java`], [+2], [`0075c99`],
  [A], [`src/test/java/org/DoomDemoTest.java`], [+226], [`0075c99`, `cf03a2b`],
  [A], [`src/test/java/org/DoomSupportTest.java`], [+338], [`0075c99`],
  [M], [`src/test/java/org/MainSmokeTest.java`], [+145 / -3], [`0075c99`, `cf03a2b`],
)

// ========================= ДОПОЛНЕНИЕ =========================
#pagebreak()
#heading(numbering: none)[Дополнение: внешний патч `doom-rv64-mmio-v2` (вне git-diff)]

#callout("Примечание о происхождении данных", [
  Описанные ниже изменения относятся к *внешнему* гостевому ELF-образу (`doom-rv64-baremetal.elf`)
  и не входят в сам репозиторий CoreRiscForge или в git-diff `6d9a567..5ff208f`.
  Раздел добавлен справочно для полноты картины при запуске Freedoom Phase 2.
], color: rgb("#b45309"), bg: rgb("#fffbeb"))

#heading(level: 2, numbering: none)[Расширенная карта памяти гостевого образа Doom]

#table(
  columns: (5cm, 1fr),
  [Адрес], [Назначение],
  [`0x00010000..0x01C47BE0`], [Код, данные, WAD (`doom2.wad`) и `.bss` (включая переменные `DoomCheatSheet`).],
  [`0x01C47BE0..0x07F10000`], [Куча `malloc` и стек (вершина `__stack_top = 0x08010000`, 1 МиБ).],
  [`0x08020000..0x08021000`], [Трамплин RX с проверкой границы `R_CheckPlane` (патч `doom-rv64-mmio-v2`).],
  [`0x08100000..0x085D0000`], [Расширенные буферы рендерера: `visplanes[4096]`, `openings[524288]`, `drawsegs[8192]`, `vissprites[4096]`.],
)

#heading(level: 2, numbering: none)[Исправление переполнения `visplanes` (`doom-rv64-mmio-v2`)]

В исходном бинарнике `doom-rv64-mmio-v1` Freedoom Phase 2 падал с классической ошибкой ванильного
Doom: `R_DrawPlanes: visplane overflow (129)`. Релиз `doom-rv64-mmio-v2` (скрипт
`patch_doom_limits.py`) перенёс четыре статических массива рендерера в свободную память
`0x08100000..0x085D0000` (не сдвигая адреса `.bss`, на которые опирается `DoomCheatSheet`) и
добавил проверку переполнения в `R_CheckPlane`:

#table(
  columns: (3.2cm, 2.5cm, 2.9cm, 1fr),
  [Массив], [Ванильный лимит], [Новый лимит], [Новый диапазон адресов],
  [`visplanes`], [128], [*4 096* (32#sym.times)], [`0x08100000..0x08398000` (+ guard в `0x08020000`)],
  [`openings`], [20 480 shorts], [*524 288* shorts (25.6#sym.times)], [`0x08400000..0x08500000`],
  [`drawsegs`], [256], [*8 192* (32#sym.times)], [`0x08500000..0x08580000`],
  [`vissprites`], [128], [*4 096* (32#sym.times)], [`0x08580000..0x085D0000`],
)

