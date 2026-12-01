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

**Order:** custom Blocks (the sentence, results, local values, more parameter kinds, in the project, then Kotlin bodies, which
`02-gameplay-in-words.md` → The project's own words widens), then custom Events (which take custom Blocks' parameters), then
other Actors' Properties and acting on many Actors, the named Actor, creating with values, lists, and the rest of the parent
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
renames, deletes, usages, and their commands. What the plan still asks of them:

- **In the project:** `.kubriko/blocks/<Name>.json` (Creator-owned, committed), for any Actor type: it acts on the Actor running
  it through what every generated Actor has (position, velocity, size, look, removal, which a generated interface every type
  implements gives it) and on Managers' Properties. What a type keeps for itself reaches it through a parameter or a
  function on that type. Generated into `GeneratedBlocks.kt` as top-level functions with that interface as their receiver.
- **The sentence:** each has one, with its parameters as fields ("Shake the camera by {strength} for {seconds} seconds"), a
  Palette category (one of the built-in ones, or the project's own), and an icon, so a custom Block reads like the rest; today
  every one is in the Custom Blocks category, shown by its name.
- **More parameter kinds:** key, sound, sprite, Actor type, and Scene (an Actor type or Scene as the generated ID), each with
  a default.
- **Results:** a number, text, or toggle result, ended by a "Result" Block. A number or text result is one more source of the shared
  value type ("the distance to the Player"), and a toggle result a Condition ("If it is on the ground"), so a check written once
  is used everywhere.
- **Local values:** temporary number, text, and toggle values inside one Event or custom Block (generated as local `var`s), for
  calculations that don't belong in a Property.
- **A Kotlin body** as the escape hatch: one function in the project's own sources
  (`src/commonMain/kotlin/<package>/blocks/<Name>.kt`, a row of `../CLAUDE.md` → Files and ownership: Shared, written by its
  command and then the user's), whose signature Creator writes from the parameters and keeps in step on a rename, and which the
  generated call reaches. A `return` in a Kotlin Block ends the custom Block it sits in, as it ends an Event today.
- **Placement:** today a Block that needs what only one Event knows (`other`, the edge) is a comment inside a custom Block,
  as in any other Event it doesn't belong to. A custom Block whose Blocks only work in some Events could instead carry the
  union of their `PlacementProblem`s, so the Palette offers it only where it compiles.
- **From existing Blocks:** "Turn into a Block" on a selected run of Blocks (the editor's multi-select) moves them into a new custom
  Block, offers the values the user picks as parameters, and offers to replace the same run wherever else it appears, in one undo
  step. "Put the Blocks back" reverses it at one call or every one.
- **The AI:** `get_block_catalog` lists the project's own beside the built-in ones; the digest names them in one line. When it
  writes Kotlin it writes a Kotlin body with parameters and a test rather than a Kotlin Block, unless the code is used once.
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

The user's own Events, like GameMaker's User Events but named and with parameters: an Actor or a Manager *sends* one ("Send
PlayerDied", "Send Hurt to the other Actor with damage 3"), and every type with a "When PlayerDied is sent" Event reacts to it. Custom
Blocks are calls to one known place; a custom Event decouples the sender from who reacts, so a pickup needn't know that the HUD, the
music, and three enemy types care, and adding a fourth listener changes nothing in the sender. Generated into ordinary Kotlin
calls, with no interpreter, no event bus, and no allocation per send.

- **Where one lives:** `.kubriko/events/<Name>.json` (Creator-owned, committed), project-wide, with a name, a description, and a
  folder, like a type. Its name is a type name (`BlockTypeNaming`), since it shares the generated package.
- **Parameters:** the same parameter model and kinds as custom Blocks (number, text, toggle, key, color, sound, sprite, Actor type,
  and Scene, each with a default), shared code rather than a copy, so a kind added to one reaches both. In the receiving Event they
  are values its Blocks take, as a custom Block's are. A number argument takes the shared value type (`NumberValue`). Generated as
  primitive parameters, so nothing boxes.
- **The sender:** an Event optionally says it is sent by an Actor; then its receiving Events reach the sender as `other`, as a
  collision Event does ("Move towards the sender", "Remove the sender"), and a Manager type can't send it (a `PlacementProblem`).
- **Receiving:** a new `EventType.CUSTOM` whose `EventDefinition` names the custom Event (one more field, like `timer`), on any
  Actor or Manager type, any number of types. In a family it is one more `open` hook on the base class, inherited and overridden like
  the others.
- **The Send Block** names the custom Event, its arguments, and its receivers:
  - **Everyone:** every Manager type with the Event, then every Actor of every type that has it, the way a broadcast in GameMaker
    reaches every instance.
  - **Actors of a type** (children included), the **other** Actor in a collision or custom Event, or **this** Actor.
  - Each Actor receives it at most once per send; Actors marked removed (`isRemoved`) are skipped, as `update` skips them.
- **Generated code:** a `GeneratedEvents.kt` with one function per custom Event and receiver set that calls each Manager type's
  handler directly (through its field, `BlockScope.managerField`) and walks `allActors` with type checks for the Actor types that have
  it, in one fixed order (Managers in registration order, then Actors in the Scene's order), so a send costs one pass and no
  allocation, over the by-type lists once they exist (`02-gameplay-in-words.md` → Moving, sensing, and reacting).
- **When it runs:** a send from the frame runs its receivers at once, before the Block after Send, as GameMaker's `event_perform`
  does, so "Send Hurt, then if hp is 0" sees the damage. A send from an Event that runs off the tick (Added to the Scene runs on
  Kubriko's own thread; find out which others do, key presses for each `TickSource` among them, and pin the answer in a test) is
  queued and runs at the start of the next frame, as `ActorWatch` does with its counts: a generated queue per custom Event of
  primitive arrays, guarded for the two threads, grown only while it fills and reused after that. The Block's card says "next frame"
  where that applies, so the difference is never hidden. Manager types' handlers don't run in the Scene editor, as their other
  Events don't.
- **Loops:** a custom Event that sends itself, directly or through other custom Events or custom Blocks, is rejected when it's made,
  as a custom Block reaching itself is, so a beginner never meets a stack overflow. Sends from Blocks queued for the next frame
  don't count, since they can't recurse.
- **Renames and references:** a renamed custom Event or parameter changes every Send and receiving Event (`KotlinIdentifiers`); find
  usages (`ProjectReferences`) lists senders and receivers apart; quick open (`QuickOpenItems`) offers each; a Send or receiving Event
  of a deleted one shows on its card and in the health checks, as a missing choice does; deleting one that is still used says
  where and offers to delete the receiving Events too, in one undo step. An Event with no receivers is a health-check warning, not an
  error, since a sender may come before its listeners.
- **The editor:** a Custom Events section in the project sidebar next to the types, a master-detail dialog for the name,
  description, parameters, and sender setting, and from each one its senders and receivers. The Palette offers Send under its own
  category, and "Add an Event" lists the project's custom Events after the built-in ones.
- **The AI:** commands (`:creator:commands`, each with its tool, validation, and inverse) to create, edit, and delete custom Events
  and their parameters; `get_block_catalog` and the digest list them with their senders and receivers. The system prompt adds a rung
  to the ladder: when a third type needs to react to something another type does, send a custom Event rather than calling each one.
- **Tested:** generator tests for every receiver choice, the sender as `other`, families, every parameter kind, the frame and
  next-frame paths (with two threads), and loop rejection; `EveryBlockTypes` sends and receives one; `GeneratedCodeGoldenTest` pins
  the code; the allocation rules hold for a send in `update`; `EvalSet` gains a request that should end in a custom Event ("when
  the player dies, stop the music, shake the camera, and make every enemy run away").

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
