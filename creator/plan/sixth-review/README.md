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
   under its header): `workspace-and-shell.md`, `editors.md`, `assistant-and-commands.md`, and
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

### fix-1 (AI, MCP, context)

- **A9** LOW-MED S: commands/project/GetKubrikoApi.kt:34 uses Creator's version not project's; context/KubrikoSources.kt:48-70 missing jar -> "No class found"; failed downloads retried each call, no request timeout.
- **A13** LOW S: AgentErrorLog.kt:30-36 unbounded within a run, opens file per line.
- **A14** LOW S: SignInSession.kt:98-109 sends launched separately -> reorder; serialize.
- **A15** LOW S: SavedConversationStore.of(project) keyed by absolutePath, never pruned; canonical path + prune.
- **A16** LOW S: context/DigestText.kt:16 KDoc vs :125; References never shrunk; TokenBudgetTest only on Breakout.
- **A17** COSMETIC S: RunningToolCalls.kt duplicated in AgentConversation and AssistantChat, cancelled calls leak; ToolCallPaths editedPaths untested.
- **A18** LOW ? S: RegistryAgent.npxCommand: user PATH overrides npx folder; prepend to final PATH.

### fix-2 (infrastructure)

- **I4** LOW-MED S: gradle-session/session/SessionServer.kt:52-59 accept loop breaks on first exception; break only when closed/inactive, else continue with delay.
- **I9** LOW S: gradle/IncrementalCompilationPolicy.kt:38-45 clean-build flag restored only on cancellation; catch Throwable.
- **I10** LOW S: tools/creator-session PlayCommandHandler.kt:120 catches Exception only (Errors unanswered); :182,:190 Skia Surface/Image/Bitmap not closed. (published lib, internal behaviour)
- **I11** COSMETIC S (public KDoc, decision-ish): tools/creator-api CreatorEntryPoint.kt:52 getRunningInstances KDoc says background thread; also called on AWT event thread.
- **I12** LOW S: session/SessionInitScript.kt:55-57 own temp+move; use writeBytesAtomically.
- **I14** LOW S: session/GameProcess.kt:75 decodes game output as UTF-8; add -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 (GameLaunch.command).
- **I15** LOW S: session/GameProcess.kt:62 snapshot dirs game* left on crash; sweep stale before creating.
- **I20** LOW S: git/JGitRepository.kt:66-69 discard with no HEAD leaves file staged; rm --cached when head == null; contract test.
- **I23** `gradle/IncrementalCompilationPolicy.kt` KDoc is stale ("Kotlin 2.4 only…", "Remove this with Kotlin 2.5"): Kotlin 2.5 made separate compilation opt-in, so say what holds now.

### fix-3 (workspace, Scene runtime)

- **W2** MED-HIGH S: SceneEditingController :109-118, :286-288: Scene read at open start; onScenesChanged ignored while Preparing -> stale Actors. Re-read after loading.await() (or note changes while Preparing). Test.
- **W3** MED S: hit test uses AABB (SceneView.kt:407-413 boundsOf, SceneBoundsGrid.pick, SceneHitTest.Bounds.contains); rotated Actors picked in empty space. Precise check via ActorFrame.of(body).toBox(point) in [0,size] after broad phase.
- **W4** MED-LOW S: GameBuilds.kt:75-78 and SceneEditingController :213,:360-366 share SessionInitScript.classpathFileOf(root), read outside classpathBuildLock, scene editor deletes it. Give GameBuilds its own file (as WorkspaceRunner buildClasspathFileOf), read inside lock.
- **W5** MED-LOW S: SessionController.kt:165-169: Hello after Stop sets Running forever. Ignore Hello unless job active.
- **W7** LOW-MED S: ClassLoaderEntryPointLoader.kt:36 temp dir kubriko-creator-classes leaks on quit/crash; clean stale at startup or keep under cache folder.
- **W10** LOW-MED S: SharedLibraries.kt:63-65 gate kotlinx-serialization/coroutines like Compose/stdlib, or name library in uncreated notice on LinkageError.
- **W11** LOW S(UX): SceneEditingController :277-280 Failed/Unsupported Scene doesn't retry after fix (test aFailedBuildSaysSoUntilItIsTriedAgain pins it); re-open in markOutdated.

### fix-4 (workspace, Scene runtime)

- **W12** LOW-MED S: SceneView.kt:431 isSceneValues reflective enclosingClass per call per redraw; cache per class.
- **W13** LOW S: ActorFrame.kt:87-101 isAxisAligned = rotation == 0f; multiples of pi/2, normalize 360->0, snap width*|scale|.
- **W14** LOW S: SceneView.kt:133,:382 previewSprites cache never refreshed, caches null; key by (file,mtime,length).
- **W15** LOW S: KotlinWordFollower.kt:35-37 retries reload every second forever; back off / cap.
- **W16** LOW S: WebPlayer.kt:70,:81-92 rebuilds wasm on every Scene edit holding build lock; debounce.
- **W18** LOW S: SceneEditingController :213-215 "Build failed" when classpath file unreadable; distinct SceneProblem, catch parse failures.
- **W19** COSMETIC S: LayerFilterManager.kt:30 conditional collectAsState; call unconditionally.

### fix-5 (app shell)

