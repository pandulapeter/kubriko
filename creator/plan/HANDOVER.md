<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Handover

Where the next session starts: what to do next. Each session rewrites it before it ends.
The rules are in `../CLAUDE.md` and each package's own, what is planned in the other files here. A session that finished an item notes here whether its
review (`README.md`) ran and what it fixed; one that stopped before the review says so under Next, so the next session starts with it.

## Status

- Ask before every push (`git log origin/main..HEAD` shows what would go).
- `library.version` is 0.9.1 (raised on 2026-11-16, after 0.9.0; 0.8.0 is the last this file knew on Maven Central, so check there
  which of 0.9.0's changes are released). 0.9.0 holds library changes Creator uses: `Logger.log` building
  its list once, the `SpriteManager.newInstance(imageLoader, …)` overload, and session protocol 4 (`PressKeySteps`, `CaptureActors`),
  which `press_keys` steps and `take_screenshot`'s `actorType` use. It also has `KeyboardInputManager.isKeyPressed` no
  longer boxing the `Key` (75aa099c6), which Move with keys calls every frame, a nearest-sampled sprite region no longer
  showing a column of the texture beside it (919d4b60c, `LookEmitter`), and `SoundManager.play(uri, volume)` (b8aac7c97,
  85dc81c4c: a volume per play, NaN silent), which a Creator game's `playSound` calls only on a Kubriko that has it
  (`AudioCodeGenerator.takesSoundVolume`), and `BoxCollisionMask.size` resizing a box in place with a physics body's mass
  following any mask's `shapeRevision` (b437b5956, c254ebb80), and `EllipseCollisionMask` (10a7eb60e, b9752253b), which round
  Actors that may not stay round collide as, which the size and scale Blocks need and Animate's scale uses
  where the Kubriko has it (`SizeCode.hasResizableBoxMasks`). 0.9.1 also adds `@BlockSentence` (with `isExpensive` and `step`) and `@EventSentence` to `tool-creator-api`. Kubriko has to be on
  Maven Central before a Creator release relies on any of them.
- `README.md` → Roadmap is in dependency order as of 2026-11-09: every file depends only on the ones before it, so work goes
  file by file from `01`. What waits on something outside this repository is under its file's Waiting on others.

## Next

The roadmap was reordered on 2026-12-01, at the user's request, around one goal: Creator as the editor Tesselar's gameplay
is written in, close to how a person would say it (NPC movement, story progression, character interactions), and then the
only tool Tesselar's development needs, while staying a tool for any game (`README.md` → Roadmap). Four files are new and
nothing in them is started: `02-gameplay-in-words.md`, `03-story.md`, `05-kotlin-in-creator.md`, and
`07-tesselar-gameplay.md`; the Traits and templates moved to `13-traits-and-templates.md`. This replaces the same day's
earlier ask for a beginner's MVP as what decides the order.

`01-reuse-and-traits.md` is done up to what its Order leaves for after `03-story.md`, so `02-gameplay-in-words.md` is next.

Parent types landed on 2026-12-03 (only a parent, inherited looks, and deleting a parent: `InheritanceCopies`,
`InheritanceAfterDeleting`). A medium review ran over them, and all eight findings are fixed. The integration project's real
build passed with them before those fixes, which change the code generated for it by one line of the registry.
The assistant working on the project's files landed the same day (its plan file is gone), and a medium review ran over it: all
ten findings are fixed (2026-12-03).

The first part of `02-gameplay-in-words.md` → The project's own words landed on 2026-12-03 too: `@BlockSentence` on top-level
functions and properties (`KotlinWord`), as Blocks, values, and conditions, with parameters that are an enum (`KotlinEnum`) or
an Actor (`ActorValue`: this one or the other one, and later the one a state carries). Medium reviews ran over all of it, every
finding is fixed, and the integration project builds with it. An Actor type can also have a hand-written class as its parent
(`KotlinParent`, `KotlinClass`), whose abstract properties are the type's Properties. A medium review ran over it, and all ten
findings are fixed. `@BlockSentence` works on that class's members. A medium review ran over that too, and all seven findings are fixed.
`@EventSentence` makes that class's open functions Events (`KotlinEventCode`). A medium review ran over it, and all eight findings are fixed.
`@BlockSentence` also works on the members of a hand-written Manager, for every type (`KotlinManagerCode`): the generated wiring
creates the Manager unless the project's own Kotlin does (`KotlinCreations`). A medium review ran over that, and all six findings are fixed.
A hand-written parent of Actor types can also take and keep their body, draw them, and have its own collision mask (`KotlinParentCode`).
A medium review ran over that, and all ten findings are fixed. A Manager type can extend an abstract
hand-written Manager (`KotlinManagerClass`), which the Scene editor then doesn't have; a medium review ran over that, and all six findings
are fixed. The integration project builds with all of it. A hand-written parent of Actor types can also
hear the keyboard, the pointer, and gamepads (`InputTrait`); a medium review ran over that, and all five findings are fixed. Blocks
follow hand-written functions renamed in Kotlin (`KotlinWordHistory`, `FollowKotlinWords`); a medium review ran over that, and all nine
findings are fixed. A function can say it is expensive (`isExpensive`), and
if Blocks then check it only every so often (`checkCadenceOf`); a medium review ran over that, and all four findings are fixed. That
finishes The project's own words.

The first part of States landed on 2026-12-06: an Actor type's ordered list of states (the first is the starting one, a
child's line starting with its ancestors'), an optional state on an Event about it (started, ended) or limiting it, a Switch to
Block, an "it is {state}" condition, the commands (`add_state`, `move_state`, `set_event_state`, and the tools `rename_state` and
`delete_state`, the latter through `deleteWithUsages` with `RelationSubject.State`), a States section in the type editor, and
Health findings for Events and Blocks naming a state their family line lacks. A medium review ran over it, and all seven
findings are fixed; the integration project builds with every state feature in it.

