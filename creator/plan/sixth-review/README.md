<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: what is left

A review of Kubriko Creator (`creator/` and this folder) started at commit `d987efa4c` on 2026-12-09, under the
`codebase-review` skill: bugs, improvements, optimizations, and unintuitive UI, with liberty to rename and rearrange.
Its fixes are the commits after `d987efa4c` on `main`. This folder holds only what is not done yet; delete each item
as it lands, and the folder with its last one.

The findings below come from read-only reviewers at `d987efa4c` and are **not verified**: line numbers have moved,
and a finding may be wrong. Paths are under `creator/src/main/kotlin/com/pandulapeter/kubrikoCreator/` for the app
(`ui/…`, the root package), and under the named module otherwise.

## Order

1. **The fix batches** below, one after the other, each by one agent on the most capable model, in the main checkout.
2. **A regression read:** one fresh read-only agent reads `git diff d987efa4c..HEAD -- creator` against the commit
   messages, looking for a fix that breaks a caller, a documented usage, or another fix. What it finds is fixed in new
   commits. It must check these in particular:
   - `75a669728`: a Go to Scene Block naming the Scene already shown now does nothing. Look for templates, rehearsals,
     fixtures, documentation, and AI guidance that use Go to Scene to restart a level (Restart the Scene does that).
   - `5bb3352de`: a custom Event can no longer be renamed to a name differing only in capital letters.
   - `506670fec`: generated code changed by hand is kept when its type is deleted, renamed, or replaced.
   - `fdad7cb53`: consecutive edits merge into one undo step only while the same fields change.
3. **The plans** for the complex findings are written, verified against the code, and challenged (each says so
   under its header; W10, moved there from fix-3, S12, from fix-5, S18, S21, and S22, from fix-6, and S28, from fix-7, are not challenged yet): `workspace-and-shell.md`, `editors.md`, `assistant-and-commands.md`, and
   `generated-code-and-store.md` here, each opening with the order its plans go in. Nothing is owed on them until the
   user says to carry them out; then they go by the `codebase-review` skill's execution (section 4), a few plans per
   agent, re-checking each quoted snippet first, since the fix batches change code after the plans were written.
   Across the files: A12 lands before or with I5, I8 before M14, and S5 and S9 after fix-5's S1 and S8. Several files
   the plans add to are at or near the 500-line limit (`ui/WorkspaceScreen.kt`, `WorkspaceController.kt`,
   `BlockTypesController.kt`, `CommandExecutor.kt`); the plans say where the new code goes.
4. **The decisions** under Decisions are asked of the user, and the user is asked whether to carry out the plans.
5. The memory note `sixth-review.md` (date 2026-12-09, commit `d987efa4c`, the range of the fixes, the plans, and the
   decisions), with its line in `MEMORY.md`.

## Rules for a fix agent

- One build at a time on this Mac, and never while the user says the machine is busy: one agent, one Gradle run,
  waited for, with a timeout (25 minutes at most). Never `./gradlew --stop`. Leave no background process behind.
  Every Gradle run, a commit's hook included, has `GRADLE_OPTS="-Dorg.gradle.priority=low -Dorg.gradle.workers.max=2"`
  exported in its shell command, so Android Studio stays usable beside it; there is no hurry, and nothing is skipped.
- Per finding: verify it against the code as it is now; load `code-style` before the first edit and read the
  `CLAUDE.md` of every package changed; fix it with the test its logic needs (a test that pins a defect is run once
  without the fix and seen failing, which only the report says); update the `CLAUDE.md` lines, KDoc, and strings the
  fix makes stale. A finding that does not hold is dropped with one sentence why.
- A fix that turns out bigger than local and obvious (it changes threading, timing, lifecycle, a persisted format, or
  a contract between modules, has several reasonable designs, or runs well past a screen) is reverted from the tree
  and moved to the matching plan file here with what was learned.
- One finding, one commit, by the `commit-messages` skill, staging its paths by name (`git commit -- <paths>`, from a
  bash script: zsh does not split an unquoted variable holding several paths). The pre-commit hook compiles and tests
  the whole tree, so the tree holds nothing of the next finding while a commit runs. Never `--no-verify`, never push.
- A UI test that holds a drag, or leaves an animation or an auto-scroll loop running, drives the clock by hand
  (`mainClock.autoAdvance = false`), or `waitForIdle` never returns. Nothing that opens a window runs on this Mac.
