<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# core-codegen (creator/core actors, actors/codegen, resources/codegen, scenes) at 6e8c1020a

Paths are under `creator/core/src/main/kotlin/com/pandulapeter/kubrikoCreator/` unless they start with `resources/` (`creator/core/src/main/resources/`).
Scratch evidence: `/private/tmp/claude-501/s/842241552096/scratchpad/core-codegen/` (`src/Fuzz.kt`, `src2/Repro.kt`, `repro/gen`, `bench/src/Bench.kt`).

### core-codegen-1 A Block that takes time and reads a Manager type's value generates code that doesn't compile
severity: high · kind: bug · effort: S · verified (minimal repro compiled, and hit by random projects)
where: `actors/codegen/RoutineCode.kt:176` (Wait) and `:241` (Repeat): `code += BlockCode(emptyList(), needs = NumberValueCode.needsOf(block.values.numbers, scope))`; and every `BlockCode(lines, needs)` that `MovingCode.startOf/waitingOf` and `PatrolCode` return (`MovingCode.kt:140-313`, `PatrolCode.kt:34-50`). Ordinary Blocks get `managers`, call `imports`, and place `needs` in `BlockCodeGenerator.blockCode` (`:156-164`); `RoutineCode.emitTimed`/`emitSection` never go through it.
scenario: a Manager type `Game` with the number `speed`. In a While in a state (or named) routine: `Wait(Game.speed)`, `Walk to … at speed Game.speed`, or `Repeat Game.speed times` around a Wait. The lookup field of `Game` is only declared if some other Block of the class names that Manager. Otherwise: `Repeats.kt:91 unresolved reference 'gameManager'`, `Waits.kt:90`, `Walks.kt:106`. The whole game stops building, from an ordinary choice in the value menu. Random projects also hit it for Wander, Slow to stop, and a Patrol Marker's name. By reading, a custom Block's or hand-written word's result used in such a value loses its import and Manager in the same way (that part is plausible, not reproduced).
fix: extract the `.copy(needs, imports, managers)` of `blockCode` into one helper (`BlockCode.withValuesOf(block, scope)`) and use it in `blockCode`, and in `RoutineCode` for Wait, Repeat, and MovingBlock, instead of `needsOf` in each. Tests: for every TimeBlock and MovingBlock kind and for Repeat, a type whose only mention of a Manager is that value, asserting the lookup is there. Also add such single-Block types to `EveryBlockTypes`, whose types miss this because their other Blocks name the same Managers.

### core-codegen-2 One solid Actor that jumps in its own update makes every later solid mover search the whole Scene on that frame
severity: medium · kind: performance · effort: M · verified (measured)
where: `resources/codegen/GeneratedSolids.kt:245` `if (farthest > drift && farthest.isFinite()) drift = farthest`, used by all as `reach = … + drift + …` (`:188`) and `isFreeAt` (`:201`).
scenario: `drift` is one number for the Scene. An Actor that wraps around the Scene's edge, respawns, or is teleported by a Jump to Block after the grid was rebuilt on that frame moves its mask by the Scene's width, so every solid that steps after it gets nearly every other solid as an obstacle, with a contact test for each. Desktop JVM, median of 100 frames, 32-unit boxes 80 apart, one mover jumping per frame:
  - 1,000 solids, 100 movers: 0.47 ms -> 4.6 ms
  - 5,000 solids, 100 movers: 0.24 ms -> 21 ms
  - 5,000 solids, 500 movers: 0.80 ms -> 111 ms
  With many movers that wrap around, some Actor jumps on most frames, so this is a steady cost rather than one hitch. Web and Android are likely worse (not measured).
fix: keep `drift` for small movements only. An Actor whose bounds moved more than a limit (for example its own size, or a grid cell) goes into a small reused `strayed` list (cleared in `refresh`) instead of raising `drift`; `findObstacles` also goes through that list by its current bounds, skipping those the grid already gave. Tests: a stray is still an obstacle at its new place on the same frame, and a counting test that the candidates of a far-away mover don't grow when another one jumps.

### core-codegen-3 States that switch to each other as they start overflow the stack, with no refusal or warning
severity: medium · kind: bug · effort: M · verified (by the generated code; the crash itself was not run)
where: `actors/codegen/StateCode.kt:218` `if (startedCalls.isNotEmpty()) appendLine("        if (!$REMOVED_FIELD) $START_FUNCTION_CALL")`.
scenario: "When idle starts: Switch to chase" and "When chase starts: Switch to idle" (or the same behind ifs that hold at once, such as two distance checks that overlap). Generated: `switchState -> _startState -> onIdleStarted -> switchState -> …` without end, which starts in `onAdded` as the Scene loads. The same loop through custom Blocks and custom Events is refused (`CUSTOM_BLOCK_RECURSION`, `CUSTOM_EVENT_LOOP`), and a file edited by hand is reported for custom Events; nothing in `commands` looks at states. A switch in an ended Event is guarded (`_isEndingState`), one in a started Event isn't.
fix: at runtime, count nested starts and stop once more switches ran inside each other than the family has states, logging which states; behind ifs only the runtime can tell. In addition a health finding for a loop of unconditional switches in started Events. Tests: a played test of the two states above that ends and logs, and one that a chain through all the states still works.