Carried Actors landed on 2026-12-06 (`CarriedActor`, `set_carried_actor`, the States section's "Carries …" choice): a
state carries an Actor its Events reach as the other Actor, which a Switch to Block hands it. Two medium reviews ran, over
the feature and then over the fixes: all seven findings of the first are fixed (one, a deleted parent leaving its children
carrying its type, turned out not to happen and is pinned by a test), and of the second's seven, five are fixed and two
didn't hold (project custom Blocks can't take an Actor, and a missing carried type adds no per-Event findings), the latter
pinned by a test. The integration project builds with it.

Rules landed on 2026-12-06: a Decide the state Event (`EventType.DECIDE_STATE`, Actor types only) whose Switch to Blocks
are rules read top to bottom every frame, the first reached deciding, with if and withActors sections as their conditions,
groups, and the Actor they hand a carrying state (`RuleCode`). A switch elsewhere holds its state at its first rule
(`_heldAt`), and a rule naming the held state hands it back. A child's rules replace its parent's, and Run the parent's
Event is refused among them until the family groups. Two medium reviews ran: the first's six findings are fixed but one,
a Decide the state Event with an unknown state, which can't happen (the trigger drops it, pinned by a test); the second's
four are fixed, each in its own commit. The integration project builds with rules in a type of its own and in a family.
A rule's minimum time landed the same day (`minimumSeconds` on the Switch to Block, edited only in a Decide the state
Event): once its switch entered the state, it and the rules below it leave the state alone for that long, while the rules
above still decide. A medium review ran over it, and all three findings are fixed, each in its own commit.

Groups of rules landed the same day (`EventDefinition.group`, `set_rule_group`, `add_event`'s group, the Group of rules field
above a Decide the state Event's Blocks): a child's Events of a group replace its parent's of that group, Run the parent's
Event among them runs the parent's rules there, and a family's groups are read in `ActorTypeFamily.ruleGroupsOf`'s order,
each a hook taking where its rules start (`RuleGroupCode`). A medium review ran over it: of its four findings, three are
fixed, each in its own commit (a minimum time in another group, groups unchecked in whole Events, and the rules counted
apart from the hooks), and one didn't hold: deleting a parent whose child runs several of its Events of one group is
refused, as for every other kind of Event (`severalParentEventsOfOneKindAreNotRunAsOne`), since merging them would drop the
removed check between them. Fixing the second also made a removed Event's undo put the whole type back, since `add_event`
lost its state, local values, and custom Block details. The integration project builds with groups in a family.

The editor's part of States landed on 2026-12-06 too: a Rules section in the type editor's details column lists the
type's rules by group in reading order (`RuleList`, `RulesSection`), each as what it switches to and when, opening its
Event on a click and moving by a drag or Move up and down (`move_rule`, never a tool). A rule moves with the sections
holding only it and stays in the others and in its group, going before or after the section holding its target at its
own level, so nothing it checks changes. Each state also opens its Events from chips under it in the States section
(`StateEvents`). A medium review ran over it: of its seven findings, six are fixed, each in its own commit (rules moved
into another group, recomputing the drops on every recomposition, no hint while the rules are empty, a drop at a group's
end landing in the next group, shared string keys), the second, a moved rule emptying a child's group, can no longer
happen since a rule stays in its group, and one didn't hold: the Blocks a rule leaves behind can't need checking again,
since a rule takes only whole sections, which a test now pins.

A check of the other Actor's state landed on 2026-12-06 (`InState.actorType`: the type the other Actor has to be of, whose
family line's states it offers; `currentState` is public now, read through the topmost class's constants), and so did a number
of the seconds the Actor or the other Actor has been in its state (`NumberValue.TimeInState`, `TimeInStateCode`: `_timeInState`
is counted only in a family where a rule keeps a state or any Block reads it). A medium review ran over each. The first's six
findings are all fixed, each in its own commit: a not-in check where the other Actor can never be of the type, a rename's undo
touching checks it never renamed (`RenameState` now restores through `ReplaceTypes`), the rules list naming the other Actor's
type, `delete_state`'s description, a health finding for a state check of a type never there, and a missing other state named
with its type. Of the second's six, five are fixed, each in its own commit with a test (a count condition's value not following
a rename, a text condition's time in a state not counted as a use, an empty Actor type taken as missing, a stateless type
offering its own time, the count running after the Timer Events), and one didn't hold: a timed Actor far outside the screen
keeps counting, since every generated Dynamic class is always active, which a test now pins. The integration project builds
with both.

