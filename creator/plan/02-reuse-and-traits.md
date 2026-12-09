<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Reuse and bigger games

What GameMaker had for games past a few objects: parent objects and scripts. Without them, 20 enemy types are 20 copies of the
same Blocks, and a growing game leaves Creator for Kotlin. What gameplay in words was built on (custom Blocks, custom Events,
and parent types) exists; this is what is left of it. Kubriko's Traits and the templates built on them are
`14-traits-and-templates.md`.
Every addition lands with its command, its files described for the AI (`@Description`), a line in the digest, a tool only by
`01-proof-and-foundations.md` → The AI's tools, generator tests, and a case in the integration test's every-Block types, as every
Block does (the actors package's `CLAUDE.md`).

**Order:** Placement and Turn into a Block first, then shared custom Blocks' leftovers, sharing between projects, custom Event
folders, and keeping Actors between Scenes. Each is generated into ordinary Kotlin, as now: no runtime interpreter. All build on
how code is generated (`:creator:core`'s `actors.codegen`): a Block is one descriptor (`BlockKind`), its code a structured
`BlockCode` that names its imports and features, one emitter writes every Actor class, standalone or in a family
(`ActorClassEmitter`), and each kind of Event is a function of its own (`EventFunctions`). A custom Block is then one more member the
emitter writes; their commands go into `:creator:commands`.

## Custom Blocks

What custom Blocks are today (parameters, results, categories, local values, Kotlin bodies, and the shared ones) is in
`core/.../actors/CLAUDE.md`. What the plan still asks of them:

- **Shared custom Blocks, what is left:**
  - **Timers:** a Timer named in a shared custom Block is declared in every type calling it, generated beside the type's own;
    a type with its own Timer of that name refuses the call, naming both.
  - **Kotlin bodies:** generated as an extension of an interface (`ProjectActor`) every block-built Actor class implements,
    exposing only what every type has (its body and its Scene's Managers); weigh this against an extension per calling class
    before building.
  - **The sidebar** lists each shared custom Block as a row of its own under the Actor types group, opening on that Block, as a
    type's custom Blocks open.
- **A sprite parameter:** waits for a Block that changes an Actor's sprite, which no Block does yet; a parameter may be
  every other kind (a key and a Scene as parameters only, which the key held condition and the go to Scene Block read).
- **Placement:** today a Block that needs what only one Event knows (`other`, the edge) is a comment inside a custom Block,
  as in any other Event it doesn't belong to. A custom Block whose Blocks only work in some Events could instead carry the
  union of their `PlacementProblem`s, so the Palette offers it only where it compiles.
- **From existing Blocks:** "Turn into a Block" on a selected run of Blocks (the editor's multi-select) moves them into a new custom
  Block, offers the values the user picks as parameters, and offers to replace the same run wherever else it appears, in one undo
  step. "Put the Blocks back" reverses it at one call or every one.
- **The AI:** when it writes Kotlin it writes a Kotlin body with parameters and a test rather than a Kotlin Block, unless the code
  is used once. `EvalSet` gains requests that should end in a custom Block ("make all three enemies explode the same way") and one
  that should end in a Kotlin body rather than a Kotlin Block (tried by `EvalSetLiveTest` once a live run can be spent on it).
- **Tested:** each of the above lands with generator tests, `EveryBlockTypes` using it, and `GeneratedCodeGoldenTest` pinning it.

**Sharing between projects:** "Add to my Blocks" copies a project custom Block (and its Kotlin body) into a library in Creator's
settings folder, which every project's Palette offers in a My Blocks category; using one copies it into the project, so a project
never depends on anything outside its folder and builds in IntelliJ as before. Only a custom Block that names nothing of its project
(no type, Manager, sound, sprite, or Scene of its own, which become parameters first) can be added, and each copy remembers the
version it came from, so a newer one in the library is offered as a diff, never applied silently. A shared collection beyond the
user's own (bundled with Creator, or from others) waits for demand (`16-later.md`).

## Custom Events

What custom Events are today is in `core/.../actors/CLAUDE.md`. What the plan still asks of them:

- **Folders:** custom Events sit in no folder; once a project has more than a handful, the editor's list wants folders like a
  type's, moved by the one folder move of `01-proof-and-foundations.md` → The AI's tools.

## More for bigger games

- **Keeping Actors between Scenes:** an Actor type setting, "Stays when the Scene changes" (GameMaker's persistent objects).
  - goToScene and Restart Scene keep its Actors, as Managers' Actors are kept (`GeneratedScenes`). Their state, routine,
    Timers, and Properties carry on.
  - A Scene that places Actors of such a type places them only while none of that type is in the game, so going back to the
    first Scene never makes a second player.
  - A Remove Block removes them as any Actor. A cast member (`04-story.md`) of such a type moves with them.
  - Tested by behavior tests going to a Scene and back, with a routine running across the change.