- **S1** HIGH S macOS: KubrikoCreatorApp.kt:77-86 Cmd+Q/Dock Quit/logout skip orderly quit (no QuitHandler; JDK default System.exit) -> queued BlockTypesController writes, sprite unsaved prompt, settings save, agent children lost. Desktop.getDesktop().setQuitHandler { cancelQuit; same leaving/shutdown path }. Test shared path.
- **S5** MED S(quit screen)/C(guard): KubrikoCreatorApp.kt:133 leaving only checks sprite leaveGuard; AssistantController.setProject (:156-159) endChats mid-turn; AppGraph.shutdown -> closeProject shows clickable Welcome for up to 21 s (AppController.kt:229). Quitting screen ignoring input; guard "assistant still working".
- **S8** MED S: ui/SearchShortcuts.kt:80, ui/HistoryShortcuts.kt:33 `isMetaPressed || isCtrlPressed`; one isPrimaryModifier helper (Meta on macOS, Ctrl elsewhere).
- **S25** LOW S: settings/CreatorSettingsStore.kt Json without coerceInputValues: one bad enum resets all settings.
- **S26** LOW-MED S: KubrikoCreatorApp.kt:96 key(recoveries) encloses WorkspaceScreen; uiState remember(controller) (ui/WorkspaceScreen.kt:99) lost on recovery.
- **S6** MED S each: panel-local input lost when panel closes (AnimatedSidePanel disposes): AssistantComposer.kt:70 draft (also not per chat), ui/git/GitPanel.kt:119 commit message, ui/WorkspaceConsole.kt:40 expanded, ui/ProjectSidebar.kt:107 filter. Move to WorkspaceUiState (ui/CLAUDE.md rule).
- **S12** MED S: ui/FolderPicker.kt:18, ui/ResourceActions.kt:92,103 JFileChooser Metal, null parent; java.awt.FileDialog(window).
Of S5 only the quitting screen that ignores input; its guard is planned in `workspace-and-shell.md`.

### fix-6 (app shell)

- **S13** LOW-MED S: ui/RecentProjectsList.kt:85 File.isDirectory in composition; X always visible; no right-click menu; no Locate.
- **S14** LOW-MED S: ui/NewProjectScreen.kt:73-77 + WelcomeScreen no verticalScroll; focus name field, Enter/Escape.
- **S15** LOW-MED S: ui/NewProjectTargets.kt:44 disabled chips without reason; Desktop looks greyed.
- **S18** LOW S: ui/FolderTreeSection.kt:170,359 "Shared custom Blocks"/"Custom Events" under Actor types only; move to whole-game band; rename "Custom Blocks".
- **S19** LOW S: terminology: resource_group_manager_types "Managers" -> "Manager types"; Platforms vs Targets vs Built for -> one word; version control toggle shows bare branch name (WorkspaceToolbar.kt:271).
- **S20** LOW S: WorkspaceToolbar.kt:270 branch Text no maxLines/ellipsis.
- **S21** LOW S: two gears (AssistantHeaderActions.kt:76) -> agent/model chip; Close project X in toolbar -> into gear/project menu.
- **S22** LOW S: Game map / Write the screenplay only in AI panel overflow (ui/AiPanelHeader.kt MoreAiOptions); no starter prompts in empty conversation (AssistantPanel.kt Hint); workspace hint doesn't mention assistant.

### fix-7 (app shell)

- **S23** LOW S perf: AssistantPanel.kt:277-279, AssistantTranscriptList.kt:121 whole-transcript walks per 50 ms tick; :155 itemsIndexed without keys.
- **S27** LOW ? S: window/ExtendedTitleBar.kt:79 fullscreen gate vs Maximized placement.
- **S28** COSMETIC S: indentation KubrikoCreatorApp.kt:101-118, ui/AppContent.kt:123-136; ui/WorkspaceNotices.kt:50 write in composition; no motion between screens (ScreenContent bare when), QuickOpenDialog no fade; "Interface size" label wraps, "85%" default; hint wording "+ button".
S27 is unverified: check it first.

fix-1 notes: A6 (`789ad4884`) and A8 (`8e0bfb7ed`) of this batch landed. A9 was started and thrown away unfinished:
its direction was a `KubrikoSources` that takes the version per call, remembers a failed download for a while instead
of trying it on every call, gives the request a timeout, and answers a search with either what it found or which
libraries' sources could not be read, so `get_kubriko_api` reads the project's Kubriko version and says "couldn't read
the sources" rather than "No class found".

### Seen while writing the plans, unverified

- `SelectionController.openSprite` keeps the sprite's path in `WorkspaceSelection.Sprite`, and nothing seems to update
  it when the open sprite is renamed or moved, so the sprite editor may point at a path that is gone (its unsaved
  draft included). Verify, then fix or plan it.
- `ProjectFormatState.refresh()`'s KDoc says it is "migrating an older one". With one project format and no support
  for older ones, that is either stale wording or migration code that shouldn't exist: check `ProjectFormat.prepare()`.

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
- Decisions the plans review already applied to this folder as recommended, for the user to confirm or reverse:
  Map Properties moved to `16-later.md`; saved facts name Properties by a stable ID; no "Advanced" fold;
  `CLAUDE.md` rules are written into a project only for agents that don't load them; `09-git.md`'s commit before risky operations no longer
  covers AI changes (an assistant turn still takes its own checkpoint for Undo); the debugger's pause, step, and time scale are a public `TickSource` addition (a published API,
  so it needs the user's yes); the debug menu's retirement stays, with iOS added; the Codex date is dropped; Editions
  and Tesselar's last check moved to `13-export.md`; the files were renumbered (gameplay in words 02, story 03,
  reuse 04).