What is left of States is in `02-gameplay-in-words.md` → States: the state shown on each Actor while the game plays, which
needs the session to read the states, so a published `tool-creator-session` change; decide its shape together with
`09-debugger.md`'s game tool reading states. The rows of the Rules section name a condition by its kind and subject until the
sentence pass.

Routines landed on 2026-12-07 (`EventType.STATE_ROUTINE`, "While in a state"; `TimeBlock`: Wait, Wait until, Repeat forever;
`RoutineCode`, a step counter the update runs after the every-frame Events; `RoutinePlacement` and the placement problems
naming the fix). A medium review ran over it, and all four findings are fixed, each in its own commit: a second routine of a
state broke the generated code (a state now has one, `validateOneRoutinePerState`), a `break` or `continue` in a Kotlin Block
looped its step forever (runs with Kotlin go round a one-pass loop), a time Block offered inside a With Actors section still
open (it goes before it now), and the missing-state message. The integration project builds with routines in a type of its
own and in a family.

Named routines landed on 2026-12-07 too (`EventType.ROUTINE`, Actor and Manager types; the Start a routine and Stop a
routine Blocks; `RoutineNaming`; `rename_routine` is a command but not a tool, since the tool list is at its token budget,
so agents rename in the files; removing a routine's last Event or its type leaves its Blocks unchosen,
`unchoosingGoneRoutines`; `ROUTINE_NEVER_STARTED` in the health checks). A medium review found eight problems, all fixed
in their own commits: a Block could start a routine only a sibling type has, a rename missed Kotlin that alone used the
generated members, deleting a type left Blocks naming a routine that no longer existed, the routine Event's description had
restarting backwards, the health check missed hand-written Kotlin and matched partial names, a routine started by another
began on the same frame or the next depending on their names (each routine's run is now noted before any runs), the same
routine was reported once per overriding type, and an Event with a missing or invalid name couldn't be renamed. The
integration project builds with named routines in a type of its own, a family, and a Manager type.

A custom Block that takes time landed on 2026-12-07 too (`customBlocksTakingTime`, `CustomBlockRoutineCode`): one holding a
Block that takes time, or calling one of its own type that does, is a routine its calling routine steps at most once a frame
(`_frame`) and waits for; only its own type's routines and such custom Blocks may call it, a call while it runs starts it
over, and it has no result, local values, or Run the parent's Event. A medium review found six problems, all fixed in their
own commits: a Manager type's call of its own custom Block by its name didn't count, other types' and Kotlin's calls of one
that started taking time went unnoticed, the custom Blocks taking time with it weren't checked for local values and Run the
parent's Event, a Manager type worked its set out on every question, and the first routine of a function was found only
when it came first. The integration project builds with it in a type of its own, a family, and a Manager type.

Local values in routines and in custom Blocks that take time landed the same day (`RoutineLocalsCode`): those their Blocks
change are fields of the function's own, starting over whenever its run counter shows a new run, and the others stay
constants. A medium review found no bug; its two notes (the `LocalValues` KDoc and this plan) are done. The integration
project builds with local values in a state routine and in a custom Block that takes time. What is left of Things that take
time is listed there: the moving Blocks belong with Moving, sensing, and reacting, so next is the project's own words that
take time.

The project's own words that take time landed the same day (`@BlockSentence(step = …)`, a 0.9.1 change to
`tool-creator-api`; `KotlinWord.step`, `BlockScope.timeWords`, `CustomBlockCallCode.stepConditionOf`): a routine calls the
function, then from the next frame on its step, a `(deltaTimeInMilliseconds: Int): Boolean` function beside it, until it
returns false, and a custom Block calling one takes time. The reader offers no word whose step is missing, of another shape
or class, private, or (for a public word) protected, nor a property naming one. A medium review found seven problems, all
fixed in their own commits: a nullable step, a protected step of a Manager, a property naming a step, imports of a call left
as a comment, caches growing with every change of the words, and the step's first frame, which now follows Wait's; a step
several routines wait on is called by each, which `@BlockSentence`'s KDoc now says (it reports a state). The integration
project builds with such words, top-level and a Manager's, in a routine and a custom Block.

