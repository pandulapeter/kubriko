<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: workspace, Scene runtime, and app shell

Findings to turn into plans (`README.md` → Order, step 3). Unverified, as found at `d987efa4c`.

- **W1** HIGH C: WorkspaceController.close() (:490-498) cancels scope while a command may be mid-apply (CommandExecutor :146-158, no NonCancellable); add CommandExecutor.closeAndAwaitIdle() (refuse new, await changes mutex with timeout) before scope.cancel(), count in CLOSING_TIMEOUT.
- **W6** MED-LOW C: SceneEditingController :345-357 releases class loaders after fixed 5 s; ref-count LoadedEntryPoint by views.
- **W8** LOW-MED C: ClassLoaderEntryPointLoader :86,:91-93 reads every class file eagerly on each reload.
- **W9** LOW-MED C: ProjectFormatState.kt:48-62, WorkspaceController :406-418 refreshProjectUpgrade, :398-400 refreshScreenplay: uncoalesced launches finish out of order; use conflated loop / LatestRequests.
- **W17** LOW C: GameModuleChoice.kt:66-68, PlayTargetChoice.kt:62-64, SidebarFolderExpansion.kt:51-56 last choice lost on close (channels not drained).
- **S2** MED-HIGH C: project folder deleted/renamed while open is recreated by writes (BlockTypeStore.kt:182,205,323 mkdirs, ConvertedTypes.kt:74,78); detect root gone, read-only + notice (Locate / Close).
- **S3** MED C: no single-instance / project lock; settings/CreatorSettingsController.kt update() saves whole snapshot. instance.lock + hand-off, .kubriko/.lock, JsonFileStore.update.
- **S4** MED C: assistant waiting on user invisible when panel closed (ui/WorkspaceToolbar.kt PanelToggles tints only McpServerState.Running); badge on AI button / activity bar, requestUserAttention; tint reflects assistant.
- **S5** MED S(quit screen)/C(guard): KubrikoCreatorApp.kt:133 leaving only checks sprite leaveGuard; AssistantController.setProject (:156-159) endChats mid-turn; AppGraph.shutdown -> closeProject shows clickable Welcome for up to 21 s (AppController.kt:229). Quitting screen ignoring input; guard "assistant still working".
- **S7** MED C: window bounds never kept; KubrikoCreatorApp.kt:65 1280x820 default too tall for 1366x768. Persist, clamp to screens, cap default 90%.
- **S9** MED C: no MenuBar / preferences handler, no shortcuts for Play/Stop etc., shortcuts never shown in tooltips; quick open undiscoverable.
- **S10** MED C: creating/opening project shows only a spinner (ui/CreatingProjectScreen.kt, AppContent Opening); Gradle ProgressListener status + elapsed + details.
- **S11** MED C: console build failures not actionable (ui/Console.kt ConsoleLine; Problem.location plain string); link to place, "Ask the assistant to fix this".
- **S16** LOW-MED C: ui/WorkspaceScreen.kt:438-450 FollowingAiSteps takes over editor while user types; pause + resume.
- **S17** LOW-MED C: sidebar tree no keyboard navigation (ui/ProjectSidebar.kt).
- **S24** LOW C: ui/Console.kt:132 SelectionContainer over LazyColumn; Copy all.

Of S5 only the guard is left here ("the assistant is still working" before leaving a project); its quitting screen is
in the fix batches.
