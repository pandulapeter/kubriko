<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui-shell findings (commit 2c10b836c)

Read-only review: nothing was built or run. "verified" = traced in the source (Creator's, and Compose 1.13.0's sources where named), not reproduced live.
Paths start from creator/. `U` = src/main/kotlin/com/pandulapeter/kubrikoCreator, `C` = ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components.

### UI-SHELL-1 Clicking a file link in an assistant message throws out of the click, which rebuilds the whole window (and four such clicks in 10 s quit Creator)
severity: high · kind: bug · effort: S · verified (malformed URI), plausible (scheme-less path: depends on the OS's error)
where: U/ui/assistant/AssistantTranscriptList.kt:162 `is TranscriptItem.AgentMessage -> SelectionContainer { MarkdownText(item.text) }` (no `links`), so C/InlineText.kt:137 `addLink(LinkAnnotation.Url(url, styles), ...)`.
Compose's TextLinkScope catches only `IllegalArgumentException` around `uriHandler.openUri(link.url)`; its DesktopUriHandler does `desktop.browse(URI(uri))`. `URI(...)` throws `URISyntaxException`, and `browse` throws `IOException`; neither is an IllegalArgumentException. Both reach `CreatorWindowExceptionHandler.handle`.
scenario: a coding agent answers with `[Ball.kt](C:\game\Ball.kt)`, `[a](</my games/Ball.kt>)` (illegal URI characters: certain), or `[Ball.kt](src/commonMain/kotlin/Ball.kt)` (no scheme: `browse` should refuse it with IOException). The user clicks it: dialogs close, the content is rebuilt (`recoveries++`), unsaved UI state is lost, and "unexpected problem" is reported. More than 3 within 10 s falls back to Compose's error dialog, which closes the app.
fix: give the transcript a `MarkdownLinks`: project paths (relative or absolute, with an optional `:line`) go to the model's place or the system editor, as `MentionOpening` does for pages; only http/https/mailto go to the browser. In MarkdownText itself, never emit a bare `LinkAnnotation.Url`: use `Clickable` with a default handler that goes through a safe `openInBrowser` (UI-SHELL-2). Test: uiTest clicking `[x](C:\a)` in MarkdownText without `links`, asserting nothing is thrown; a unit test of the path-to-target mapping.

### UI-SHELL-2 `openInBrowser` / `openInSystemEditor` throw or silently do nothing, and nine UI callers don't guard them
severity: medium · kind: bug · effort: S · verified
where: C/Browser.kt:18-19 `if (... isSupported(BROWSE)) Desktop.getDesktop().browse(URI(url))`; C/SystemEditor.kt:18-19 `... Desktop.getDesktop().open(file)`.
Unguarded on the UI thread: U/ui/assistant/AssistantFailure.kt:65 and :70, ApiKeyForm.kt:88, SignInVariablesForm.kt:88, SignInTerminal.kt:118, AgentLogOpening.kt:18, U/ui/scenes/SceneEditorPane.kt:145, U/ui/mcp/AiClientRow.kt:101 and :104. The others wrap in `runCatching`.
scenario: (a) "Open file" on an invalid Scene where no app is associated with `.json`, or the file was just deleted: IOException / IllegalArgumentException, so the whole content is rebuilt as in 1. (b) Linux without AWT's BROWSE: every "Install Node", "Get a key", or sign-in link does nothing and says nothing, though workspace's SystemBrowser.kt:36 already has the `xdg-open` fallback. (c) `open` runs on the UI thread, and can block while the system starts the app.
fix: one opener in ui-components returning whether it worked, off the main thread, with the `xdg-open` fallback, catching IOException, URISyntaxException, IllegalArgumentException, UnsupportedOperationException, and SecurityException; callers show a failure (a sign-in link offers copying the address). Have SystemBrowser reuse it. Test: inject the opener; a throwing one yields false, not an exception.

### UI-SHELL-3 A sidebar drag gets stuck when its source row leaves the list or changes mid-drag
severity: medium · kind: bug · effort: S · verified
where: U/ui/SidebarDragSource.kt:31 `pointerInput(state, dragged) { detectDragGestures(..., onDragEnd = state::end, onDragCancel = state::cancel, ...) }`.
In Compose 1.13.0 `detectDragGestures` doesn't call `onDragCancel` when its coroutine is cancelled (only the after-long-press variant does), and detaching the node or changing a key cancels it. Nothing else calls `SidebarDragState.cancel()` for this. The sister `U/ui/actorTypes/ListDragSource.kt` solves it with `rememberDragPin()` and keys that don't change; the sidebar never got that.
scenario: with 500 types, the user picks up a row and scrolls with the wheel to reach a folder: once the row is disposed the gesture dies, `dragged` stays non-null, the preview chip stays on screen, and releasing drops nothing. The same happens if the AI moves, renames, or deletes the dragged row (the key `dragged` changes). It clears only when another drag ends.
fix: key on `state` only, with `rememberUpdatedState(dragged)`; pin the lazy item with the existing `rememberDragPin`; and a `DisposableEffect` cancelling the state if this source's drag is live when it goes. Test: uiTest dragging a row, scrolling it out (drag survives and drops), and removing it (`dragged == null`).

### UI-SHELL-4 Moving something to a folder out of view is impractical by mouse, and impossible by keyboard
severity: medium · kind: ux · effort: M · verified
where: no edge scrolling for `SidebarDragState` (U/ui/actorTypes/LazyListDropTarget.kt has it for Blocks); row menus offer no move: U/ui/FolderTreeSection.kt:283-287, ResourceTreeItems.kt:159-163, SidebarDocuments.kt:226-227. Moves exist only in `rememberSidebarDragState` (U/ui/SidebarActions.kt:63-78).
scenario: 500 Actor types in 40 folders: the source and the target folder are never on screen together, and wheel-scrolling breaks the drag (3). A keyboard or screen-reader user can't file anything in a folder.
fix: scroll at the list's edges while dragging, and add "Move to folder..." to every row's menu, with a searchable choice of the group's folders (`SearchableChoiceButton`'s list), calling the same `onMoveToFolder` / `onMoveFolder`. Test: uiTest of the menu dispatching `MoveToFolder`; a drag held at the edge scrolls.