`02-gameplay-in-words.md` → Things that take time now waits only on the moving Blocks.

Watching for a change landed on 2026-12-07 too, as a switch of the if Block rather than an Event (`whenBecomesTrue`, "Only
as it becomes true"), so every rename, delete, and usage reaching conditions reaches it and a section around it says when
it watches: it keeps its answer as a check cadence does (`CheckCadenceCode`), only in an everyFrame Event outside repeat
and With Actors sections, comparing with the last time it ran. A medium review found six problems, all fixed in their own
commits: a Manager type carried its answers into a new Scene (now watched afresh), a change elsewhere in an Event could put
one where nothing is watched (`validateWatchingKept`), a file edited by hand left one quietly unwatched (its code now says
so), its description overstated a section's first run, the value-type rule now names switches, and KDoc was rewrapped.
The integration project builds with watched if Blocks in a family and a Manager type.

The by-type lists landed on 2026-12-07 (`ActorListsCode`, `GeneratedActorLists`): one generated Manager per Kubriko
instance, created by the wiring beside `GeneratedScenes` (and reported among the Managers a wiring changed by hand
doesn't create), keeps each class's Actors behind one generic function (`of<Wall>("Wall")`), made again only once
`allActors` is a new list. Its text names nothing of the project's, so it lives among core's resources as real Kotlin,
which scene-runtime's tests compile and run (`GeneratedActorListsTest`: order, reuse without allocating, instances apart,
threads). With Actors, Move towards the nearest, the distance condition, the registry's lookups by name, and custom
Events sent to a type's Actors all go through it. A medium review found five problems; four are fixed, each in its own
commit with a test: a registry changed by hand stopped compiling (lookups by name now narrow through each class's own
`_actorsOfType`, and the registry kept its signatures), a game wired by hand without the Manager crashed (it is looked up
through `GeneratedActorLists.of`, which stands in for it), a list was made again whenever any Actor came or went (now only
when its own class's did), and a list from a Scene that changed meanwhile could replace a newer one. The fifth, the
registry checking each Actor's class again, no longer holds, since a name a class doesn't know hands it the whole Scene.
A second medium review, over those fixes, found six more; all are fixed in their own commits: a Manager type's lists
weren't looked up in the Scene editor, each Actor of a game wired by hand got a stand-in of its own (now one per Kubriko
instance, let go at the first lookup after it is disposed, since a Kubriko instance tells no one), the game's thread could
spin on the lock (it now does without the lists for that one lookup), a disposed instance's error came from inside the
stand-in, an Actor class imported `get` it no longer used, and a KDoc claimed more than it should. The one without a test
is the lock, which nothing outside the class can hold. The integration project builds with all of it.

Sensing landed on 2026-12-07 too. Numbers an Actor senses (`NumberValue.Sensing`: `distanceTo` and `directionTo` the
nearest Actor of a type or the other Actor, and `actorsWithin`, how many of a type are near; `SensingCode`), a condition
comparing any two numbers (`Compare`), so "within a distance" and "the nearest" need no conditions of their own, and a
condition telling whether an Actor can see one of a type (`CanSee`: a distance, an angle around the direction it faces,
and the types whose Actors' boxes block its sight). Sight goes through `GeneratedSight`, written word for word from core's
resources as `GeneratedActorLists` is, so scene-runtime's tests run its geometry against the engine (`GeneratedSightTest`);
everything reads the by-type lists and allocates nothing. Only Actor types sense; deleting a sensed type leaves its numbers
unchosen, deleting the type sight looks for takes the check with it, and deleting a blocking type drops only it. A medium
review ran over each part. The first's three findings are fixed, each in its own commit: a whole number taken from the
distance to an Actor that isn't there repeated without end (it counts none now), whole fields offered the distance and
the direction (only the count now), and an unchosen sensed type, which every choice in Creator allows, is now described to
the AI as sensing nothing. The second's five are all fixed with tests, each in its own commit: a box only touching the
line of sight, or holding where either Actor stands, blocked it; a negative distance or angle from a file or a deleted
Property's starting value passed (refused and clamped, the count's distance too); the Rules section didn't name the type
looked for; a condition naming a type twice related to it twice (every kind of condition now once); and a new blocking
row was saved without a type. The integration project builds with all of it.

Walk to landed on 2026-12-07 (`MovingBlock.WalkTo`, `PlaceValue`, `MovingCode`, and `GeneratedMovement` among core's
resources, run by scene-runtime's `GeneratedMovementTest`): in a routine of an Actor type, it moves the Actor through its
velocity to a point, where it started, the other Actor, or the nearest Actor of a type, landing on it rather than passing
it, and carries on at once when an Actor it follows is removed. The update clears the walk's velocity on a frame none ran,
unless something else set the velocity since. A medium review found five problems, all fixed in their own commits with
tests: a velocity set after the walk stopped was cleared (both of the first two findings), a frame taking no time gave a
huge velocity, an other Actor of unknown type had a fallback no routine reaches (removed; it is a comment), and a Manager
type's custom Block holding only Walk to counted as taking time. The integration project builds with it.

The rest of Moving and Places landed on 2026-12-07: Follow, Keep away, Wander, Patrol (`PatrolCode`), Turn towards (which
turns the body), and Slow to a stop, the condition telling whether the Actor the last moving Block went after was gone
(`LostActor`, `_hasLostActor`), a word's `SceneOffset` parameter taking any place (`PropertyKind.PLACE`, `PlaceValueCode`), and
Markers (`PlaceValue.Marker`, `SceneMarker` among core's resources, placed through `place_actor` with `SceneMarker`, drawn by the
Scene editor's overlay, with a health finding for a name no Scene has). A medium review ran over the moving Blocks, and all its
findings are fixed. A second ran over the place parameter and Markers and found six problems; five are fixed in their own commits
(a Marker offered and placed in a project without generated code, a Manager type's place field not marking a place only Actor
types have, the overlay measuring names on every frame, picking going through every Actor, and an unused `isMarker`), and one
didn't hold: an existing type named `SceneMarker` needs no migration, since there is one project format until the first release.
The integration project builds with all of it.

Next is `02-gameplay-in-words.md` → Interacting, then the navigation plugin's question.
No eval request asks for an Actor's name, a value for a new Actor, a Block acting on the other Actor, a list, or states yet; add them when a live
run (`EvalSetLiveTest`) is spent on the next items.

## Working with the live app

- **Only headless.** The end-to-end checks and anything else that opens Creator's or a game's window never run on the user's Mac,
  where they would take the screen and the focus while the user works. Run them under Xvfb on Linux: publish to Maven Local as
  `:creator:run` does (`./gradlew :publishCreatorLibraries -Pcreator.localKubriko=true`), then `KUBRIKO_CREATOR_E2E=true
  KUBRIKO_CREATOR_VERSION=0.9.1-creator xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :creator:test --tests "*endToEnd*" --rerun`,
  and look at `creator/build/end-to-end/<scenario>`; or dispatch `Tests`, whose `creator-end-to-end` job keeps the images as an
  artifact. On this Mac, a Linux container under Colima works: an `eclipse-temurin:21-jdk` image with `xvfb`, `libgl1`,
  `libfontconfig1`, and the X libraries, the repository copied into a volume (`docker cp`, never the host's build folders), a
  JetBrains Runtime 21 for linux-aarch64 unpacked and named in `org.gradle.java.installations.paths` (foojay has none for it),
  `-Pkotlin.internal.mpp.allowMultiplatformPublicationsOnUnsupportedHost=true` on the publish (Kotlin/Native has no
  linux-aarch64 host) with CI's three `publish…ToMavenLocal` tasks, and Playwright's Chromium in `KUBRIKO_CREATOR_CHROME` for
  the web step. Unit tests and offscreen snapshots (`uiTest`) open no window and run anywhere.
- Never recompile `:creator` while the user has `:creator:run` up.
- The integration test, which builds but opens no window: `KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=0.9.1-creator
  ./gradlew :creator:template:test --tests "*ProjectTemplateIntegrationTest*" --rerun` (after `./gradlew :publishCreatorLibraries
  -Pcreator.localKubriko=true`, until 0.9.1 is on Maven Central; `everyTargetBuilds` also needs the Android SDK and Xcode).
