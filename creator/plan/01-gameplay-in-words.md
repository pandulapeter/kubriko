<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Gameplay in words

What a game's mechanics take beyond Events and Blocks so that they read, and are edited, close to how a person would say them:
"While it is night, sleep at home. If a goblin comes within 300, run away from it. Otherwise wander near the well." Tesselar is
the measure (`07-tesselar-gameplay.md` moves its NPCs, companions, and enemies onto what this file adds), and nothing here is
specific to it: every part is first proven on the Village fixture, a small game made from the template
(`VillageFixture`).

Everything is generated into ordinary Kotlin, as now: no interpreter, no event bus, and no allocation per frame. The words are
a way of showing and entering the Block model, never a language of their own: the files stay the JSON they are, and a sentence
that matches nothing is never kept as text that silently does nothing.

Every addition lands with its command, its files described for the AI (`@Description`), a line in the digest, a tool only by
the commands package's `CLAUDE.md` → What is a tool, generator tests, a case in `EveryBlockTypes`, and `GeneratedCodeGoldenTest`
pinning its code, as every Block does (the actors package's `CLAUDE.md`).

## States

Most characters are in one of a few states, and the question "what is it doing now" has one answer. Tesselar writes this
as a sealed interface and a first-match ladder resolved once a frame; GameMaker users write it as a number and a switch.
What exists (states, rules, routines, and the rest) is in the actors and codegen packages' `CLAUDE.md`. What is left:

- **The state while playing:** shown over each Actor while the game plays, toggled from Play's menu.
  - Session protocol 5 adds a `ReadActors` command answered on the game's tick thread, between ticks, at most ten times a
    second. For each Actor of every running instance (`CreatorEntryPoint.getRunningInstances`) it gives the ID, type,
    position, state name, and the index of the rule that decided it (the generated Decide the state code keeps that index,
    one `Int` write a frame).
  - It reads them through a new `CreatorEntryPoint` member with a default implementation (`describeActor(actor):
    Map<String, String>?`), which the template's `GameEntryPoint` hands to generated `KubrikoWiring.describe`. The generated
    classes gain no interface.
  - While the toggle is on, the session adds one `Overlay` Actor to each instance that draws each state name above its Actor,
    from text layouts cached per state name, so nothing is allocated per frame.
  - A game played outside Creator has no session and draws nothing.
  - `09-debugger.md`'s Actors panel, its Inspector (which shows the rule that won), and its game tool read the same command.
  - Tested with the session's unit tests over a manual-tick instance, and once end to end on the Village.

## Moving, sensing, and reacting

Built-in Blocks for what characters do in most games, working without any Kotlin in a game made from the template; a project
with mechanics of its own (Tesselar) uses its words for the same things instead.

Nothing blocks a generated Actor yet: each moves by its velocity through everything, and an overlap only sets off the
collision Event. So getting around obstacles is two items, the first of which is useful alone:

- **Solid Actors:** an Actor type setting, off by default, inherited as the others are: a solid Actor and another one never
  move into each other, while Actors that aren't solid (a shot, a coin) pass through, their collision Events running as now.
  - The movement line of a solid type goes through a generated step built on the collision plugin's
    `CollisionMask.slidingMovement`, which stops at what is in the way and slides along it without allocating. What is near
    comes from one `SpatialHashGrid` of the solid Actors, kept by the generated registry and rebuilt at most once a tick.
  - Two solid Actors that stop at each other touch without overlapping, so the step itself reports the hit: their collision
    Event has to run as it does for an overlap, and bouncing has to work.
  - A Jump to Block, Kotlin, a growing size, or a Scene that places two solid Actors on each other can still make them
    overlap. They are pushed apart over the next frames (`depenetrationFrom`), and one that never moves isn't the one pushed.
  - The moving Blocks then go straight and stop at what blocks them, which their descriptions say. Walk to a place that is
    inside a solid Actor or behind one waits there, as it does today for a speed of 0.
  - Behavior tests: a wall stops and a corner is slid around, a shot still hits, two solid Actors walk into each other, an
    overlap at the start resolves, and a step at the longest frame doesn't pass through a wall as thick as the Actor.
- **Going around them:** a published plugin of its own, `plugin-navigation`, on top of the collision plugin, which has what it
  takes: `SpatialHashGrid.findCandidates` for the masks near a cell, and `hasCollisionWith` against one reused
  `CircleCollisionMask` of the walker's radius for whether it fits there. Neither allocates. Nothing of it is specific to
  Creator, so a hand-written game uses it as well, and Tesselar's own `TerrainPathfinder`, which also knows its
  terrain, stays Kotlin.
  - `NavigationManager` holds a grid of cells over a window around both ends of a search, bounded so that a search far away
    costs no more than one near. A cell's fit is worked out when a search first asks and kept until a solid Actor there
    changes. Cells are sized by the walker, and its buffers are reused across searches.
  - At most one search runs a tick, the Actors waiting for one taking turns and going straight meanwhile. The route is pulled
    taut (`segmentCast` finds a clear line first, so open ground costs no search), and searched again when its end moved by more
    than a cell, something solid came to stand on it, or the Actor was held up on it.
  - **No route,** or an end inside a solid Actor: it goes to the reachable cell nearest to the end. Walk to ends there, so a
    routine never waits forever; Follow stays there and searches again as its place or the solid Actors change.
  - **Solid Actors that move** aren't in the grid while they do, since it would be out of date on every frame: the step above
    slides along them, and one that has stood still for half a second joins the grid.
  - Walk to, Follow, Wander, and Patrol of a solid Actor go around by themselves, with no setting: a Wander's point is chosen
    where it fits, and Keep away stays straight, sliding along what is behind it. An Actor that isn't solid goes straight, since nothing blocks it.
  - Lands with its README, KDoc, `CLAUDE.md`, a page in the root README's list, zero-allocation tests of a tick and of a
    search, and a benchmark of 500 walkers; then the generated code, and the Village's villagers walking around its houses.
    Projects get it with the Kubriko release that has it, so until then only `-Pcreator.localKubriko=true` projects do.
  - Behavior tests: around a wall, through a gap just wide enough and not one just too narrow, no route, an end inside a solid
    Actor, a door that opens and closes, and a moving solid Actor crossing the route.

## Reading and writing in words

- **The page:** an Actor type or Manager type shown as a page: a heading per state and Event, a sentence per Block, rules as
  a numbered list, the sections indented. The same model as the cards, switched in the editor's header, with selection,
  drag and drop, undo, and find usages working in both. It copies as plain text.
- **Typing a line:** a new line anywhere on the page takes typed text and offers the Blocks, conditions, and words whose
  sentences match it, with the values typed in place ("wait 2" offers Wait 2 seconds; "if hp < 3" offers If hp is less than
  3). Enter takes the first, Tab goes from field to field. The card view's Palette search uses the same matcher.
- **A line that matches nothing** offers what to do with it: make a custom Block with that sentence, to be filled in later,
  so a mechanic can be written top down ("Greet the player" before saying how); ask the assistant to turn it into Blocks,
  while AI features are on; or keep it as a note. A note is a Block of its own that generates a comment and counts as
  unfinished in the health checks, so nothing typed is lost and nothing unfinished hides.
- **Pasting a page** of several lines goes line by line through the same matcher, and shows what matched, what became a
  note, and what was ambiguous before anything changes, in one undo step.
- **Every sentence reads as one.** A pass over the built-in Blocks, conditions, values, and Events so each is a plain
  sentence with its fields in place, said the same way on the card, on the page, in the Rules section (whose rows name
  a condition by its kind and subject until then, `RuleTexts`), and to the AI, and pinned by a test listing them all.
- **Tested:** the matcher over every sentence (each built-in Block's sentence typed back yields that Block, from the list the
  sentence pass pins); a page copied as plain text and pasted back yields the same Blocks; notes counted by the health checks;
  and offscreen snapshots of the page, a match list, and the paste preview.

## At Tesselar's scale

- **Sleeping while far off screen:** an Actor type setting, off by default, that leaves `isAlwaysActive` off (generated
  Actors are always active today, which a streamed world can't afford), so `ActorManager`'s far-away sleep applies.
  - Asleep, an Actor runs nothing: no rules, routines, Timers, watches, or sensing. When it wakes, its routine carries on
    where it waited, and its Timers and time in its state go on from where they stopped (the game time it slept doesn't
    count). The setting's sentence says so.
  - It is still counted and found by others (the by-type lists keep it), receives custom Events sent to it, and leaves an
    interactor's reach as an Actor removed from the game does.
  - Tested by behavior tests moving the camera away and back, and by the benchmark with most of its 500 Actors asleep.
- **Actors made by the game itself.** A game that spawns its Actors from its own records (Tesselar's chunks) creates a
  generated type through the generated registry by its name with its Property values, and reads them back to save where a
  mover ended up, without a Scene file. `GeneratedActorTypes.create(name, values)` returns null for an unknown type or a
  value of the wrong kind, and logs it once rather than throwing in a running game; `valuesOf(actor)` gives back the
  Properties, the state, and the position. Both are called where the game adds and removes Actors, never per frame, so a map
  per call is allowed and its KDoc says so. A routine's progress and Timers aren't kept: an Actor created again starts its
  state's routine afresh. Tested with a behavior test creating, reading back, and creating again.

## The Village fixture

The fixture is `VillageFixture` (`../CLAUDE.md` → Modules). Each part of this file adds to it as
it lands, with a behavior test of what it added, and `02-story.md` adds its conversations and its storyline.

## Order

Solid Actors first, then going around them, then the state while playing, then the page, typing a line, and the sentence pass,
and the far-off sleep and Actors made by the game itself before `07-tesselar-gameplay.md` starts.
