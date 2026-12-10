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

What has to hold before more is built on it. States, rules, routines, sensing, the moving Blocks, and interacting are
checked by the text generated for them and by a build that compiles it, but no test runs that code and no game plays it;
every new feature is found, in its review, to have missed a rename, a delete, an undo, or a usage of something older; and
the AI's tool list has no room left. Each of those costs more with every feature added, and `03-story.md` adds five new
kinds of things to name (cast members, conversations, facts, beats, and saves), so all four are put right first.

Nothing here adds a feature to games. No other plan file's item starts before this file is done, except a bug found on
the way.

## Generated code that runs

Today the only generated code a test runs is what is written word for word from core's resources (`GeneratedActorLists`,
`GeneratedSight`, `GeneratedMovement`, `GeneratedInteraction`), which `:creator:scene-runtime`'s tests compile from
`core/src/main/resources/codegen`. The classes generated for Actor types and Manager types are only compared as text
(`GeneratedCodeGoldenTest`) and compiled once a night (`ProjectTemplateIntegrationTest`), so a routine starting a frame
late, or a rule that never lets a state go, is found only by someone reading the code.

- **Fixture games played in the tests.** `EveryBlockTypes` is compiled against the engine on every push
  (`:creator:fixture-every-block`), but it can't be played: its types put every Block into every Event, so its game
  spawns Actors without end from its first frame. The behavior tests need a fixture project built to be played, with
  types made for each subject, compiled the same way (a module of its own, since each project's `Res` is one package),
  written by `FixtureProjectWriter`, and given to `:creator:scene-runtime`'s tests, with the Managers its `Game.kt` would
  make (`KubrikoWiring.createManagers()` and the `SerializationManager` of `GeneratedActorTypes.metadata`). The project
  writer already gives a fixture the files only a real project has (the sprite, the font, the sounds, and the music).
- **Behavior tests** on the game test kit (`tools/game-testing`), in `scene-runtime`'s tests, one file per subject, each ticking the generated classes and
  checking what the Actors did. What every one of these says in the actors and codegen packages' `CLAUDE.md` is what is
  tested, the cases reviews found by reading first:
  - **States and rules:** the first rule reached decides; a state switched to elsewhere holds until a rule above its
    first fires or one naming it is reached; a minimum time; groups in a family, a child's replacing its parent's; a
    carried Actor reached as the other Actor, and gone when it is removed; the time in a state.
  - **Things that take time:** a state's routine starting with its state and ending with it; a named routine started by
    another beginning on the same frame whatever their names; Wait, Wait until, and Repeat forever; a custom Block that
    takes time stepped once a frame and started over by a call while it runs; local values starting over with each run; a
    word's step called from the frame after its call; a Kotlin Block's `break` and `continue`.
  - **Watching and cadence:** an if Block running only as its condition becomes true, afresh in a new Scene, and one
    checked every so often keeping its answer in between.
  - **Moving, sensing, and interacting:** each moving Block arriving, losing its Actor, and leaving the velocity as the
    Blocks after it set it; sight blocked and not; the nearest offering within reach offered, and told when it leaves
    reach by any way an Actor can leave a game.
  - **The rest of the model:** Timers, custom Events delivered to everyone, to a type, to the other Actor, and to itself (and never to an Actor removed in
    the same frame), a custom Block's result, list Properties, Run the parent's Event, and every Block that adds or
    removes Actors.
  - **No allocation:** each of the above that runs every frame is measured, and fails on a byte allocated per frame.
- **The rule from then on** goes into the actors package's `CLAUDE.md` → Blocks and Events and into `../CLAUDE.md` →
  Definition of done: a Block, condition, value, or Event whose code does something over frames lands with a test that
  runs it, as it lands with its golden text.

## The Village, played

A small top-down game kept beside the Breakout fixture (`VillageFixture`, in `:creator:commands`' test fixtures beside
`BreakoutFixture`, made by applying the commands a user's clicks would to an empty project made from the template, so the
commands are what makes it; its fixture module runs that writer as `:creator:fixture-every-block` runs `FixtureProjectWriter`,
with `testFixtures(projects.creator.commands)` on the writer's classpath), using every part of gameplay in words that exists:

- **Who is in it:** a player moved with keys who interacts; villagers with states, rules, and a routine (working by day,
  walking to a Marker and waiting, going home at night, sleeping); a guard that patrols Markers, chases the player it can
  see, and goes back once it lost them; an animal that keeps away from the player within a distance; a door offering an
  interaction that opens and closes it; walls that block sight; and a Manager type keeping the time of day on a Timer, a
  day lasting a few seconds.
- **Ticked on every push** (Generated code that runs): a villager is home once night falls and back at work by day, the
  guard chases and returns, the animal ends farther from the player than it started, and the door opens on the key, each
  by the Actors' positions and states, with a seeded random.
- **Built every night:** `ProjectTemplateIntegrationTest` builds it as a real project made from the template.
- **Played in Creator:** one end-to-end scenario opens it, plays it, and judges it by pixels at known places
  (`endToEnd/CLAUDE.md`): where a villager and the guard are after a day, and the door after the key. Each Actor type is a
  plain shape of its own color, so a place is a color.
- **Whatever it can't say** (a Block missing, a sentence that reads wrong, a step that takes a workaround) is fixed in
  Creator before the fixture goes on, as the demo games are made (`15-demo-games.md`), and whatever it shows broken is
  fixed with the behavior test that would have found it.

It then grows with each part of `02-gameplay-in-words.md` and `03-story.md` as that part lands, and becomes the fifth demo
game's starting point.

## At scale

- **Hundreds of Actors with states and rules:** a game benchmark in `:creator:scene-runtime`'s tests, on the Village's
  fixture module, runs 500 of its villagers, guards, and animals on `gameTest` (`CreatorBenchmarkTest` times the editor and
  runs no engine). Its allocation check (`measureAllocatedBytesPerFrame`) is an ordinary test that fails on every push; its
  time per frame runs only with `KUBRIKO_CREATOR_BENCHMARK=true` and fails above its budget, described in
  `benchmark/CLAUDE.md` beside the editor's.
- **Sensing is the first suspect:** the nearest Actor of a type, a count within a distance, and sight each go through a
  type's whole list for every Actor that asks, every frame. If the benchmark shows it, the by-type lists gain a grid of
  cells kept as Actors move (in `GeneratedActorLists`, so every reader has it) before anything else is tried, and the
  cadence a word may ask for (`checkCadenceOf`) is offered for the built-in numbers too.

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

Generated code that runs (the fixture task, then the behavior tests subject by subject, fixing
what they find), then the Village and its three checks, then the benchmark. Naming things once comes next, with its
matrix test, and the AI's tools last, since one tool per verb is built on it.