### core-codegen-4 Run the parent's Event inside With Actors hands the parent the section's Actor
severity: medium · kind: bug · effort: S · verified (minimal repro doesn't compile)
where: `actors/codegen/BlockCodeGenerator.kt:175` returns `scope.parentEventCall` unchanged, which is `super.onCollisionWithWall(other)`, while `OtherActorCode.withActors` names the section's parameter `other` too. `BlockKind.RUN_PARENT_EVENT` (`BlockKind.kt:40`) and the commands' validation don't refuse it there.
scenario: `Kid` inherits `Par`'s "touches Wall" Event and has With every Waits { Run the parent's Event }: `Kid.kt:28 argument type mismatch: actual type is 'Waits', but 'Wall' was expected`. Where the types fit (the sender of a custom Event is any Actor, or the section is about the same type), it compiles and the parent's Event acts on the wrong Actor, for example removing every one instead of the one touched. `InheritanceCopies.kt:73` already treats the combination as special.
fix: when any `other` is hidden, give the Event's own one a name before the section (`val _eventOther = other` at the start of the function where this combination is used) and call `super…(_eventOther)`. Refusing the placement (a `PlacementProblem`, and a comment in the code) is simpler if it is not wanted; commands and palette then agree. Test: this repro in the compile fixture, or the refusal.

### core-codegen-5 A Block that moves its Actor has to be remembered in SolidCode by hand
severity: low · kind: architecture · effort: S · verified (by reading)
where: `actors/codegen/SolidCode.kt:78-90` `movesItsActor` ends in `else -> false`; `codegen/CLAUDE.md` says "a new Block that moves its Actor belongs there".
scenario: the next moving Block (dash, orbit, knockback) compiles and passes every exhaustive `when`, but a solid type using only it counts as something nothing moves, so it is never pushed out of an overlap. Only prose guards it, and it shows only in a played game.
fix: make it a fact of the Block: a `MovesItsActor` interface for the Blocks that always do (all but `TurnTowards` of `MovingBlock`), or a parameter of `BlockKind` without a default for the movement kinds. Until then, a test going through `BlockKind.entries` that lists which move and fails on one in neither list. The rest of a new Block's path is well guarded: `BlockKind.of`, `BlockValues`, `emittedCode`, the editor's texts and icons are exhaustive, and a fixture test fails until every Block is used.

### core-codegen-6 Two shapes only a hand-edited file has don't compile, against "it compiles for every combination"
severity: low · kind: bug · effort: S · verified (random projects)
where: (a) `actors/codegen/ManagerTypeCodeGenerator.kt:152` imports `Color` only for a color Property, and `EventFunctions.kt:164` only for a color parameter, not for a color or key local value; (b) `actors/codegen/ManagerUiCode.kt:52` generates any `shownWhen`, while `ActorCountCode.countedTypesOf` only counts Events' conditions, so an actorCount one names a missing `GeneratedScenes.ACTORS_…`.
scenario: neither can be made in the editor or by a command (`LocalValues.KINDS` is number, text, and toggle; `isShownWhenAllowed` refuses the other), but definitions are files people merge and edit by hand, and one such line stops the whole build with an error in generated code. (a) would also bite whoever adds a color to `LocalValues.KINDS`.
fix: add the imports for local values where parameters get theirs, and generate a `shownWhen` that isn't allowed as `false` (as other impossible conditions are). Tests: one generator test each.

## Checked and found solid

- Compiling every combination: about 870 random projects (8 Actor types in families, 2 Manager types, 3 custom Events, shared and own custom Blocks, states, carried Actors, interaction, solids) generated without the generator ever throwing, and compiled with the Kotlin compiler. Beyond the findings above, the only errors were Kotlin Blocks with a bare `return` in a custom Block that gives a result, which is the user's own Kotlin. Not covered: hand-written words and parents, and the compiled random games were not played.
- Regenerating at scale: with 500 Actor types of 10 Blocks each, one edit regenerates in 22 ms without families, 54 ms in families of 10, and 79 ms in families of 100 (the first time takes 3.5 s); `BlockScope.of` 0.1 to 0.2 ms; loading every definition about 30 ms.
- Scenes at scale: with 5,000 Actors, writing after one change takes 15 ms (20,000: 40 ms), formatting 2 ms, a patch 0.7 ms, parsing 2.5 ms, and a refresh with nothing changed 0.1 ms.
- `GeneratedActorLists`: 20 looked-up types in a Scene of 5,000 Actors, one added every frame, costs 0.24 ms a frame, so the engine's `actorsOfType` isn't worth switching to.
- By reading: loads and Scene changes (last load wins, a failed one retried after a second, an Actor queued for the last Scene counted as its own, counts swapped with the Scene), queued sends dropped with their Scene, Blocks skipping removed Actors while sections and deliveries run over unchanging lists, camera following and shake across pause and Scene change, routine steps and restarts, if Block cadence, animations, line of sight, and switching state inside an ended Event.
- `ScenePatch` ordering and `SceneStore`'s locks, names index, and rollback of descriptions.
