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

Who is in the game, what they say to each other, and how the story moves on, written the way a writer would write them
and generated into ordinary Kotlin like everything else. It builds on the states, routines, interacting, and page of the
Actor types and on custom Events (`core/.../actors/CLAUDE.md`), and is proven on the Village fixture before Tesselar gets
its first storyline (`06-tesselar-gameplay.md`). A game without a story never sees any of it.

Each part lands with its commands, its files described for the AI (`@Description`), generator tests, golden code, and a line in
the digest.

## The storylines and the screenplay

- **The screenplay:** a beat can name the screenplay page that describes it, the page shows the beats written from it,
  and the writers' room offers to turn a page's story into beats, cast members, and conversation drafts as one change the
  user keeps or undoes.

## Saving progress

- **What is saved:** the facts, each storyline's beat, each cast member's state (here, gone for good, where they stood), and
  whichever Properties a type marks as saved, through the persistence plugin. Save and Load Blocks, and an autosave when a
  beat finishes, on by default once a game has a storyline.
- **Saves outlive changes to the story:** facts, beats, and cast members are saved under IDs that a rename keeps, a deleted
  one is dropped on load, and a new one starts at its starting value, pinned by tests that load a save written before each
  kind of change. Facts are Properties, which are named, not numbered, today, so every Property gains a stable `id` given at
  creation (as Scene Actors have one) and kept by renames, recorded in the format fixture. What a save holds besides the story
  is the cast members' Actors and the Manager types' Properties marked as saved; other Actors aren't saved.
- **Starting over:** who of the cast is gone for good stays so through every Scene but a restarted one, so a new game from the
  beginning clears them with the facts and the beats, in one Block.

## Trying a story out

- **Starting from a beat:** Play's menu starts the game at any beat, with the facts as the beats before it leave them (the
  beat's starting facts, kept in its storyline file and edited in the dialog Play's menu opens; on first opening they are
  filled from each earlier beat's finishing condition: a comparison of a fact with a constant sets the smallest value that
  satisfies it, a custom Event finishing a beat needs nothing, and anything else is left for the user, as the dialog says), so
  the tenth beat is tested without playing nine. The game reads the beat from `kubriko.creator.beat`, as every target's entry
  file reads `kubriko.creator.scene` into `KubrikoWiring.firstSceneOverride`.
- **Seeing it while playing:** the facts, the current beats, and the conversation line in a panel beside the console, with
  the story's Events in the console as they happen, read through the session's `ReadActors` command,
  extended with the Story Manager's facts and beats and the line being
  said.

## The AI

The cast, conversations, and story files are described for the AI where they are defined, and renamed and deleted through the
`rename` and `delete` tools (the commands package's `names/CLAUDE.md`); the digest lists them in a line each. The system prompt says a character the story names is a cast member, something said is a conversation, and
something the story waits for is a beat, never a toggle and an If. `EvalSet` gains requests that should end in each
("the baker asks for three apples and thanks you when you bring them").

## Order

Saving, starting from a beat, the panel, and the screenplay's and the writers' room's part.
