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
`11-traits-and-templates.md`.
Every addition lands with its command, its files described for the AI (`@Description`), a line in the digest, a tool only by
the commands package's `CLAUDE.md` → What is a tool, generator tests, and a case in the integration test's every-Block types, as every
Block does (the actors package's `CLAUDE.md`).

**Order:** shared custom Blocks' leftovers first, then Placement, sharing between projects, and custom Event
folders. Each is generated into ordinary Kotlin, as now: no runtime interpreter. All build on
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
- **Placement:** a custom Block can be given another Actor, but not the edge an Actor touched, so a Block that needs it (Bounce off
  the edge) is a comment inside one, and can't be turned into one. Such a custom Block could carry what its Blocks need, as it
  carries its other Actor (the union of their `PlacementProblem`s), so the Palette offers it only where it compiles, and its
  function is handed the edge.
- **Tested:** each of the above lands with generator tests, `EveryBlockTypes` using it, and `GeneratedCodeGoldenTest` pinning it.

**Sharing between projects:** "Add to my Blocks" copies a project custom Block (and its Kotlin body) into a library in Creator's
settings folder, which every project's Palette offers in a My Blocks category; using one copies it into the project, so a project
never depends on anything outside its folder and builds in IntelliJ as before. Only a custom Block that names nothing of its project
(no type, Manager, sound, sprite, or Scene of its own, which become parameters first) can be added, and each copy remembers the
version it came from, so a newer one in the library is offered as a diff, never applied silently. A shared collection beyond the
user's own (bundled with Creator, or from others) waits for demand (`13-later.md`).

## Custom Events

What custom Events are today is in `core/.../actors/CLAUDE.md`. What the plan still asks of them:

- **Folders:** custom Events sit in no folder; once a project has more than a handful, the editor's list wants folders like a
  type's, moved by the `rename` tool.
