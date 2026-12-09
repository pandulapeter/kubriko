<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: generated code, infrastructure, and the type store

Findings to turn into plans (`README.md` → Order, step 3). Unverified, as found at `d987efa4c`.

- **G4** MED C DECISION: ActorClassCode.kt:37, GeneratedMovement.kt:56 movement delta capped coerceAtMost(33) -> slower at low fps, out of step with timers. Sub-step or cap only hitches (>100 ms).
- **G5** LOW C: RoutineCode.kt:168-175 Wait drops overshoot; periodic routines drift vs Timers.
- **G11** LOW S: ConditionCode.kt:107,152,153 inconsistent fallback for unchosen key / impossible state; make false.
- **G12** LOW S(lifecycle? treat C): ScenesCodeGenerator template ~175-237: currentScene/loading unsynchronised across tick + batch threads; lock load.
- **I1** MED C: template/ProjectUpgrader.kt:94-103 + commands/project/UpgradeProject.kt:39-45: upgrade re-computes changes instead of applying the confirmed diff; per-file writes with no rollback; skipped files silent. Pass confirmed ProposedFileChange list, applyAll, reject if changed.
- **I5** LOW-MED C: core/project/FileCheckpoints.kt:64-84 copies whole project on first AI turn (readBytes), never pruned in session.
- **I8** LOW-MED C: Windows reserved names (CON, PRN, AUX, NUL, COM1-9, LPT1-9) accepted (NameFlaw.of shared by SceneNaming.kt:22-33, DocumentNaming partProblemOf, PageNaming, BlockTypeNaming).
- **I17** LOW C: templates/starter/build.gradle.kts.template:77 packageName = gameName unsanitized (template version bump).
- **I21** LOW ? C: gradle/ToolingOutcome.kt:31 stopTimeout INFINITE.
- **M4** MED S(sync)/C(logic): BlockTypeStore.kt:297 regenerate not @Synchronized vs convertToCode/save/delete/load (BlockTypesController.kt:304-315).
- **M5** MED C: BlockTypeStore.kt:343-361,368-373 hand edits to generated support files (registry etc.) never reported, can't be discarded (found() filters to typeNames; DiscardChangesMadeByHand).
- **M10** MED C perf: whole project regenerated + walked per 100 ms batch (BlockTypeStore.kt:299,324-342, KotlinWordFiles.kt:38); memoize per type, stamp-check folders.
- **M14** LOW C: case-only type rename refused as TYPE_TAKEN (BlockTypeNaming.kt:63) (with C7: message fix is simple).

Narrowed by what already landed:

- G11: the fallbacks for a key not chosen and a Result a custom Block lacks are deliberate and pinned by tests
  (`anyComposeKeyIsHandledAndUnknownOnesAreLeftOut`, `aResultACustomBlockDoesNotHaveIsItsKindsDefault`). Left is one
  inconsistency: a state that doesn't exist reads false even under "not in". Choose one rule for broken references.
- G12, with what the fix of G6 (`1c9be9846`) left: an Actor of the old Scene whose added Event runs on the batch thread
  after the queues were cleared, but before `removeAll` took effect, can still queue a custom Event into the new Scene.
  Stamp each queued send with `sceneChanges`, in the same change that synchronizes `currentScene` and `loading`.
- M4: `regenerate` is synchronized with the writes (`b58c54209`); what is left is whatever the logic still gets wrong
  when a regeneration and a conversion or a load interleave.
- M14: a rename differing only in capital letters is refused with an honest reason (`5bb3352de`), for types, custom
  Events, and folders. Left is making it work: `BlockTypes.rename` saves the new file and deletes the old, which on a
  disk that ignores capital letters is the same file.
- G14 (nothing runs the generated code) is `01-proof-and-foundations.md`'s first item, not repeated here.