### UI-SHELL-5 Submenus can't be reached by keyboard, among them the whole app menu's entries on Windows and Linux
severity: medium · kind: ux (accessibility) · effort: M · verified in code
where: C/RightClickMenu.kt:108 `isFocusable = !isSubmenu`, :113 `if (isSubmenu) Modifier else Modifier.walkedByArrows(...)`; `walkedByArrows` handles only Up and Down. Compose's CanvasLayersComposeScene.processKeyEvent sends keys to the focused layer only, which stays the parent menu.
scenario: Enter on an entry with children opens the submenu, but no key enters it. Affected: AppMenuButton.kt:37 (every action of the in-window app menu), PlayTargetMenu.kt:90 (every Android and iOS device), SceneSpaceActions.kt:42 (placing an Actor), SceneLayersButton.kt:71, BlockTypeHeader.kt:107, PageEditor.kt:221, PageChunkField.kt:186.
fix: have the parent keep the focus and route keys: Right or Enter moves a highlighted index into the open submenu, Up and Down move it, Enter chooses, Left or Escape goes back. Test: uiTest choosing a child with Down, Right, Down, Enter.

### UI-SHELL-6 Contrast below WCAG AA in the light theme, and field borders nearly invisible in both
severity: medium · kind: ux (accessibility) · effort: S · verified (computed from the theme's colors)
where: the theme and `Accent` of ui-components; C/CompactTextField.kt:166; `EMPTY_GROUP_ALPHA` (0.55) in U/ui/SidebarGroupHeader.kt:70 and SidebarClosableHeader.kt:54; U/ui/git/ChangeRow.kt:107.
Ratios (AA needs 4.5 for text, 3 for icons and control borders):
- Text-field border `outlineVariant`: 1.02-1.32 light, 1.00-1.33 dark.
- Play button, white on green: light 3.43 (disabled 1.66); dark 8.29 (disabled 2.97).
- `tertiary` as text (git's "M", outdated Scene note): light 3.49-4.52. `error` text: light 3.96-4.62 from the lowest to the highest container.
- Headers of empty groups at 0.55 alpha: light 3.25-3.32 (secondary text 2.2), dark 4.27 / 2.75.
- Sidebar's current-row ring, `outline`: light 2.25-2.92, dark 2.08-3.03.
- Accent icons on their own selected row, light: ACTION 2.48, SCENE 2.64, CUSTOM_BLOCKS 2.74, CAST 2.79, TIMERS 2.89. All dark accents are at least 4.4.
- `onSurfaceVariant`: light 4.46-5.78, but 3.9-4.3 on accent-selected rows; dark 4.18 on menus, 3.7-4.2 on accent-selected rows.
Fine: `onSurface` everywhere (10.4-13.5 light), diff lines 5.7-8.7, container pairs 7.7-10.3, `onError` 5.16 / 6.34.
scenario: a user with low vision, or a laptop in sunlight, can't see where a field is, or read the empty headers and git's letters.
fix: darken light `tertiary`, `error`, the Play green, and those five accents until they pass on `surfaceContainerHighest`; give fields a border role of their own at 3:1 or more; fade empty headers by color (`onSurfaceVariant`) instead of alpha. Keep the calm look: only the failing pairs move. Test: a unit test computing the ratio of every (role, surface) pair used, in both themes, so new accents are held to it.

### UI-SHELL-7 A focused text field looks the same as an unfocused one
severity: medium · kind: ux (accessibility) · effort: S · verified
where: C/CompactTextField.kt:166 `.border(1.dp, if (isError) colors.error else colors.outlineVariant, ...)`; `Decoration` isn't told about the focus.
scenario: tabbing through Project settings or a Block's fields, only a blinking caret says where the focus is, and the border it sits in is about 1.1:1 (6).
fix: pass the focus in and use `primary` for the border while focused. Test: a screenshot-free uiTest of a `borderColorOf(isError, isFocused)` helper.

### UI-SHELL-8 The "AI is working" pulses redraw the window at display rate for whole turns
severity: low · kind: performance · effort: S · verified
where: U/ui/WorkspaceToolbar.kt:308 `.alpha(if (attention == WORKING) workingPulse() else 1f)`; U/ui/mcp/AiActivityBar.kt:149-157, whose `rememberInfiniteTransition` also runs while `isPulsing` is false (it keeps asking for frames as long as the bar shows, as it does while following is paused).
frequency: 60-120 recompositions and window redraws a second for the whole assistant turn (minutes to an hour), while the user may be idle. This is the only long-running animation found outside progress spinners.
fix: read the pulse in `graphicsLayer { alpha = ... }`, start the transition only while pulsing, and step it at about 10 Hz (a `delay` loop) rather than per frame. Test: with a paused test clock, the toggle's composition count stays constant over 1 s of pulsing.

### UI-SHELL-9 A settings change whose save fails is dropped even though later saves work
severity: low · kind: bug · effort: S · verified
where: U/settings/CreatorSettingsController.kt:97-98 (`unsavedChanges.clear()` before `store.save(...)`); `CreatorSettingsStore.save` drops the result of `store.update`.
scenario: the disk is full or an antivirus holds the file as the user turns AI off. The next save, of the grid size, succeeds, but contains only that change: after a restart AI is on again. The documentation accepts losing changes that can't be written, but here they could have been.
fix: return the Boolean, and put the changes back at the front of `unsavedChanges` when it is false. Test: a store failing once, then a second change: both are in the file.

### UI-SHELL-10 Escape on New project throws away the whole form without asking
severity: low · kind: ux · effort: S · verified
where: U/ui/NewProjectScreen.kt:94 `onPreviewKeyEvent { event -> event.isPressOf(Key.Escape).also { if (it) onCancel() } }`.
scenario: a user who typed a paragraph of pitch presses Escape to leave the field (or to cancel an input method's composition): everything is gone.
fix: keep the last form in the controller, so New project opens with it again until a project is created (no confirmation needed). Test: cancel, reopen, the pitch is still there.

### UI-SHELL-11 Every keystroke of a commit message parses every changed path
severity: low · kind: performance · effort: S · verified
where: U/ui/git/GitPanel.kt:135 `isScreenplayReminderDue(state.changes)`, in the same restart scope as `draft.message` (:139); U/ui/git/ScreenplayReminder.kt:61 runs `Mention.of` and a regex over all paths.
size: matters with thousands of changes (a first commit, a branch switch): a few thousand `Mention.of` calls per typed character on the UI thread. Not measured.
fix: `remember(state.changes) { isScreenplayReminderDue(state.changes) }`.

### UI-SHELL-12 Sidebar drags recompose every visible header and folder row on each pointer move
severity: low · kind: performance · effort: S · verified
where: U/ui/SidebarDropTargets.kt:26 `if (dragState.hoveredFolder == key)`, whose getter reads `pointer` and scans all `dropTargets`.
size: about 30 visible folders × 60 targets per pointer event, plus 30 recompositions. Bounded by what is visible, so it doesn't grow with the project; worth doing with 3.
fix: make `hoveredFolder` a `derivedStateOf` in SidebarDragState (`dropTargets` then has to be a snapshot map or be read through `pointer`), and compare per row in a `derivedStateOf`.

### UI-SHELL-13 Panels can't be resized by keyboard, and panel toggles don't tell a screen reader whether they are on
severity: low · kind: ux (accessibility) · effort: S · verified in code
where: C's `PanelSplitter` (pointer only, not focusable); U/ui/WorkspaceToolbar.kt:265-283 `PanelToggle` (`if (isOpen) FilledTonalButton(...) else TextButton(...)`: no `toggleable` or `stateDescription`, and since toggling swaps one button for another, it should also drop the keyboard focus that was on it, which is plausible, not reproduced); `WithTooltip` shows on hover only.
fix: make the splitter focusable with Left and Right (or Up and Down) stepping the width, make PanelToggle one button whose colors change, with toggleable semantics, and show tooltips on keyboard focus too. Test: semantics assertions (`assertIsOn`).

## Checked and found solid
- Console: capped at 2,000 entries with O(1) append, stable keys, follow-the-end logic, and copying of what is kept; 100,000 lines cost nothing extra. Not settled: a single message of megabytes is laid out whole by `Text` (no cut found in the display code; I didn't trace every producer).
- Sidebar at thousands of rows: lazy list, stable keys, rows and outline memoized and reused, selection and Block typing don't rebuild the outline, keyboard walking gathers keys lazily, expansion state pruned.
- Start-up and quitting: bounded side-by-side shutdown with the exit in `finally`, the system's Quit answered, LeavingGuard on every way out; opening, closing, and creating projects are sequenced and clean up after cancellation.
- Settings durability: atomic, fsynced writes, decoding setting by setting, a broken file set aside as `.bak`, other instances' settings kept (a tiny read-modify-write race between two processes remains, not worth a file lock).
- Window placement: missing and smaller screens, minimized, maximized, and full screen; failures of the window's UI are recovered from, and repeated ones lead to the orderly quit.
- Search: quick open limited to 50 matches, text search limited to 200 and debounced, outdated searches cancelled, usages reread only on changes.
- Settings dialogs: Creator settings, Project settings (reads on IO, IOExceptions handled, late echoes don't overwrite a focused field), targets, libraries.
- New iOS simulator, delete and document confirmations: cancellation rethrown, failures shown, and the delete waits for its usages.
- Following the AI (pacing, pausing while the user works, revisited steps), double Shift, undo shortcuts, and focus recovery.
- `ui/texts`: listed and its size checked only; exhaustive `when` mappings, not read line by line.
- Recent projects (existence checks off the UI thread), git panel's draft and diff loading, StreamingMarkdown's incremental parsing, image loading, flash and hover animations read while drawing.
