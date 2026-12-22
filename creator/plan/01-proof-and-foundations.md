<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Proof and foundations

What has to hold before more is built on it. Every new feature is found, in its review, to have missed a rename, a delete, an
undo, or a usage of something older, and the AI's tool list has no room left. Both cost more with every feature added, and
`03-story.md` adds five new kinds of things to name (cast members, conversations, facts, beats, and saves), so both are put
right first.

Nothing here adds a feature to games. No other plan file's item starts before this file is done, except a bug found on
the way.

## Naming things once

A Block, condition, or value that names something of the project's (an Actor type, a Property, a state, a Timer, a
routine, a custom Block or Event, a Scene, a sound) is found today by a function written for that one place:
`BlockDefinition.actorTypeReferences` is seven lists added together, a rename has a branch for each, and what a delete
does to each is written where the delete is. A new place that names a type is right only if its author remembers every
one of them, and the reviews show they don't: most of what each finds is a rename, a delete, an undo, or a usage that
missed the new place, or the new thing missed by an old place.

- **One traversal of references** in the model, beside `withValues`: every place that names something declares it once,
  as what it names (the kind and the name, with the owner a state, Timer, routine, or custom Block needs) and what a
  delete does there (leaves it unchosen, takes the Block or the check with it, drops it from a list, or keeps the delete
  from happening). Reading the references, renaming, deleting, the usages (`RelationSubject`, `ProjectReferences`), the health
  check for a name nothing has, and the relations the AI is told are each written once on top of it, for every kind. The
  per-place functions (`measuredActorTypes`, `stateCheckedActorTypes`, `seenActorTypes`, `sightBlockingActorTypes`,
  `timedActorTypes`, `sensedActorTypes`, `placeActorTypes`, `otherStateChecks`, `unchoosingGoneRoutines`, and their
  kind) go, and so does each plain name's own rename branch.
- **Every kind is a kind:** routines, Markers, rule groups, custom Block categories, and local values join the ones
  `RelationSubject` knows, each either followed like the rest or saying in one place why it isn't (a Marker is named by
  a text value, as an Actor's name is).
- **Where a name lives** is part of it, so no carrier is forgotten either: the type's own Events, its children's and
  parent's, a Manager type, the shared custom Blocks (`project`), a custom Event's parameters, the values Scenes save,
  Kotlin Blocks and Kotlin bodies (`KotlinIdentifiers`), and the screenplay's pages (`mentionedIn`).
- **A new kind costs one entry.** Adding a kind of thing to name is its entry and its owner rule; adding a place that
  names one is one declaration. `03-story.md`'s cast members, conversations, facts, and beats are the proof: each lands
  as a kind, with no rename, delete, usage, or health code of its own.
- **Undo that can't be wrong.** A command whose inverse is worked out by hand can lose what the command didn't think of
  (a removed Event's undo once lost its state and local values). Every command changing a type, a custom Event, or a
  Scene keeps what it replaced and puts that back (`ReplaceTypes`, `ReplaceScenes`), unless a test shows that costs too
  much for a change made while typing or dragging, which keeps its own inverse and joins the matrix below. The matrix
  holds a Property renamed onto a name whose removed Property's values the Scenes still keep (`EditPropertyTest`).
- **The matrix test** (`EveryReference`, a fixture beside `EveryBlockTypes`), made from the traversal rather than
  written by hand, so it grows by itself: for every kind and every place that can name it, in every carrier, a rename is
  followed and its undo leaves every file byte for byte as it was; a delete does what the place declares and its undo
  the same; find usages lists the place; the health checks report it once the name is gone by hand; and the project
  still generates. A place the fixture doesn't use fails the test by name, as
  `theIntegrationProjectUsesEveryBlockAndCondition` does for Blocks. Every `WriteCommand` joins a second one: applied to
  the fixture and undone, the files are as they were.
- **Done when** the references of today's features go through it with the tests that pin them unchanged, and the review
  of the next feature built on it finds nothing about a rename, a delete, an undo, or a usage.

## The AI's tools

Agents work on the project's files, and a command is a tool only for what files can't do (`../CLAUDE.md` → Principle 5,
the commands package's `CLAUDE.md`). The tool list is nonetheless at its budget (`TokenBudgetTest`), a rename that
follows references is a tool for some kinds and not for others (`rename_state` is, `rename_routine` isn't, for want of
room).

- **One rule for what is a tool,** written into the commands package's `CLAUDE.md` and checked by `CommandRegistryTest`:
  what runs or reads the game (build, play, the game tools), what needs Creator's knowledge (the checks, the Kubriko
  API, usages), what asks the user, what changes files an agent can't edit as text (sprites, sounds), and a change that
  has to follow references across files. Everything else is the files, described where they are defined
  (`@Description`).
- **One tool per verb, for every kind.** With references named once (above), `rename`, `delete`, and a usages tool (`find_usages`, new) each
  take the kind and the name, in place of a tool per kind of thing. The commands stay one per kind, since the UI and undo
  name them; the tools are generated from the kinds, so a new kind costs the list nothing. The same for moving into
  folders.
- **What the agent changed in the files is held to the same rules:** `check_project` reports a name that names nothing
  after a turn renamed or deleted in the files, saying which tool would have followed it, and an eval request
  (`EvalSet`) renames something used in five places.
- **Eval requests for what exists:** `EvalSet` gains requests naming an Actor, giving a new Actor's values, acting on the
  other Actor, changing a list, and using states, tried by `EvalSetLiveTest` with the next live run.
- **The budget** is lowered to what the list then takes plus room for the tools the plans still add (the rehearsals' run
  and results, the debugger's game tools, entry points' play), each named in `TokenBudgetTest` with its share, so the
  next one that doesn't fit is noticed when it is planned.

## Order

Naming things once, with its matrix test, then the AI's tools, since one tool per verb is built on it.
