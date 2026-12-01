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
specific to it: every part is first proven on the Village fixture below, a small game made from the template.

Everything is generated into ordinary Kotlin, as now: no interpreter, no event bus, and no allocation per frame. The words are
a way of showing and entering the Block model, never a language of their own: the files stay the JSON they are, and a sentence
that matches nothing is never kept as text that silently does nothing.

Every addition lands with its command, AI tool, generator tests, a case in `EveryBlockTypes`, and `GeneratedCodeGoldenTest`
pinning its code, as every Block does (the actors package's `CLAUDE.md`).

## The project's own words

A game past a few Actor types has mechanics no built-in Block names: Tesselar's obstacle steering, pathfinding, gaits, terrain
queries, squad tokens, and its cuboid drawing. They stay Kotlin, hand-written and fast, and the project says in that Kotlin what
each is called, so Blocks compose them. This widens custom Blocks' Kotlin body (`01-reuse-and-traits.md`) from one function
Creator writes to any function the project already has.

- **Annotations in the library** (`tool-creator-api`, common code, source retention, so they cost a game nothing at runtime; a
  library change, released before Creator relies on it). Creator reads them from the project's sources (the scan that already
  finds its classes), never by loading classes, so a project that doesn't compile keeps its words.
  - `@BlockSentence("Walk to {place} at {speed}")` on a function makes it a Block: on a member of a class, for the types that
    extend that class; on a Manager's member, for every type (reached through the generated Manager field); on a top-level or
    extension function, for the types its receiver fits. Its parameters are the sentence's fields, by their Kotlin types
    (numbers and Kubriko's scene types, text, toggle, color, a key, an enum as a choice, an Actor class as an Actor of that
    type, a `SceneOffset` as a place), each with the default the function declares.
  - On a function or property with a result, the sentence is a value ("the distance to {actor}", "the time of day") or, for a
    Boolean, a condition ("it is night", "{actor} is within {distance}").
  - `@EventSentence("When it is struck by {attacker}")` on an open function makes it an Event of the types extending its class:
    the generated class overrides it, calls the parent's first unless told not to (Run the parent's Event exists), and its
    parameters are values its Blocks take, an Actor parameter being `other`.
  - A category and an icon for the Palette, and a description shown where a built-in Block shows its own.
- **A Kotlin parent.** An Actor type or Manager type can name a hand-written open class as its parent, as it names another
  type today (`ActorTypeFamily`). The generated class extends it, passes its constructor's parameters through (they become
  Properties a placed or created Actor must give), and leaves to it whatever it already does: its look, body, collision, and
  Traits. So how an Actor is drawn can stay Kotlin while what it does is Blocks, and appearance settings are offered only
  where the parent leaves them open.
- **Kept in step.** A sentence, parameter, or function renamed in Kotlin is followed by the Blocks using it where the change is
  unambiguous (the same function with a new sentence), and is otherwise a health-check error on each Block with the old
  sentence shown, as a missing choice is; find usages lists a word's Blocks, and its row opens its Kotlin
  (`05-kotlin-in-creator.md`). Two words with the same sentence in one scope are refused where they are declared.
- **Their cost stays visible.** A word can say it is expensive (a ray cast, a path search): a condition using it is then
  checked at a cadence instead of every frame, staggered across the Actors of the type, with the cadence shown and editable
  on the rule or Event that uses it. This is the generated form of the probe and path-search budgets Tesselar keeps by hand.
- **The AI:** `get_block_catalog` lists the project's words beside the built-in ones, in the same shape; the system prompt
  says to look there before writing a Kotlin Block, and to propose a new word (Kotlin with a sentence, and its test) when the
  same Kotlin Block would be written twice.

## States

Most characters are in one of a few states, and the question "what is it doing now" has one answer. Tesselar writes this as a
sealed interface and a first-match ladder resolved once a frame; GameMaker users write it as a number and a switch.

- **States on a type:** named, each with Events of its own (when it starts, every frame while in it, when it ends) and with
  any other Event limited to it ("When it collides with a Wall, while Fleeing"). One starting state. A state can carry an
  Actor ("Fleeing from {scarer}"), which its Blocks reach by that name.
- **Rules:** an ordered list read top to bottom every frame, the first whose condition holds deciding the state: "If a Goblin
  is within 300: Flee from it. If it is night: Sleep. Otherwise: Wander." A rule that picks an Actor ("the nearest Goblin
  within 300") hands it to the state. Rules can sit in groups that only apply in some states, and a "Switch to" Block changes
  state from any Event, holding until a rule above it says otherwise. A rule can have a minimum time in its state, so nothing
  flickers at a threshold.
- **Families:** a child adds states and puts rules before, after, or in place of its parent's named groups, which is how
  Tesselar's dog adds its own calm behavior to what every animal does.
- **Generated code:** an `Int` per state, a `when`, one field per carried Actor (set when the state starts, cleared when it
  ends or the Actor is removed, which ends the state), and the rules as one function. Nothing allocates, and a state's Events
  are functions of their own.
- **The editor:** a States section of the type editor, the rules as a list of sentences that reorders by dragging, each state
  opening its Events, and the state shown on each Actor while the game plays (`09-debugger.md` shows why a rule won).
