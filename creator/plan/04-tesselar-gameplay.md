<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Tesselar's gameplay in Creator

Making Creator the editor Tesselar's gameplay is written in (`~/Projects/Tesselar`): what its characters, animals, enemies,
and story do becomes states, rules, routines, conversations, and beats, read and changed in words, while what makes them
possible (steering, what its terrain blocks, collision, gaits, the cuboid drawing, debris, the car's handling) stays hand-written
Kotlin that those words call. The rest of working on Tesselar in Creator (its editors, every target, its rendering) is
`07-tesselar.md`.

**How it is done** is the demo games' way (`11-demo-games.md`): through Creator and its assistant's tools, never by
editing Tesselar's `.kubriko/` files by hand. The moment something can't be said in Creator without losing behavior,
speed, or clarity, the work on Tesselar stops, Creator gains what is missing (as a plan item of the file it belongs to,
with its tests and review), and the work carries on through the improved Creator. What Creator gains is for every game:
a Block, word, or setting that only Tesselar could use belongs in Tesselar's Kotlin as one of its words instead.

**Every step changes Tesselar as part of the step,** in commits of its own in that repository following its conventions,
built against a `publishToMavenLocal` of this one, and is done only when Tesselar's tests pass, its four targets build,
and the measurements below hold.

## Opening it as a Creator project

- **Opted in** (`01-project-upkeep.md` → Existing projects): `.kubriko/project.json` naming `:gameplay` as the module that
  holds the types, a `CreatorEntryPoint`, and the generated package beside `gameplay`'s own.
- **Its own Kubriko instances.** Tesselar builds its instances itself (`LogicWorld`, `GameSession`), so the generated code
  doesn't make one: it hands `LogicWorld` its Manager types and its registry, which that file adds, shown as a diff.
- **No Scenes.** Its world is a region, so Creator's Scene list stays empty and Play starts the game as it is.
- **Its notes.** Its `CLAUDE.md` files are what the assistant reads there (`02-kotlin-in-creator.md`); its screenplay
  starts from what they and the game already say (Write the screenplay).

## Its words

The sentences of what stays Kotlin, added where the code is, a collaborator at a time, each with the rehearsal that shows
the Block does what the function did:

- **Moving:** `ObstacleSteering`, the routes `plugin-navigation` finds over its terrain, `CompanionPursuit`, `PlayfulOrbit`, `TurnEasing`,
  swimming and the shore, the home tether. "Walk towards {place}", "Flee from {actor}", "Keep up with {actor}", "Circle
  {actor}", each taking time, with the probe and path-search budgets as the words' cadence.
- **The body:** `NpcGaitAnimator` and `ActionAnimation` ("Play the {animation} over its walk"), terrain seating, coming
  apart.
- **The world:** `TimeManager`, `WeatherManager`, `TerrainManager`'s queries, `SceneQueryManager`, and `ChunkManager`'s
  forgetting and retiring, as values, conditions, and Blocks.
- **The fight:** `CombatManager`'s strikes and score, `SquadManager`'s bearings and attack token, the projectiles and
  particles, the shockwave, `Hittable`'s hit as an Event.
- **Riding:** what a `Mount` offers and `PlayerInteraction` as the interacting Events.
- `NonPlayerCharacter`, `Enemy`, and the collision base become Kotlin parents that keep only what their words need.

## Moving the behavior over

In this order, simplest first, each species one step: a rehearsal that pins what it does today (written against the
Kotlin, with a seeded `Random`), its `NpcState`s as states with their rules, its timers and sequences as routines, the
rehearsal passing unchanged, and its Kotlin behavior deleted, leaving the words.

1. **`Character`:** wandering, idling, the home tether, sidestepping the player, the passing chat, petting the dog, being
   struck down.
2. **`Duck` and `Duckling`:** fleeing, swimming and coming ashore, the brood following, playing, and gathering at night.
3. **`Dog` and `Horse`:** the companions' ladders, roaming, yielding, chasing, catching up, and what the horse does while
   ridden and after.
4. **`GoblinArcher` and `GoblinSwordsman`:** guarding, alerting the camp, the squad's bearings, the telegraphed attacks as
   routines a hit interrupts, staggering, and disengaging.
5. **The player's side:** the abilities' timings, cooldowns, and effects, getting on and off a mount, and the tap-placed
   walk, as far as they read better in words; input handling, the car's handling, and the camera stay Kotlin.
6. **The game's rules:** the score and combo, defeat and revival, the day's clock and what follows it, and what a camp
   is, as Manager types.

**Measured at every step:** no allocation per frame in the generated code (the engine's rules, checked with the test
fixtures' allocation measurement), and the logic tick's time with the whole of `map_01` resident no worse than before
the step on the desktop and the web, recorded in Tesselar's repository beside its tests. A step that costs frames goes
back to Creator's generator first, and to a word only when the generator can't close the gap.

## Placing them

- **Regions place Creator's types.** A region instance names an Actor type or a cast member with its Property values,
  beside the kinds it has today, and the region editor's instance list offers the project's types from the generated
  registry. Run as a tool until Creator hosts it (`07-tesselar.md`).
- **Streaming them.** `EntityRecord` gains the same generic kind, created and written back through the registry
  (`GeneratedActorTypes.create` and `valuesOf`, `ActorCreationCode`), with the cast's states told to it.

## Its story

Tesselar has no story yet, so this proves the cast, conversations, and storylines on a streamed world rather than moving anything over.

- **The cast and conversations:** named villagers placed in a region, the passing chat's place taken by lines they say,
  and a conversation with choices shown by a Composable in Tesselar's `ui`, in its own style.
- **A first storyline,** short and complete: a villager asks for a goblin camp to be cleared, the camp falling finishes
  the beat, and the villager's routine and lines change after. It covers a cast member whose chunk isn't loaded, a beat
  finished while its giver is far away, saving and loading mid-story, and starting from each beat. The story Tesselar
  goes on to tell is the user's, written in the screenplay.

## The Showcase's copy

`demo-isometric-graphics` is the flattened Tesselar. Generated code is plain, committed Kotlin, so it is flattened with the
rest; the copy's script learns the generated package, and the Showcase needs nothing of Creator.

## Done when

No decision about what a character, animal, or enemy does is left in Tesselar's hand-written Kotlin, a new species with
its behavior and a new side story can each be added in Creator without opening a Kotlin file, and an agent given
only a species' page, with no code, describes what it does in words that each of that species' rehearsals agrees with.

## Order

Opening it, then its words for moving and the body, then `Character`, and from there a species at a time with the words
each needs, placing them once the first is over, and the story last.
