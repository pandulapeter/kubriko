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

- **Understanding code:** go to a declaration, find usages, rename, completion, and errors while typing, through a Kotlin
  language server (`kotlin-lsp`) downloaded on first use like the other tools, running against the Gradle model Creator already fetches. Find out first how it holds up on
  Tesselar's module graph and what it costs in memory beside a build; where it falls short, the editor still edits,
  highlights, and shows the compiler's errors.
- **The project's formatting:** format on save through the project's own formatter where its build has one (Spotless,
  ktlint), found from the Gradle model, never one of Creator's own.
- **Every file changed from the sidebar:** the Kotlin and other files it lists offer a new file, renaming, and deleting there, and
  are found by Search too.

## Between Blocks and Kotlin

- A Kotlin Block opens in the code editor with the Event's values in scope.
- **"Make this a word":** on a function in the editor, add its sentence and see the Block it makes before saving.
- **From a Kotlin Block to a word:** a Kotlin Block used more than once is offered as a function with a sentence in the
  project's own sources, replacing each use, in one undo step.

## Trying a change

- **While the game plays**, a saved Kotlin change reloads as a Block change does (`GameReloader`), so tuning a shader
  or a drawing function is: change a number, save, look.
- **Tuning values:** a top-level or `object` `var` marked for it in Kotlin (an annotation of `tool-creator-api`, as the
  words are; never a `const val`, which Kotlin inlines, so the word reader refuses the annotation on one) shows as a slider
  or color beside the running game, is set by the session on the game's tick thread between ticks, and is written back to
  its line when kept. This is how the graphics stay Kotlin and are still edited without typing. Tested with the session's
  unit tests and a round trip of the written-back line.

## The AI and hand-written Kotlin

Agents already read and edit every file with their own tools, under the turn's Keep and Undo. What a project with Kotlin of
its own still needs from them:

- **After a change** to Kotlin the assistant builds and reads the compiler's errors (the system prompt and `check_project`
  say so) before it says it is done.
- **The project's rules:** for agents that don't load them themselves (`AgentProfile`; Claude Agent does), every
  `CLAUDE.md` and `AGENTS.md` on the way from a file to the project's root is given to the assistant with that file, tested
  over `FakeAgent`, so a module's own rules (Tesselar's renderer and gameplay notes) reach it when it works there,
  and it is told to keep them in step with what it changes.
- **The ladder:** the system prompt keeps Blocks first for what a type does, a word for mechanics Blocks call, and Kotlin
  for drawing, UI, and performance-critical code, and says that Kotlin called every frame follows the engine's
  no-allocation rules. `EvalSet` gains requests on a fixture with Kotlin of its own ("make the water darker at night",
  "the guard's new behavior needs to know whether the road is blocked").

## Order

The other text files in the sidebar first, then the AI's rules, then the links between Blocks and Kotlin, the
language server, formatting, and tuning values.