- **Conditions and values:** "it is {state}", "{actor} is {state}", the time spent in the state.

## Things that take time

"Walk to the well, wait two seconds, look around, then walk home" is four lines to say and a state machine to write.

- **Blocks that take time:** Wait, Wait until a condition, and every moving Block below; the project's own, as a word whose
  function says when it is done (a start and a per-frame step returning whether to go on, so nothing allocates).
- **Routines:** a run of Blocks containing any of them, generated as a step counter advanced by `update`. One per state
  ("While Patrolling: …", restarted when the state starts, ended with it), and named ones on a type, started and stopped by
  Blocks. If, Repeat, and "Repeat forever" work inside. A custom Block that takes time is a routine other routines call and
  wait for. Blocks after one that takes time run on the frame it finishes.
- **Placement:** a Block that takes time outside a routine is a `PlacementProblem` naming the fix (moving it into the state's
  routine), never a silent wait.
- **Paused games and removed Actors:** a routine stands still while the game is paused and ends with its Actor; one waiting on
  another Actor that is removed carries on with the next Block, and a condition tells whether that happened.

## Moving, sensing, and reacting

Built-in Blocks for what characters do in most games, working without any Kotlin in a game made from the template; a project
with mechanics of its own (Tesselar) uses its words for the same things instead.

- **Moving:** Walk to a place, Follow an Actor at a distance, Keep away from an Actor, Wander within a distance of a place,
  Patrol through places, Turn towards, and Stop, each at a speed and each taking time. They share one generated movement
  step, so a new one costs one emission.
- **Places:** a point with a name placed in a Scene (a built-in Marker type, shown only in the editor), an Actor, the place
  the Actor started, or a pair of numbers, as one value type every field shares, as `NumberValue` is for numbers.
- **Getting around obstacles:** find out first what the collision plugin's masks give a path search and a steering step. If a
  grid search over the solid Actors of a Scene fits the engine's rules, it becomes a published plugin of its own
  (navigation: a clearance grid rebuilt when the solid Actors change, one budgeted search a frame, and steering along the
  route), so the moving Blocks go around walls; until then they go straight and stop at what blocks them, and say so.
- **Sensing:** "an Actor of a type is within a distance", "it can see an Actor" (within a distance and an angle, nothing solid
  between), the nearest and the number of them, the distance and direction to an Actor, as conditions and values. They read a
  by-type list the generated code keeps per type that something asks about (moved here from `15-later.md`, since rules ask
  every frame), never the whole Scene.
- **Watching for a change:** "When {condition} becomes true" as an Event ("When hp is 0 or less", "When the Player comes
  within 200", "When it is night"), generated as one comparison a frame with the last answer kept.
- **Interacting:** a type can be "something to interact with" (a distance, a prompt text, and whether it is on offer now, a
  condition), and one type is the one who interacts, with a key and a gamepad button. Events: comes into reach, leaves it,
  and is interacted with; the nearest one on offer is the only one offered, and a Manager type's text can show its prompt.

## Reading and writing in words

- **The page:** an Actor type or Manager type shown as a page: a heading per state and Event, a sentence per Block, rules as
  a numbered list, If and Repeat indented. The same model as the cards, switched in the editor's header, with selection,
  drag and drop, undo, and find usages working in both. It copies as plain text, and is what the AI reads
  (the notation `get_actor_type` returns becomes these sentences, so the user and the AI see the same words).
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
  sentence with its fields in place, said the same way on the card, on the page, and to the AI, and pinned by a test
  listing them all.

## At Tesselar's scale

- **Hundreds of Actors with states and rules** stay within the engine's rules: a benchmark (`CreatorBenchmarkTest`'s kind)
  generates a type with states, rules, and a routine, runs 500 of them on a manual tick, and fails on any allocation per
  frame or on a time per frame above its recorded budget.
- **Sleeping while far off screen** ("Sleep while far off screen", moved here from the Traits): generated Actors are always
  active today, which a streamed world can't afford.
- **Actors made by the game itself.** A game that spawns its Actors from its own records (Tesselar's chunks) creates a
  generated type through the generated registry by its name with its Property values, and reads them back to save where a
  mover ended up, without a Scene file.

## The Village fixture

A small top-down game made from the template and kept beside the Breakout fixture: a player, villagers with states, rules,
and routines, a guard that patrols and chases, an animal that flees, and a door to interact with. Each part of this file
adds to it, the integration test builds it, an end-to-end scenario plays it and checks by the Actors' positions that a
villager went home at night and the animal fled, and `03-story.md` adds its conversations and its storyline. It becomes
the fifth demo game's starting point (`14-demo-games.md`).

## Order

The project's own words first (sentences on functions, then values and conditions, Events, and a Kotlin parent), since
Tesselar's migration starts from them and the rest calls them. Then States, things that take time, watching for a change,
sensing with the by-type lists, the moving Blocks and places, interacting, and the navigation plugin's question. The page,
typing a line, and the sentence pass come once States and routines exist to show, and the benchmark and the far-off sleep
before `07-tesselar-gameplay.md` starts.
