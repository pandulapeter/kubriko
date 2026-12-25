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

**Order:** sharing between projects, and custom Event
folders. Each is generated into ordinary Kotlin, as now: no runtime interpreter. All build on
how code is generated (`:creator:core`'s `actors.codegen`): a Block is one descriptor (`BlockKind`), its code a structured
`BlockCode` that names its imports and features, one emitter writes every Actor class, standalone or in a family
(`ActorClassEmitter`), and each kind of Event is a function of its own (`EventFunctions`). A custom Block is then one more member the
emitter writes; their commands go into `:creator:commands`.

## Custom Blocks

What custom Blocks are today (parameters, results, categories, local values, Kotlin bodies, and the shared ones) is in
`core/.../actors/CLAUDE.md`. What the plan still asks of them:

- **A sprite parameter:** waits for a Block that changes an Actor's sprite, which no Block does yet; a parameter may be
  every other kind (a key and a Scene as parameters only, which the key held condition and the go to Scene Block read).
- **Tested:** it lands with generator tests, `EveryBlockTypes` using it, and `GeneratedCodeGoldenTest` pinning it.
