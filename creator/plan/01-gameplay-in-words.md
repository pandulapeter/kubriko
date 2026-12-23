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

## The Village fixture

The fixture is `VillageFixture` (`../CLAUDE.md` → Modules). Each part of this file adds to it as
it lands, with a behavior test of what it added, and `02-story.md` adds its conversations and its storyline.

## Order

The release of 0.10.0 first, with Tesselar moved onto it from its local build, then the state while playing, then the page, typing a line, and the sentence pass,
and the far-off sleep and Actors made by the game itself before `07-tesselar-gameplay.md` starts.
