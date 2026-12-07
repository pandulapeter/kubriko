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
the AI's tool list has no room left. Each of those costs more with every feature added, and `04-story.md` adds five new
kinds of things to name (cast members, conversations, facts, beats, and saves), so all four are put right first.

Nothing here adds a feature to games. No other plan file's item starts before this file is done, except a bug found on
the way.

## The game test kit

A game instance without a window, time that moves only when told, and input without a keyboard: what Creator's own tests
need to run the code it generates, what a game's rehearsals are written with (`07-rehearsals.md`), and useful to a Kubriko
game written without Creator. A new published library module, `tools/game-testing` (`tool-game-testing`, desktop only,
since it is only for tests), so it is a library change, released before a Creator release relies on it (`../CLAUDE.md` →
Principle 4 and Library side). The library keeps the usual test names; the word rehearsal is the project's own helper's.

- **The kit's API** (`GameTest`, `gameTest(…)`): an instance from the Managers the test passes, on `TickSource.manual()`,
  with a viewport size of its own (default 1920 by 1080), since the camera's edges are zero without a viewport and games
  use them; `advanceBy(milliseconds = …)` and `advanceFrames(count)` in fixed ticks, `advanceUntil(timeout) { condition }`
  in game time; `actor<T>()` (exactly one), `actors<T>()`, `manager<T>()`, `add`, and `remove`, which wait for the batched
  operation to be applied, so a test reads what it just did; `loadScene(name)`; `press`, `release`,
  `hold(key, milliseconds)`, pointer presses at a `SceneOffset`, and gamepad buttons; and a wall-clock timeout per test
  (ten seconds by default), so a test stuck in a loop fails rather than hangs. Audio plays nothing, sprites load as they do
  in the game, and nothing is drawn.
- **Library hooks it needs:** input from somewhere other than Compose's key, pointer, and gamepad events, and a viewport
  size without a viewport. Both are additions to the public API of the input plugins and `ViewportManager` (members added,
  nothing existing changed, the root `CLAUDE.md` → Public API stability), each with its KDoc and its own tests.
- **Deterministic randomness:** the random Blocks draw from `KubrikoWiring.random`, which a test replaces with a seeded
  one, so a test of a random spawn fails the same way every time.
- **Measuring:** the allocation measurement of `:tools:test-fixtures` (`measureAllocatedBytesPerRun`) is offered by the
  kit too, so a game checks its own hot paths as the engine does. Whether `:tools:test-fixtures` then builds on the kit is
  decided once both exist.
- **Its documentation** is a heading of the root `CLAUDE.md`'s Common patterns, so `get_kubriko_api` hands it to the AI
  (`KubrikoApiTest` checks its headings), and a page in the library's README.
- **Tested** in `tools/game-testing`: time, input, timeouts, Scenes, and a test that fails reporting why.

## Generated code that runs

Today the only generated code a test runs is what is written word for word from core's resources (`GeneratedActorLists`,
`GeneratedSight`, `GeneratedMovement`, `GeneratedInteraction`), which `:creator:scene-runtime`'s tests compile from
`core/src/main/resources/codegen`. The classes generated for Actor types and Manager types are only compared as text
(`GeneratedCodeGoldenTest`) and compiled once a night (`ProjectTemplateIntegrationTest`), so a routine starting a frame
late, or a rule that never lets a state go, is found only by someone reading the code.

