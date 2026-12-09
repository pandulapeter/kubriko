<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Kubriko Creator: plan

Only future work lives here; once something is implemented, it is deleted from these files, and the `CLAUDE.md` files of the
packages it changed gain only the rules it introduces that the code can't show. Each topic has a file of its own, so a session only needs the one it works on.

Finishing an item takes one more step before the next starts: run `/code-review` on the item's commits (`git log` from where it
started), fix what it finds in commits of their own, verify it with unit tests first and with an end-to-end scenario only where
`../CLAUDE.md` → Running and testing asks for one (never leaving a check to the user), and only then delete the item here. A file
left with no items is deleted too, and `python3 .github/scripts/renumber_creator_plans.py` (from the repository's root) then
numbers the rest again and rewrites every reference to them, in the same commit; given the files' names without their numbers
(`blocks git`), it puts those first in that order instead, which is how the roadmap is reordered. The review checks the change against
`../CLAUDE.md` → Definition of done, so what a whole-codebase sweep would find later is found while the item is fresh.

[HANDOVER.md](HANDOVER.md) is where the last session stopped: start there.

## Roadmap, in order

**What the order serves:** Creator becoming the editor Tesselar's gameplay is written in, and then the only tool its
development needs, while staying a tool for any game. So what lets mechanics, characters, and a story be written close to
how a person would say them comes first (2 and 3), each part proven on a small game made from the template before Tesselar
uses it (8), and nothing is added that only Tesselar could use: what is particular to a game stays that game's Kotlin, given
sentences of its own. Installers, export, and the beginner's templates and demo games follow, since Creator isn't published
before these plans are done. Ahead of all of it comes what everything else is built on (1): generated code run by tests
and played as a game, one way of naming things that every rename, delete, and usage goes through, and an AI tool list
with room in it. Until its part on the AI's tools is done, no plan item adds a tool: the command, its files described for
the AI, and a line in the digest are what an addition lands with.

The files are numbered in the order they are worked on, and each depends only on the files before it, so every item of a file can be
done once the session reaches it. An item that turns out to wait for later work moves to the file it waits for, never staying behind
in an earlier one, and an item that waits for something outside this repository (a protocol, a vendor, a release) is listed under
its file's Waiting on others. Inside a file, its Order section says what comes first. A file left with only what waits on others
loses its number and moves to Waiting below, and the rest are numbered again, since nothing in it can be worked on until what it
waits for happens.

1. [Proof and foundations](01-proof-and-foundations.md) - generated code run by tests, the Village
   fixture played, a benchmark of hundreds of Actors, one model of what names what, and the AI's tools within their budget.
2. [Gameplay in words](02-gameplay-in-words.md) - the state shown while playing, getting around obstacles, reading and
   typing a type as a page of sentences, sleeping far off screen, and Actors made by the game itself.
3. [Story](03-story.md) - the cast, conversations written like a script, storylines made of beats, saved progress, and
   starting a game from any beat.
4. [Reuse and bigger games](04-reuse-and-traits.md) - turning Blocks into a custom Block, custom Blocks shared between projects,
   custom Event folders, and Actors kept between Scenes.
5. [Project upkeep](05-project-upkeep.md) - multi-module projects, games with Kubriko instances of their own, every entry
   point (IntelliJ's run configurations included), opting existing projects in, Kubriko versions, and incremental builds.
6. [Kotlin in Creator](06-kotlin-in-creator.md) - the code editor, the links between Blocks and Kotlin, tuning values while
   the game plays, and the AI working on hand-written Kotlin.
7. [Rehearsals](07-rehearsals.md) - automated tests: the ones a project already has found, listed, and run with one click,
   the project's own rehearsals on the game test kit, and the AI writing and keeping them.
8. [Tesselar's gameplay in Creator](08-tesselar-gameplay.md) - Tesselar opened as a Creator project, its Kotlin mechanics
   given sentences, its characters, animals, and enemies moved onto states, rules, and routines one species at a time, and
   its first storyline.
9. [Version control](09-git.md) - change markers, restoring, checkpoints, nested repositories, branches, remotes, cloning, and
   conflicts.
10. [Debugger](10-debugger.md) - pausing, stepping, and slowing the game for the user and the AI, the debug agent and its panels, other
   targets, and retiring the debug menu.
11. [Tesselar in Creator](11-tesselar.md) - every target played, its model and region editors hosted through the asset editor
    extension point, and its rendering on the engine's batched looks.
12. [Installing Creator](12-installing-creator.md) - first-run setup that downloads the JDK, Gradle, and the Android SDK with progress,
    a new Android emulator from Play's menu, installers, and updates.
13. [Export](13-export.md) - release builds stripped of Creator, editions, Release, Icons, and Signing settings, exports for every
    target, Play on an iOS device, and the check that all of Tesselar's development is done in Creator.
14. [Traits and templates](14-traits-and-templates.md) - Kubriko's Traits as settings of an Actor type, and the platformer,
    top-down, and village templates.
15. [Demo games](15-demo-games.md) - five bundled games of increasing complexity, each built entirely in Creator, improving Creator
    wherever it falls short.
16. [Later](16-later.md) - what waits for demand, a decision, or the benchmarks.

## Waiting

Files holding only what waits for something outside this repository. One gets a number again, in the place its dependencies
allow, once something in it can be worked on.

- [AI assistant](ai-assistant.md) - what waits on ACP, the Kotlin SDK, and vendors.

## Structure

Each item's code goes into the lowest of Creator's modules that can hold it (`../CLAUDE.md` → Modules): the model, code
generation, and project files in `:creator:core`, a command in `:creator:commands`, the open project's wiring in
`:creator:workspace` (with every change routed through `ProjectChanges`), and screen state in a tested holder such as
`WorkspaceUiState` rather than in a Composable.

## Vision

A beginner downloads one installer, picks a template, and has a running game in minutes, without knowing Gradle, Kotlin Multiplatform, or
IntelliJ, building behavior visually or by asking Claude, and seeing every change as readable Events and Blocks. An experienced
developer's large game (Tesselar) is made there from start to finish: what its characters do and how its story goes are read
and changed in words, by people who never open its code, while its graphics and the mechanics underneath stay hand-written
Kotlin, edited in the same window. The project is always a plain Gradle project that builds in IntelliJ exactly as if written
by hand.

**Non-goals:** a general Kotlin IDE (Creator covers what working on a Kubriko game takes, and the project opens in IntelliJ
at any time); a scripting language or runtime interpreter (gameplay is always compiled Kotlin, and the sentences are a way
of showing and entering Blocks, never files of text that are parsed); GameMaker file
compatibility or a copy of its look, icons, or action set; running Creator itself on mobile or the web.

**Three reference projects keep the design honest:** a beginner game built only from Blocks (the Getting started paddle game, and the
Breakout in `~/Projects/breakout`), the Village fixture, a small game with characters and a story made from the template
(`01-proof-and-foundations.md`), and Tesselar (`08-tesselar-gameplay.md`, `11-tesselar.md`). The principles every plan keeps are in
`../CLAUDE.md`, and who owns which project file in `../core/.../project/CLAUDE.md`.

## Terminology

| Kubriko Creator | Kubriko code | GameMaker 6.1 |
|---|---|---|
| Actor type | A class implementing `Actor` | Object |
| Actor | An instance placed in a Scene | Instance |
| Event | A Trait callback (`update`, `onCollisionDetected`, …) | Event |
| Block | One generated statement inside an Event | Action |
| Custom Block | A generated Kotlin function: Blocks (or a Kotlin body) with parameters and a result | Script |
| Word | A hand-written Kotlin function, property, or open function with a sentence: a Block, value, condition, or Event of the project's own | An extension |
| State | One of an Actor type's named states, chosen by its rules | A state variable and a switch |
| Routine | Blocks that take time, generated as a step counter | Alarms and a state variable |
| Cast member | One particular Actor the story names | (none) |
| Conversation | Lines and choices, generated as a function | (none) |
| Beat | A step of a storyline, in a Story Manager type | (none) |
| Custom Event | A generated function that calls every type's handler for it, with parameters | User event |
| Kotlin Block | A verbatim Kotlin snippet | "Execute code" |
| Manager type | A class extending `Manager`: game-wide state and logic | Global variables, or a controller object |
| Property | An `@Exposed` property (or a Manager's `var`) | Variable |
| Rehearsal | A Kotlin test (`rehearse { }`) playing the game without a window | (none) |
| Scene | A serialized JSON scene file | Room |
| Screenplay | The game's design documents: Markdown pages in `screenplay/` | (none; a design document) |
| Timer | Two `Long` fields counting down | Alarm |

Our own names, icons, and wording throughout; "inspired by GameMaker" is a factual credit, not branding.

## Risks

- **Maintenance:** every Kotlin, Gradle, AGP, Compose, and Android SDK bump can break Creator; the integration test builds every template.
- **Compile times** slow the edit-play loop; the build benchmark (`benchmark/CreatorBuildBenchmarkTest`) measures every change to them.
- **Session protocol drift** across Kubriko versions; it is versioned and checked.
- **AI cost and privacy:** users pay for their own usage and send project files to the API; the UI says so.
- **Agent churn:** the ACP adapters release often and ACP v2 is still a draft; agent versions are pinned to the registry's, and the panel
  needs Node.js for npx agents.

## Open questions

1. The oldest Kubriko version Creator supports for projects that aren't opted in (sessions work from 0.7.4; opted-in projects are raised to
   Creator's own version, `../core/.../project/CLAUDE.md`).
2. Whether the Showcase should become editable in Creator.
3. Whether web export should offer one-click hosting.
4. Whether a free, MPL-2.0 desktop app hosting Claude Code over ACP (as Android Studio does) has to accept Anthropic's Commercial Terms
   itself. The terms now allow users to sign in to a hosted, unmodified Claude Code with their own subscription, so this is asked before
   release, not before building: ask Anthropic (Claude Code's Legal and compliance page points to sales), naming Android Studio, Zed,
   and JetBrains IDEs, which host the same adapter, as the precedent.
5. What story Tesselar tells: its first storyline (`08-tesselar-gameplay.md`) only proves the tools, and the rest is the
   user's to write in its screenplay.
6. Whether the Kubriko library's own documentation should recommend the `screenplay/` folder to games written without Creator.
