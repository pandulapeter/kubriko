<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Kotlin in Creator

A game's graphics, its UI, and the mechanics behind its own words (`core/.../actors/CLAUDE.md`) are Kotlin, and a project like
Tesselar is mostly that: its renderer alone is tens of thousands of lines. Working on such a game entirely in Creator means
reading, changing, and understanding that Kotlin there, for the user and for the AI. The project stays a plain Gradle
project that opens in IntelliJ, and Creator doesn't try to be a general Kotlin IDE: it covers what working on a Kubriko
game takes.

## The code editor

- **Typing in large files:** a typed character takes about 14 ms in a file of 500 lines, but 80 ms in one of 2,000 and a third of a
  second in one of 5,000 (`CodeEditorBenchmarkTest`), and Tesselar has a file of 266,000 characters. Find out first
  how much of it is the coloring and how much Compose laying out the whole text again, then bring a character below a frame at
  5,000 lines; `CodeFiles.MAXIMUM_LENGTH` follows what is measured then.
- **Understanding code:** go to a declaration, find usages, rename, completion, and errors while typing, through a Kotlin
  language server (`kotlin-lsp`) downloaded on first use like the other tools, running against the Gradle model Creator already fetches. Find out first how it holds up on
  Tesselar's module graph and what it costs in memory beside a build; where it falls short, the editor still edits,
  highlights, and shows the compiler's errors.
- **The project's formatting:** format on save through the project's own formatter where its build has one (Spotless,
  ktlint), found from the Gradle model, never one of Creator's own.

## Between Blocks and Kotlin

- **From a Kotlin Block to a word:** a Kotlin Block used more than once is offered as a function with a sentence in the
  project's own sources, replacing each use, in one undo step.

## Trying a change

- **Tuning values:** a top-level or `object` `var` marked for it in Kotlin (an annotation of `tool-creator-api`, as the
  words are; never a `const val`, which Kotlin inlines, so the word reader refuses the annotation on one) shows as a slider
  or color beside the running game, is set by the session on the game's tick thread between ticks, and is written back to
  its line when kept. This is how the graphics stay Kotlin and are still edited without typing. Tested with the session's
  unit tests and a round trip of the written-back line.

## Order

Typing in large files first, then the rest of the links between Blocks and Kotlin, then the language server, formatting, and tuning values.