- `engine/`, `plugins/`, and `tools/` are published: no public API change there.

## The fix batches

### Seen while writing the plans, unverified

- `SelectionController.openSprite` keeps the sprite's path in `WorkspaceSelection.Sprite`, and nothing seems to update
  it when the open sprite is renamed or moved, so the sprite editor may point at a path that is gone (its unsaved
  draft included). Verify, then fix or plan it.
- `ProjectFormatState.refresh()`'s KDoc says it is "migrating an older one". With one project format and no support
  for older ones, that is either stale wording or migration code that shouldn't exist: check `ProjectFormat.prepare()`.
- `DigestText.cut` cuts at the last line break before the budget. At the names level, types without a folder are one
  long line, so a project with thousands of them may lose its whole type list rather than part of it.
- `KubrikoSources` leaves a partial `*.download` file in the cache folder when a download fails midway (the next try
  overwrites it): delete it on failure.
- The encoding arguments `GameLaunch.command` gives a game don't reach the fallback through the Gradle session task
  (a classpath file without `launch.` lines): check how that path's output is decoded.
- Stale game snapshot folders are swept only when a game starts, per project, so a crashed Creator's snapshot of a
  project never played again stays in `settings/session/play-<hash>/`: sweep at startup too.
- `PlayCommandHandler.handle` runs `send(carryOut(…))` on its worker; when `send` throws, the exception is lost.
- `SceneEditingController.open` builds `SceneEditingState.Open` from the Scene it captured, so a Scene renamed while
  it opens (`onSceneRenamed` updates only the `Preparing` state) may end up open with its old file, which is gone.
- `SessionController`: when `play()` replaces a running game, the new job is active before the old one is joined, so a
  late `Hello` of the old game may mark the new session running early; the same for a desktop `Hello` during a
  `playElsewhere` session, since `sessionTarget` isn't checked.
- `SceneView.actorIdsWithin` (the rubber band) and `centerOn` use the axis-aligned bounds, so a band touching only the
  empty corner of a turned Actor's bounds selects it; picking uses `ActorFrame.contains` since W3.
- The Scene editor deletes its classpath file after reading it (`readClasspath`), outside the build lock: `prepare()`
  with a quick `reload()` may overlap a read with the next build's write.
  The same delete leaves `SceneProblem.CLASSPATH_NOT_READ` (W18) with neither the cause nor the path to show.
- A preview sprite's file changed on disk is read again only at the next `SceneView.load` (W14): check that saving a
  sprite loads the open Scene whose previews show it.
- `WorkspaceWebPlayTest` runs on the web player's real one-second settling time (W16): give it 0 as `WebPlayerTest` does.
- `ActorFrame.resized` (W13) divides by the scale when it snaps a rotated box's side, so a box scaled to nothing
  divides by zero, as `toBox` does: check every caller looks at `isInvertible` first, or guard it.
- The macOS quit handler (`window/SystemQuit.kt`, S1) answers with `cancelQuit()`, which also cancels a logout or
  restart that asked Creator to quit: Creator quits in order, but the logout has to be asked for again. Holding the
  `QuitResponse` and calling `performQuit()` after the shutdown would let it go on.
- Key handlers that still read `isMetaPressed || isCtrlPressed` instead of `isPrimaryModifierPressed` (S8):
  `ui/screenplay/PageChunkField.kt`, `ui/scenes/SceneCanvas.kt`, `ui/sprites/SpriteEditor.kt` (`SceneEditorPaneTest`
  presses `Key.MetaLeft`, so it has to choose the key by system).
- UI state still `remember`ed where it is lost: the console's expanded state and the sidebar's filter (when the
  window's content is rebuilt after an exception, S26), `AssistantForms` and `ConversationSearchState` (when the AI
  panel closes). Move them to `WorkspaceUiState`.
- A setting of the wrong type in `settings.json` (`"isAiEnabled": "maybe"`) still resets every setting (S25 covers
  only unknown enum values and nulls): read each setting leniently.
- `check_doc_names.py` run on everything lists names in `plugins/persistence/CLAUDE.md`, `plugins/physics/CLAUDE.md`,
  and `plugins/pointer-input/CLAUDE.md`: check whether they are stale or platform API names the script can't know.
- `RecentProjectsList`'s path line asks for `TextOverflow.StartEllipsis`, but its snapshot shows the end of the path
  cut off, the part that tells projects apart.
