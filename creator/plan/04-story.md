<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Story

Who is in the game, what they say to each other, and how the story moves on, written the way a writer would write them and
generated into ordinary Kotlin like everything else. It builds on `03-gameplay-in-words.md` (states, routines, interacting,
the page) and on custom Events (`02-reuse-and-traits.md`), and is proven on the Village fixture before Tesselar gets its
first storyline (`08-tesselar-gameplay.md`). A game without a story never sees any of it.

Each part lands with its commands, its files described for the AI (`@Description`), generator tests, golden code, and a line in
the digest.

## The cast

A character the story names is more than an Actor type: "the smith" is one particular villager, wherever she is.

- **A cast member** (`.kubriko/cast/<Name>.json`, Creator-owned, committed): a name the player sees (a string resource), an
  Actor type, a portrait sprite, a description, and the Property values that make this one differ from others of its type.
  Placed in a Scene like an Actor, at most once per Scene; the Scene editor lists the cast beside the types.
- **Referring to one:** every Block field, condition, and rule that takes an Actor also takes a cast member ("Walk to the
  smith", "If the smith is within 200"). A member who isn't in the game right now (another Scene, not yet streamed in, or
  gone for good) makes a Block targeting them do nothing and a condition about them false, and "the smith is here" and
  "the smith is gone for good" are conditions, so a story can tell the cases apart.
- **Generated code:** one field per member in a generated cast holder, set when their Actor is added and cleared when it
  is removed, so a reference costs a field read, never a search.
- **Games that place their own Actors** (Tesselar's regions and chunks) say through the generated registry which Actor is
  which member when they create it, and what became of the ones they removed.

## Conversations

- **A conversation** (`.kubriko/conversations/<Name>.json`): lines, each with a speaker from the cast (or the player, or a
  narrator) and a text; choices the player picks from; conditions on lines and choices; Blocks run at a line ("Give 3
  ore", "Send QuestAccepted"); jumps and named sections; and an end. Every text is a string resource of the game
  (`strings.xml`, keys Creator names and keeps on a rename), so a game can be translated.
- **Written like a script:** the editor is a page in the form a screenplay writes dialogue, a speaker's name and their
  line, choices as a list with what follows each indented, conditions in brackets before a line. Typing a known speaker's
  name starts their line; pasting a script makes lines of it, with what didn't parse shown before anything changes.
- **Playing one:** "Start the conversation {name} with {actor}" takes time, so a routine carries on when it ends; "When a
  conversation with it starts" and "ends" are Events of the speakers, so walking up, turning to face each other, and
  holding still are Blocks the game decides, not something built in. "Say {text} for {seconds}" is a line with no
  conversation, for what characters say in passing.
- **Showing it:** the generated code exposes the line being said (speaker, portrait, text, how much of it is shown, the
  choices) as state a Composable reads. A game made from the template gets a default text box as one of its own
  Composable files (Principle 7: the game's UI is its own Kotlin); Tesselar draws it in its own `ui`.
- **Generated code:** a function per conversation that is a `when` over the line reached, kept as an `Int`, with the
  conditions and Blocks inline. No interpreter reads the file at runtime, and it isn't shipped.
- **Health checks:** a line no path reaches, a choice with one option, a speaker no Scene places, a conversation nothing
  starts.

## The storyline

- **Facts:** what the story remembers ("met the smith", "ore collected: 3"), the Properties of a Story Manager type made
  with the first storyline, so every Block and condition that reads a Manager's Property reads a fact, with no second kind
  of variable to learn.
- **Beats** (`.kubriko/story/<Storyline>.json`): a storyline is its beats, each with a name and a text for the player's
  journal (string resources), what makes it start (the beat before it finishing, or a condition, so a side story starts
  whenever its condition holds), Blocks run when it starts, what finishes it (a condition, or a custom Event being sent),
  Blocks run when it finishes, and which beats follow, by condition where the story branches. Several storylines run at
  once: a main one and any number of side ones.
- **Reacting to it:** "When the story reaches {beat}" and "finishes {beat}" are Events on any type; "the story is at",
  "is past", and "hasn't reached" a beat are conditions and rule conditions, so a villager's routine can depend on the
  story in one line.
- **The editor:** the storyline as an outline in words, a beat per paragraph ("The smith needs ore. Starts when: the
  player has talked to the smith. Finishes when: ore collected is 3 or more. Then: The sword is forged."), with a map of
  the beats and their branches beside it, each beat opening the conversations and types that name it (find usages).
- **Generated code:** an `Int` per storyline in the Story Manager, its conditions checked with the watches of
  `03-gameplay-in-words.md` (once a frame, or at a cadence), and its Events as calls to the types that have them, as custom
  Events are sent.
- **The screenplay:** a beat can name the screenplay page that describes it, the page shows the beats written from it,
  and the writers' room offers to turn a page's story into beats, cast members, and conversation drafts as one change the
  user keeps or undoes.

## Saving progress

- **What is saved:** the facts, each storyline's beat, each cast member's state (here, gone for good, where they stood), and
  whichever Properties a type marks as saved, through the persistence plugin. Save and Load Blocks, and an autosave when a
  beat finishes, on by default once a game has a storyline.
- **Saves outlive changes to the story:** facts, beats, and cast members are saved under IDs that a rename keeps, a deleted
  one is dropped on load, and a new one starts at its starting value, pinned by tests that load a save written before each
  kind of change.

## Trying a story out

- **Starting from a beat:** Play's menu starts the game at any beat, with the facts as the beats before it leave them (each
  beat's finishing condition made true the simplest way, shown and editable before starting), so the tenth beat is tested
  without playing nine.
- **Seeing it while playing:** the facts, the current beats, and the conversation line in a panel beside the console, with
  the story's Events in the console as they happen.
- **Rehearsing it** (`07-rehearsals.md`): the test kit gains "start at a beat", "choose", and "the story reaches", so a
  storyline's path is a test the assistant writes with it.

## The AI

The cast, conversations, and story files are described for the AI where they are defined, and renamed and deleted through the
one rename and delete of `01-proof-and-foundations.md` → The AI's tools; the digest lists them in a line each. The system prompt says a character the story names is a cast member, something said is a conversation, and
something the story waits for is a beat, never a toggle and an If. `EvalSet` gains requests that should end in each
("the baker asks for three apples and thanks you when you bring them").

## Order

The cast, then conversations (the page, playing, showing), then facts and beats, reacting to the story, saving, starting
from a beat, the panel, and the screenplay's and the writers' room's part.