- **Fixture games compiled into the tests.** A Gradle task of `:creator:scene-runtime` runs core's generator over fixture
  projects kept as model code (`EveryBlockTypes`, and the Village below) and adds what it writes, the whole `generated`
  package with its wiring, to the test source set, as the resources' folder is added now, with the fixtures' own
  hand-written Kotlin (`EveryKotlinWord`'s kind) beside it. So every push compiles every Block's code against the engine,
  on all three systems, which today waits for the night. Find out first what the fixtures need that only a real project has
  (Compose resources for Scenes, sprites, and sounds), and give the tests those through the kit rather than leaving the
  Blocks that need them out.
- **Behavior tests** on the kit, in `scene-runtime`'s tests, one file per subject, each ticking the generated classes and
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
  - **The rest of the model:** Timers, custom Events delivered to a type and to a Scene (and never to an Actor removed in
    the same frame), a custom Block's result, list Properties, Run the parent's Event, and every Block that adds or
    removes Actors.
  - **No allocation:** each of the above that runs every frame is measured, and fails on a byte allocated per frame.
- **The rule from then on** goes into the actors package's `CLAUDE.md` → Blocks and Events and into `../CLAUDE.md` →
  Definition of done: a Block, condition, value, or Event whose code does something over frames lands with a test that
  runs it, as it lands with its golden text.

## The Village, played

A small top-down game kept beside the Breakout fixture (`VillageFixture`, built through the commands as `BreakoutFixture`
is, so the commands are what makes it), using every part of gameplay in words that exists:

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

It then grows with each part of `03-gameplay-in-words.md` and `04-story.md` as that part lands, and becomes the fifth demo
game's starting point.

## At scale

- **Hundreds of Actors with states and rules:** a benchmark of `CreatorBenchmarkTest`'s kind runs 500 of the Village's
  villagers, guards, and animals on a manual tick. Allocation per frame fails it on every push; the time per frame is
  recorded with the benchmark's switch and fails it above its budget.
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
  from happening). Reading the references, renaming, deleting, the usages (`RelationSubject`, `find_usages`), the health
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
  names one is one declaration. `04-story.md`'s cast members, conversations, facts, and beats are the proof: each lands
  as a kind, with no rename, delete, usage, or health code of its own.
- **Undo that can't be wrong.** A command whose inverse is worked out by hand can lose what the command didn't think of
  (a removed Event's undo once lost its state and local values). Every command changing a type, a custom Event, or a
  Scene keeps what it replaced and puts that back (`ReplaceTypes`, `ReplaceScenes`), unless a test shows that costs too
  much for a change made while typing or dragging, which keeps its own inverse and joins the matrix below.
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
room), and the plans written before that principle still promise a tool with every command.

- **One rule for what is a tool,** written into the commands package's `CLAUDE.md` and checked by `CommandRegistryTest`:
  what runs or reads the game (build, play, the game tools), what needs Creator's knowledge (the checks, the Kubriko
  API, usages), what asks the user, what changes files an agent can't edit as text (sprites, sounds), and a change that
  has to follow references across files. Everything else is the files, described where they are defined
  (`@Description`).
- **One tool per verb, for every kind.** With references named once (above), `rename`, `delete`, and `find_usages` each
  take the kind and the name, in place of a tool per kind of thing. The commands stay one per kind, since the UI and undo
  name them; the tools are generated from the kinds, so a new kind costs the list nothing. The same for moving into
  folders.
- **What the agent changed in the files is held to the same rules:** `check_project` reports a name that names nothing
  after a turn renamed or deleted in the files, saying which tool would have followed it, and an eval request
  (`EvalSet`) renames something used in five places.
- **The budget** is lowered to what the list then takes plus room for the tools the plans still add (the rehearsals' run
  and results, the debugger's game tools, entry points' play), each named in `TokenBudgetTest` with its share, so the
  next one that doesn't fit is noticed when it is planned.
- **The plans say the same.** Wherever a plan file says an addition lands "with its AI tool", or lists tools for what is
  a file (`02-reuse-and-traits.md`, `03-gameplay-in-words.md`, `04-story.md` → The AI, `05-project-upkeep.md` → Commands
  and AI, `07-rehearsals.md` → Writing them, `14-traits-and-templates.md`), it is rewritten to: the command, its files
  described for the AI, a line in the digest, and a tool only by the rule above.

## Order

The game test kit, then generated code that runs (the fixture task, then the behavior tests subject by subject, fixing
what they find), then the Village and its three checks, then the benchmark. Naming things once comes next, with its
matrix test, and the AI's tools last, since one tool per verb is built on it.