- The Welcome screen's three buttons sit in a plain `Row`: check that they wrap or scroll in a very narrow window.
- `ui/AiPanel.kt` writes `shownDigest` and `shownFindings` state during composition, as `WorkspaceNotices` did:
  `rememberLast` (`ui/RememberLast.kt`) fits there.
- `AssistantTranscript.appending` and `withToolCall` (the `ai` module) copy the whole item list for every streamed
  chunk, before any throttling, and `toolCall(id)` scans it; with the tool calls carried by the transcript itself, the
  UI's per-tick comparison passes (S23, `TranscriptStructure.kt`) could go too.
- `saveSnapshot` wrote `quick-open-filtered.png` and `quick-open-filtered-popup.png` with the same byte size: check
  whether the root's snapshot of a popup test duplicates the popup's image.

## Decisions

Asked of the user when the review is reported, recommendation first:

- **A1** (`assistant-and-commands.md`): an agent, Claude or any other, can write code and then run it without a
  question: its tools are allowed up front, `start_game` included, and an open Scene rebuilds and loads changed code
  into Creator's own process. Recommended: Creator gates runs itself, for every agent. `start_game` asks once when an
  agent changed code since the user last played or allowed a run; the open Scene waits for a click on Reload instead
  of loading such code by itself; image files outside the project are refused to an AI. Builds stay ungated, since
  edits to build scripts are asked about already (the user may want them gated too). The web player's rebuild on
  every edit (W16, in the fix batches) runs such code in the browser, and belongs under the same gate.
  As planned, a Scene opened while an agent's changes wait for approval keeps the classes it has or shows a waiting
  state with Reload, classes loaded when a project opens stay ungated, and outside MCP clients aren't gated.
- **G4** (`generated-code-and-store.md`): generated movement caps a frame at 33 ms, so Actors move slower below
  30 frames per second and fall out of step with Timers. Recommended: cap a frame at 100 ms, so only hitches are cut. Its cost: the cap
  is what limits how far an Actor moves between two collision checks, so below 30 frames per second a fast Actor
  could then pass through a thin one.
- **M14** (`generated-code-and-store.md`): renames differing only in capital letters. Recommended: make them work for
  types and custom Events, and keep refusing them for folders.
- **T23** (`editors.md`): Cmd+Z in a focused text field never reaches the project's undo. Recommended: send it to the
  project's undo while a field whose every edit is already a command is focused.
- **T17** (`editors.md`): one way to rename everywhere. Recommended: a click on the name (or F2) for everything that
  titles something.
- **S3** (`workspace-and-shell.md`): two Creators on one project. Recommended: a lock per project, rather than a
  single instance that hands its folder to the running one.
- **S9** (`workspace-and-shell.md`): the menu on Windows and Linux. Recommended: a menu button in the title bar, since
  a menu bar row would sit under the extended title bar; macOS uses the system menu bar.
- **S18** (`workspace-and-shell.md`): where Custom Events live in the sidebar. Recommended: a Game group of the
  whole game's own rows, with Shared custom Blocks staying under Actor types, the only types that call them, under
  their name.
- **S21** (`workspace-and-shell.md`): the assistant's gear beside the toolbar's, and Close project's X. Recommended:
  a chip naming the agent and model in place of the AI panel's title and gear, and the X leaving the toolbar when S9's
  menus offer Close project.
- **S22** (`workspace-and-shell.md`): where the Game map lives, and an empty conversation's first prompts.
  Recommended: a Game map row in S18's Game group, opening in the center and staying with AI features off, and example
  prompts that fill the composer rather than send.
- **S28** (`workspace-and-shell.md`): what the interface sizes are called. Recommended: percentages of Creator's own
  size, so the default reads 100% rather than 85%.
- Decisions the plans review already applied to this folder as recommended, for the user to confirm or reverse:
  Map Properties moved to `16-later.md`; saved facts name Properties by a stable ID; no "Advanced" fold;
  `CLAUDE.md` rules are written into a project only for agents that don't load them; `09-git.md`'s commit before risky operations no longer
  covers AI changes (an assistant turn still takes its own checkpoint for Undo); the debugger's pause, step, and time scale are a public `TickSource` addition (a published API,
  so it needs the user's yes); the debug menu's retirement stays, with iOS added; the Codex date is dropped; Editions
  and Tesselar's last check moved to `13-export.md`; the files were renumbered (gameplay in words 02, story 03,
  reuse 04).
