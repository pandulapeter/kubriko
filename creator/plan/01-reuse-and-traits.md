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
same Blocks, and a growing game leaves Creator for Kotlin. It comes first because everything that lets gameplay be written in
words (`02-gameplay-in-words.md`, `03-story.md`) is built from it; Kubriko's Traits and the templates built on them are
`13-traits-and-templates.md`.
Every addition lands with its command, AI tool, generator tests, and a case in the integration test's every-Block types, as every
Block does (the actors package's `CLAUDE.md`).

**Order:** other Actors' Properties and acting on many Actors, the named Actor, creating with values, lists, and the rest of the parent
types. Turning Blocks into a custom Block, sharing between projects, and keeping Actors between Scenes come after
`03-story.md`, since no gameplay waits for them. Each is generated into ordinary Kotlin, as now: no runtime interpreter. Both
build on how code is generated (`:creator:core`'s `actors.codegen`): a Block is one descriptor (`BlockKind`), its code a structured
`BlockCode` that names its imports and features, one emitter writes every Actor class, standalone or in a family
(`ActorClassEmitter`), and each kind of Event is a function of its own (`EventFunctions`). A custom Block is then one more member the
emitter writes; their commands go into `:creator:commands`.

## Parent Actor types

What parent Actor types (`ActorTypeFamily`, `set_parent`) still lack:

- **"Only a parent":** a toggle for a type that is never placed (left out of the sidebar drag and the Scene editor's placing) and
  never created by addActor; addActor of a parent otherwise creates the parent itself.
- **Inherited initial values from the editor:** today changing one takes adding a Property of the same name and kind; the inherited
  row should offer it directly, with "back to the parent's".
- **Appearance:** a child inherits its parent's shape, color, size, and sprite until it sets its own (today it always has its own).
- **Deleting a parent** is rejected while it has children; offer instead to copy what they inherit into them.
- **Other Actors' Properties:** once Blocks can read another Actor's Property (`other.hp`), a parent's work for every child, and
  counting Actors of a type includes children.

## Custom Blocks

Custom Blocks on Actor types and Manager types exist (a `customBlock` Event with parameters, called by `callBlock`; see
`core/.../actors/CLAUDE.md`), with number, text, toggle, and color parameters, families replacing them, recursion refused,
renames, deletes, usages, and their commands, and each reads as a sentence of its own, with its parameters as fields, in a
palette category (one of the palette's, or the project's own) with an icon, and may work out a number, text, or toggle
result (ended by a Result Block), which number and text values and a condition read. Every Event has local values too
(`set_local_value`), a parameter may be a number, text, toggle, color, Actor type, sound, music, Scene, or key, and a custom
Block of a type in no family may be written in Kotlin (`set_custom_block_kotlin_body`). What the plan still asks of them:

- **Shared custom Blocks, what is left:** they exist (`.kubriko/blocks`, generated into each Actor type calling one, edited
  through the Actor types group's "Shared custom Blocks" row and the `project` stand-in; see `actors/CLAUDE.md`). Still
  refused in them: timers (each calling type would need its own) and Kotlin bodies (an extension of every calling class,
  or of an interface they all implement). The sidebar opens them as one page rather than listing each, and
  `find_usages` / `get_relations` don't take `project` yet.
- **A sprite parameter:** waits for a Block that changes an Actor's sprite, which no Block does yet; a parameter may be
  every other kind (a key and a Scene as parameters only, which the key held condition and the go to Scene Block read).
- **Placement:** today a Block that needs what only one Event knows (`other`, the edge) is a comment inside a custom Block,
  as in any other Event it doesn't belong to. A custom Block whose Blocks only work in some Events could instead carry the
  union of their `PlacementProblem`s, so the Palette offers it only where it compiles.
- **From existing Blocks:** "Turn into a Block" on a selected run of Blocks (the editor's multi-select) moves them into a new custom
  Block, offers the values the user picks as parameters, and offers to replace the same run wherever else it appears, in one undo
  step. "Put the Blocks back" reverses it at one call or every one.
- **The AI:** the digest names the shared custom Blocks (done). When it writes Kotlin it writes a Kotlin body with parameters and a test rather than a Kotlin Block, unless the code is used once.
  `EvalSet` gains requests that should end in a custom Block ("make all three enemies explode the same way") and one that should
  end in a Kotlin body rather than a Kotlin Block (recorded by `EvalSetLiveTest` once a live run can be spent on it).
- **Tested:** each of the above lands with generator tests, `EveryBlockTypes` using it, and `GeneratedCodeGoldenTest` pinning it.

**Sharing between projects:** "Add to my Blocks" copies a project custom Block (and its Kotlin body) into a library in Creator's
settings folder, which every project's Palette offers in a My Blocks category; using one copies it into the project, so a project
never depends on anything outside its folder and builds in IntelliJ as before. Only a custom Block that names nothing of its project
(no type, Manager, sound, sprite, or Scene of its own, which become parameters first) can be added, and each copy remembers the
version it came from, so a newer one in the library is offered as a diff, never applied silently. A shared collection beyond the
user's own (bundled with Creator, or from others) waits for demand (`15-later.md`).

## Custom Events

Custom Events exist (`.kubriko/events`, a Send Block, a `customEvent` Event on any type, generated allocation-free delivery,
loops refused, their commands, editor, health findings, and quick open; see `core/.../actors/CLAUDE.md`). What the plan
still asks of them:

- **Folders:** custom Events sit in no folder; once a project has more than a handful, the editor's list wants folders like a
  type's, with a move tool for the AI.
- **The sender as a target:** "Remove the other Actor", "Bounce off it", and "Move towards" work only in a collision Event
  (`BlockKind.onlyIn`); a custom Event with a sender reaches it as `other` too, so those Blocks should take it there.
- **Delivering to a type:** a Send to the Actors of a type walks every Actor with a type check; once the by-type lists exist
  (`02-gameplay-in-words.md` → Moving, sensing, and reacting), it walks only those.

## More for bigger games

- **Acting on many Actors:** "For each Actor of a type" (GameMaker's `with`), running Blocks with that Actor as `other`; "the
  nearest", "a random", and "the one named" Actor of a type as Block targets.
- **List Properties:** lists of numbers or texts (an inventory, a path), with Blocks to add, remove, read, and count; maps later.
- **Keeping Actors between Scenes:** a "persistent" Trait (GameMaker's persistent objects): the Actor survives goToScene
  (`GeneratedScenes` keeps it like Managers' Actors).
- **The named Actor:** a user-facing name per placed Actor (`Identifiable`), set in the Scene editor's inspector, that Blocks
  can refer to ("the Actor named Gate"); the Actor's ID stays internal and stable when the name changes. The cast
  (`03-story.md`) builds on it.
- **Creating with values:** addActor that sets the new Actor's Properties.
