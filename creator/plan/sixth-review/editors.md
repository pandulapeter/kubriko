<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: the editors

Plans for the editors' findings, verified against `main` after `6cf9e992e`. Paths starting with `ui/` are under
`creator/src/main/kotlin/com/pandulapeter/kubrikoCreator/`; other modules are named by their folder under `creator/`
(`ui-components/…`, `commands/…`, `core/…`). Tests of the app are under `creator/src/test/kotlin/…/kubrikoCreator/`.

Order of work where plans touch the same code: T5 before T23 and E20 (both reuse its marker); E5 before E4 (both change
`SceneEditorPane.kt`); T17 before E9 (E9's row menu offers T17's rename). The rest are independent.

## T5: Make a value picked from a choice its own undo step, merging only what is typed

**Kind:** bug  ·  **Severity:** medium
**Challenged:** amended — the public inline `typing` needs a `@PublishedApi` counter under the explicit API mode
(or no `inline`); the flag's synchronous reach is stated as a rule. The rest holds: `rememberSyncedTextFieldState`
calls `onValueChange` synchronously from its collector, and `BufferedTextField` and `NumberField` pass it on
synchronously.
**Files:** `ui-components/src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/components/CompactTextField.kt`, a new
`ui-components/…/ui/components/TypedEdits.kt`, `ui/actorTypes/BlockTypeEditorActions.kt`,
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/actorTypes/EditBlock.kt` (KDoc),
`commands/…/commands/managerTypes/EditText.kt` (KDoc), `ui-components/…/ui/components/CLAUDE.md`,
`ui/actorTypes/CLAUDE.md`, tests below

### Problem
`fdad7cb53` gave `EditBlock.Input` and `EditText.Input` an `isTyped` flag (`@Transient val isTyped: Boolean = true`),
and merges consecutive edits of one Block only while the same fields change:

```kotlin
// commands/…/actorTypes/EditBlock.kt
override fun mergeKey(input: Input): Any? = if (input.isTyped) Triple(input.actorType, input.eventIndex, input.blockIndex) else null
```

But nothing passes `false`: `BlockTypeEditorActions.editBlock` and `editText` build every input with the default
(`dispatch(Invocation(EditBlock, EditBlock.Input(name, eventIndex, blockIndex, block)))`). So two choices in a row in
the same field (an Actor type picked twice, a timer, a key, a switch flipped twice) are one undo step, and Undo takes
back both. Threading `isTyped` through every callback would touch about 300 `onBlockChange`/`onValueChange` lambdas in
50 files of `ui/actorTypes`, and shared fields such as `NumberValueField` mix typing and picking in one callback.

### Fix
Mark typing where it happens, once. Every typed edit in the type editor reaches the model through Creator's
`CompactTextField(value, onValueChange, …)` (which `BufferedTextField` and `NumberField` wrap): its
`rememberSyncedTextFieldState(value, onValueChange)` (Kubriko's `tools/ui-components`, published, not changed) calls
`onValueChange` synchronously on the main thread from its `snapshotFlow` collector.

1. Add `public object TypedEdits` in `ui-components` with `public val isTyping: Boolean` and
   `public inline fun <T> typing(block: () -> T): T`, a depth counter raised and lowered in `try`/`finally`, so a
   throwing callback or a nested field never leaves it set. A public inline function can't touch a private counter, so
   the counter is `@PublishedApi internal var depth` (or `typing` is not inline: the callback is one call per
   keystroke, so nothing is lost). Main thread only (say so in its KDoc). It is read synchronously: the flag holds
   only while `onValueChange` runs, so it reaches `editBlock` because the chain to it (`BufferedTextField`,
   `NumberField`, the type editor's callbacks, `BlockTypeEditorActions`) builds the `Input` before returning; a field
   that deferred its dispatch (a `LaunchedEffect`, a debounce) would read `false`, so keep it that way and say so in
   the KDoc.
2. In the value-taking `CompactTextField`, pass `rememberSyncedTextFieldState(value) { TypedEdits.typing { onValueChange(it) } }`
   (keep the latest `onValueChange` through the state's own `rememberUpdatedState`; no new remember needed).
3. `BlockTypeEditorActions.editBlock` and `editText` pass `isTyped = TypedEdits.isTyping`. A choice (a menu, a switch,
   a `SearchableChoiceButton` pick, Enter in its filter field, which picks in a key handler rather than in
   `onValueChange`) then dispatches with `false` and is a step of its own.
4. Leave the commands' default `true`: the AI's `edit_block` calls keep merging within a turn as now (a turn is undone
   whole anyway). Update the two KDocs to say the editor passes whether a field is being typed into.

No caller changes; `NumberValueField`'s mix sorts itself out, since only its text field goes through `CompactTextField`.

### Tests
- `ui-components`: `TypedEditsTest`: `isTypingOnlyInsideTyping`, `isTypingIsClearedWhenTheBlockThrows`,
  `nestedTypingStaysTypingUntilTheOuterEnds`.
- `ui/actorTypes/BlockTypeEditorActionsTest`: `aChoiceIsDispatchedAsNotTyped` and `anEditInsideTypingIsDispatchedAsTyped`
  (capture the dispatched `EditBlock.Input`).
- One offscreen UI test in `TimerChoiceTest` (or `ActorTypeValueFieldTest`) against a real `CommandExecutor`: pick two
  values in a row, Undo once, and the first pick is still there; type two characters into a number field, Undo once,
  and both are gone.

## T23: Send Cmd/Ctrl+Z in a focused value field to the project's undo

**Kind:** bug  ·  **Severity:** medium
**Challenged:** amended — `BufferedTextField` and `NumberField` are also used for drafts in dialogs (new sprite,
sprite operations, sprite sheet, Kotlin UI code), so fields opt in per use through a composition local instead of by
component; the flag is also cleared when a focused field leaves composition.
**Files:** `ui/WorkspaceScreen.kt`, `ui/HistoryShortcuts.kt`, `ui-components/…/ui/components/BufferedTextField.kt`,
`ui-components/…/ui/components/NumberField.kt`, a new `ui-components/…/ui/components/ProjectBoundFields.kt` (with
`LocalIsProjectBound`), `ui/actorTypes/BlockTypeEditor.kt`, `ui/scenes/SceneInspector.kt`,
`ui/customEvents/CustomEventsEditor.kt`, the dialogs named in step 2, `ui/CLAUDE.md`, `ui-components/…/ui/components/CLAUDE.md`, tests below

**Decision:** route the shortcut to the project's undo while a field whose every edit is already a command
(recommended), or let the project's undo always win in every field (simpler, but a search or name field would lose
its own undo), or leave it to the field.

### Problem
The workspace handles the history shortcuts in a bubbling handler:

```kotlin
// ui/WorkspaceScreen.kt
.historyShortcutTarget()
.searchShortcuts(uiState)
.onKeyEvent { event -> event.toHistoryStep()?.let { isUndo -> uiState.spriteEditor.step(isUndo, controller.commands) } != null },
```

A focused `BasicTextField` consumes Cmd/Ctrl+Z (its own text undo) whether or not it has anything to undo, so the key
never bubbles up. In the type editor, the Scene inspector, and the custom Event editor, every keystroke in a value field
is already a command (merged per field), so the user presses Undo in a field and the project's history doesn't move,
or the field's own undo changes the text, which dispatches yet another command. `ui/CLAUDE.md` promises "Cmd/Ctrl+Z
always reaches the undo history" only for when nothing is focused.

### Fix
Compose doesn't expose a field's undo state, so fields say which kind they are instead:

1. `ProjectBoundFields` (ui-components, main-thread object): `isFocused: Boolean`, plus a way for the focused field to
   register what to do after a project step (`onProjectStep: (() -> Unit)?`).
2. Not every `BufferedTextField` and `NumberField` reaches a command: `NewSpriteDialog`'s sizes,
   `SpriteOperationDialog`'s numbers, `SpriteAnimationPreview`'s speed, `SpriteSheetDialog`'s fields, and
   `KotlinUiDialog`'s code are drafts or local values. So they opt in per use, not by being these components: a
   `LocalIsProjectBound` composition local (ui-components, default `false`) that the type editor
   (`BlockTypeEditor`), the Scene inspector (`SceneInspector`), the Scene settings fields, the game settings page if
   its fields are commands, and the custom Event editor provide as `true` around their content, and that dialogs
   opened from them provide as `false` again (an `AlertDialog`'s content inherits the locals of where it is called).
   `BufferedTextField` and `NumberField` read it; when true they set `ProjectBoundFields` in their existing
   `onFocusChanged` (set on gain, clear on loss only if it is still theirs), clear it in a `DisposableEffect`'s
   `onDispose` too (a focused field leaving composition, as when the shown type changes, isn't promised a focus-loss
   callback, and a flag left set would take Cmd+Z from the next search field), and register clearing their
   `SentValues`, so the value undo brings back replaces the text even when it equals one sent earlier
   (`SentValues.isEcho` would otherwise take it for a late echo while focused). Fields that keep text of their own
   (search and filter fields, `NewNameField`, `CommittedNameField` before it commits, the assistant's composer) don't
   opt in and keep their own undo. Check each of the 21 files that use the two components (grep) against the rule
   when landing it.
3. In `WorkspaceScreen`, add an `onPreviewKeyEvent` before `onKeyEvent`: when `event.toHistoryStep()` is not null and
   `ProjectBoundFields.isFocused`, call `uiState.spriteEditor.step(isUndo, controller.commands)`, then the registered
   `onProjectStep`, and consume. Otherwise fall through to today's handler.

Reuse the primary-modifier helper if `fix-5`'s S8 (`isPrimaryModifier`) has landed by then; otherwise keep
`toHistoryStep` as is. Update `ui/CLAUDE.md`'s line about the focus.

### Tests
Offscreen in `WorkspaceScreenTest` (or a new `HistoryShortcutsUiTest` with the shared fakes): type into a type's
`BufferedTextField`, press Cmd+Z with the field focused, and the project's history has one step fewer and the field
shows the restored text; the same in the sidebar filter field leaves the history alone, and so does Cmd+Z in a
`NumberField` of `NewSpriteDialog`. Unit: `ProjectBoundFieldsTest` for focus handover between two fields (the later
gain wins, an earlier loss doesn't clear it), and a focused project-bound field leaving composition clears it.

## T13: Keep the type editor's state when the shown type is renamed

**Kind:** bug  ·  **Severity:** low
**Challenged:** amended — the identity is raised only when another type is selected (re-selecting the shown type to
reveal a place in it would otherwise start the editor over, which the name key never did), and the narrow layout's tab
(`BlockTypeEditorBody`, also `remember(typeName)`) follows the identity too.
**Files:** `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/actors/store/BlockTypesController.kt`,
`ui/WorkspaceScreen.kt`, `ui/WorkspaceCenter.kt`, `ui/actorTypes/BlockTypeEditor.kt`, `ui/actorTypes/BlockTypeEditorBody.kt`,
`ui/actorTypes/BlockTypeHeader.kt`,
tests below

### Problem
The type editor is keyed by the type's name, and its state by the name again:

```kotlin
// ui/WorkspaceCenter.kt, TypeEditorOf
) = key(definition.name) {
// ui/actorTypes/BlockTypeEditor.kt
val eventSelection = remember(name) { EventSelectionState() }
var addedBlock by remember(name) { mutableStateOf<AddedBlock?>(null) }
val propertyItemKeys = remember(name) { ListItemKeys<PropertyDefinition>() }
```

Renaming the shown type (its header, the sidebar, undo, or the AI) makes `BlockTypesController.rename` move the
selection to the new name (`if (_selectedName.value == oldName) _selectedName.value = newName`), and the whole editor
starts over: the shown Event goes back to the first, the palette's tab (`PaletteTabChoice`), scroll positions, and
fields being typed into are lost. (`key(selection.path)` around the sprite editor doesn't have this problem: a sprite's
selection doesn't follow a rename at all; see the report.)

### Fix
1. In `BlockTypesController`, add `public val selectionIdentity: StateFlow<Int>`, raised by `select(name)` only when
   `name` differs from the type selected now, and left alone by `rename`, `delete`, and `reload`. `SelectionController.selectType`
   calls `select` again for the type already shown whenever it reveals a place in it (Find usages, following the AI,
   quick open, a sidebar click on the shown type), and today's `key(definition.name)` keeps the editor then; raising on
   every call would start the editor over on each of those. Main thread, as the controller is.
2. `WorkspaceScreen` collects it and passes it to `WorkspaceCenter` (new parameter `typeEditorIdentity: Int`), which
   keys `TypeEditorOf` by `(definition.kind, typeEditorIdentity)` instead of the name. Selecting another type still
   raises the identity, so it still starts over.
3. `BlockTypeEditor` gets `identity: Any = definition.name` (the tests keep the default) and uses it instead of `name`
   for `eventSelection`, `addedBlock`, `propertyItemKeys`, and `rememberBlockEventDrop`, and passes it on to
   `BlockTypeEditorBody`'s `TabbedColumn`, whose chosen tab (Events, Properties, …, in the narrow layout) is
   `remember(typeName)` and would otherwise still go back to Events on a rename. `BlockTypeHeader`'s
   `isRenaming` keeps `remember(definition.name)`, so a finished rename closes the field.

Check the other `remember(name)` uses (`CustomBlockReading`, `CustomBlockSection`, `CommittedNameField`): they are
keyed by a custom Block's or a field's own name and should reset on that rename, so leave them.

### Tests
- `core`: `BlockTypesControllerTest.renamingTheSelectedTypeKeepsTheSelectionIdentity`,
  `selectingAnotherTypeRaisesTheSelectionIdentity`, and `selectingTheShownTypeAgainKeepsTheSelectionIdentity`.
- `BlockTypeEditorBody`'s narrow layout: a chosen tab survives the rename (with the fixed `identity`).
- `ui/actorTypes/BlockTypeEditorEventSelectionTest.renamingTheTypeKeepsTheShownEvent`: compose `BlockTypeEditor` with
  a fixed `identity`, select the second Event, swap in the renamed definition, and the second Event is still shown.

## E4: Give the Scene canvas and its Actor list right-click menus and multi-selection by click

**Kind:** UX  ·  **Severity:** medium
**Challenged:** sound
**Files:** `ui/scenes/SceneCanvasGestures.kt`, `ui/scenes/SceneCanvas.kt`, a new `ui/scenes/SceneActorActions.kt`,
`ui/scenes/SceneActorList.kt`, `ui/scenes/SceneEditorPane.kt`, `ui/scenes/SceneEditorActions.kt`,
`ui-components/…/ui/components/RightClickMenuState.kt`, `creator/src/main/composeResources/values/strings.xml`,
`ui/scenes/CLAUDE.md`, tests below

### Problem
Nothing in the Scene editor has a right-click menu, against the app's rule (`kubrikoCreator/CLAUDE.md` → Look and
feel). On the canvas every press that isn't the primary button pans:

```kotlin
// ui/scenes/SceneCanvasGestures.kt
when {
    handle != null -> transform(current, current.selectedIds.single(), handle, down)
    isPrimary -> pick(current, press.keyboardModifiers, down)
    else -> pan(down)
}
```

The Actor list's rows (`SceneActorRow`) are a plain `clickable` that replaces the selection, with no ⋮, no menu, and no
Ctrl/Cmd- or Shift-click, though the canvas selects several with Ctrl/Cmd and Shift.

### Fix
1. **Right-click on the canvas:** in `SceneCanvasGestures.modifier`, a press of the secondary button pans as now, and if
   `pan(down)` returns false (no drag), it reports `Callbacks.onContextMenu(position, actorId)` with
   `view.actorIdAt(position)?.takeUnless(view::isBackground)` among the pickable. The canvas then selects that Actor if
   it isn't selected yet (as a file manager does) and opens the menu where it was clicked. The tertiary button keeps
   panning only.
2. **Opening at a point:** add `RightClickMenuState.openAt(coordinates: LayoutCoordinates, position: Offset)` to
   `ui-components` (sets `positionInWindow = coordinates.localToWindow(position)` when attached), since the gestures
   consume the press and `Modifier.rightClickMenu` never sees it. The canvas keeps its `LayoutCoordinates` from the
   `onGloballyPositioned` it already has.
3. **One list of actions** in `SceneActorActions.kt`: a `@Composable fun sceneActorActions(…): List<ContextAction>` for
   a selection: Duplicate and Remove (the existing `SceneEditorActions.duplicate`/`remove`, one step for several),
   Bring to front and Send to back for one Actor (`MoveActorOrder`, as `SceneInspector` does), Center the camera on it
   (`view.centerOn`), and Select every Actor of its type (`view.drawnActorIds()` filtered by `view.entryOf(id)?.typeId`).
   For empty space: Add an Actor here (children: the placeable types of `placeableActorTypesOf`, placing through
   `SceneEditorActions.place` at the clicked point, snapped through `grid.snap` while snapping is on), Select all,
   Zoom to fit, and Scene settings. Locked or hidden layers' Actors are never offered, since `actorIdAt` skips them.
   Commands go through `SceneEditorActions`, so each is one undo step and the selection follows as documented.
4. **The Actor list:** each `SceneActorRow` gets `hoverReveal`, `rightClickMenu`, and a `RowActionsButton`
   (label `action_more_options`) with the same `sceneActorActions` for that row (selecting it first if needed). Its
   click reads the modifiers (`Modifier.onPointerEvent(PointerEventType.Press)` for `keyboardModifiers`, beside the
   `clickable`): plain replaces the selection (and centers, as now), Ctrl/Cmd toggles the row, Shift selects the range
   of shown rows from the last selected one. Put the rule in a pure `listSelectionOf(selected, shownIds, clickedId,
   kind)`; `SceneActorList` takes `onSelectionChange: (List<String>) -> Unit` instead of `onSelect`, and
   `SceneActorListPanel` keeps opening the Scene settings for the settings row.
5. Strings: `action_add_actor_here`, `action_center_on_actor`, `action_select_actors_of_type` ("Select every %1$s"),
   `action_select_all_actors`; reuse `action_duplicate_actor(s)`, `action_remove_actor(s)`,
   `action_bring_actor_to_front`, `action_send_actor_to_back`, `action_zoom_to_fit`, `scene_settings_title`.
6. Update `ui/scenes/CLAUDE.md` ("any other press pans" becomes: a right-click that doesn't drag opens the menu).

### Tests
- `SceneCanvasGesturesTest`: `aSecondaryClickReportsTheMenuWithTheActorUnderIt`, `aSecondaryDragPansWithoutAMenu`.
- `SceneActorListTest`: `listSelectionOf` cases (plain, toggle, range in shown order, range with a filter applied), and
  an offscreen right-click on a row showing Duplicate and Remove.
- `SceneEditorActionsTest`: placing from the menu lands on the snapped point.
- Snapshot of the canvas menu (`ui-components/CLAUDE.md` snapshots).

## T6: Offer moving a Block up or down and duplicating it from its row's menu

**Kind:** UX  ·  **Severity:** medium
**Challenged:** sound
**Files:** `ui/actorTypes/BlockRow.kt`, `ui/actorTypes/EventBlocks.kt`, `ui/actorTypes/BlockTypeEditorActions.kt`,
`ui/actorTypes/BlockTypeEditor.kt` (wiring), `creator/src/main/composeResources/values/strings.xml`, tests below

### Problem
A Block row's menu has only Remove, and the row has no ⋮:

```kotlin
// ui/actorTypes/BlockRow.kt
RightClickMenu(menu, listOf(ContextAction(stringResource(Res.string.action_remove), Res.drawable.ic_close, isDestructive = true, onClick = onRemove)))
```

Reordering is drag only, which is hard in long Events and impossible from the keyboard, and there is no way to copy a
Block with its parameters.

### Fix
1. `BlockRow` takes `actions: List<ContextAction>` built by `BlockList` and shows them both in its `RightClickMenu` and
   in a `RowActionsButton` (`revealedWhen(hover.isActive || menu.isOpen)`) beside the remove button, which stays.
2. Entries: Move up and Move down (`MoveBlock.Input(name, eventIndex, index, index ∓ 1)`, the same single-Block move a
   drag makes, so an If moved up takes the Block above into its section exactly as dragging it would; disabled at the
   ends), Duplicate, and Remove (separated, destructive).
3. Duplicate in `BlockTypeEditorActions.duplicateBlock(eventIndex, blockIndex)`: for a Block that opens a section
   (`BlockNesting.Role.OPENS`), copy `BlockNesting.sectionOf(blocks, index)` (opener to its End, or to the Event's end
   when unended); otherwise the Block alone; insert the copy right after the copied range with
   `ReplaceBlocks.Input(name, eventIndex, index = last + 1, count = 0, blocks = copy)`, one undo step, validated as any
   other insert. Not offered for an Else or End (roles `ELSE`, `CLOSES`, `STRAY`), whose copy would only be stray.
   The copy flashes as a new row through `ListItemKeys.isRecentlyAdded`, which `BlockList` already does.
4. Copy and paste between Events and types stay out of this plan (they need a clipboard format); note them in
   `creator/plan/16-later.md` only if no item there covers them.
5. Strings: `action_duplicate_block` ("Duplicate"); reuse `action_move_up`, `action_move_down`, `action_remove`,
   `action_more_options`.

### Tests
- `BlockTypeEditorActionsTest`: `duplicatingAnIfCopiesItsWholeSection`, `duplicatingAPlainBlockInsertsItAfterIt`,
  `movingUpDispatchesASingleBlockMove`.
- `BlockRowTest`: the menu offers Move up disabled on the first row, and no Duplicate on an End Block.

## T7: Let the Block palette be searched across every category

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — eleven or more labelled tabs don't fit in two rows at 280 dp, so the switch to labels is
worked out from the tab count; `paletteEntriesOf` gives `BlockDefinition`s, whose titles are string resources
resolved in composition before ranking, since `matchingOptions` takes a plain `titleOf`.
**Files:** `ui/actorTypes/BlockPalette.kt`, `ui/actorTypes/PaletteTab.kt`, `ui/actorTypes/PaletteTabChoice.kt`,
`creator/src/main/composeResources/values/strings.xml`, `ui/actorTypes/CLAUDE.md`, tests below

### Problem
The palette shows one category at a time behind up to eleven icon-only tabs (plus one per custom Block category), with
no search: finding "Play a sound" means guessing its icon.

```kotlin
// ui/actorTypes/BlockPalette.kt, CategoryTabs
IconActionButton(modifier = …, icon = tab.icon, label = tab.title(), onClick = { onSelected(tab) }, tint = …)
```

### Fix
1. A `CompactTextField` filter (`isClearable = true`, placeholder `block_palette_search`, Escape clears as in
   `SceneActorList`) above the tabs. Its text lives in `PaletteTabChoice` (`var query`), so it survives the folded
   palette's tab switches as the chosen category does (`354957e70`).
2. While it holds text, the tabs and the category title are replaced by the matches from every tab of
   `PaletteTab.availableIn(…)`: `paletteEntriesOf` per tab (`BlockDefinition`s), `distinct()` (a custom Block call
   appears in its own category and in Custom Blocks), each entry's title resolved as `PaletteEntry` shows it
   (`stringResource(BlockKind.of(block).title)`, or `readingOf(callable).text` for a call) into a map in composition
   first, since `stringResource` can't be called from `titleOf`, then ranked by `matchingOptions(query, entries, titleOf)` from
   `ui-components` (`ChoiceMatching.kt`), each row with its category's accent and a small category label. Nothing
   matching shows `block_palette_search_none`. Click and drag work as for any entry.
3. Wide palettes show the tab names: wrap `CategoryTabs` in `BoxWithConstraints` and, when the width holds every tab
   as icon and label in two rows of a `FlowRow` (the tab count, own categories included, halved and rounded up, times
   a labelled tab's width of about 100 dp: some 600 dp for the built-in eleven), draw them so; narrower stays
   icon-only with the tooltip. No vertical list, which would push the Blocks down.
4. Strings: `block_palette_search`, `block_palette_search_none`. Add the rule to `ui/actorTypes/CLAUDE.md`.

### Tests
`BlockPaletteSearchTest` (offscreen): typing "sound" lists the sound Blocks from their category while another is
chosen; a project custom Block is found by its name once; clearing brings back the chosen tab. A pure test of the
ranking helper if one is extracted.

## E5: Group the Scene header's buttons and move Reload, Scene settings, and Delete into a More options menu

**Kind:** UX  ·  **Severity:** medium
**Challenged:** sound
**Files:** `ui/scenes/SceneEditorPane.kt`, a new `ui/scenes/SceneHeader.kt`, `creator/src/main/composeResources/values/strings.xml`,
`ui/scenes/SceneEditorPaneTest.kt` (test), snapshots

### Problem
`735d5a1fb` already cuts a long Scene name and the outdated note short. What is left is the row of eleven ungrouped
icon buttons, with Delete beside Close and Reload twice while the Scene is outdated (the note's text button and the
icon):

```kotlin
// ui/scenes/SceneEditorPane.kt, SceneHeader
IconActionButton(icon = Res.drawable.ic_play, label = Res.string.action_play_from_scene, onClick = onPlay)
IconActionButton(icon = Res.drawable.ic_zoom_out, …)
IconActionButton(icon = Res.drawable.ic_zoom_in, …)
IconActionButton(icon = Res.drawable.ic_fit_screen, …)
IconActionButton(icon = Res.drawable.ic_refresh, label = Res.string.action_reload_scene, onClick = onReload)
IconActionButton(icon = Res.drawable.ic_delete, label = Res.string.action_delete_scene, onClick = onDelete)
IconActionButton(icon = Res.drawable.ic_close, label = Res.string.action_close_scene, onClick = onClose)
```

The Scene settings are reachable only from the inspector with nothing selected and from the Actor list.

### Fix
1. Move `SceneHeader` and `SceneStatus` into `SceneHeader.kt` (one Composable per file; `SceneEditorPane.kt` is at 440
   of its 500 lines).
2. Groups, separated by a short `VerticalDivider` (as `BlockTypeHeader`'s `HeaderDivider`; make that one shared in
   `ui-components` rather than copying it): the Actors (list toggle, Add Actor, layers), editing (snap to grid), the
   view (zoom out, zoom in, fit), then Play, then a `RowActionsButton` (label `action_more_options`) with Reload,
   Scene settings, and Delete Scene (separated, destructive), then Close at the end.
3. The header's Reload icon goes; the outdated note's text button stays, so Reload shows once in the bar, and always in
   the menu. `SceneEditorPane` passes `onOpenSettings = { isSettingsShown = true }` to the header.
4. Strings: reuse `action_reload_scene`, `scene_settings_title`, `action_delete_scene`, `action_more_options`.

### Tests
`SceneEditorPaneTest`: Delete Scene and Scene settings are in More options and dispatch / open as before; the header
has one Reload while outdated. Update the header snapshot.

## E6: Zoom the Scene canvas with a trackpad pinch

**Kind:** UX  ·  **Severity:** medium
**Challenged:** sound
**Files:** `ui/scenes/SceneCanvas.kt`, `ui/scenes/SceneCanvasGestures.kt`, `window/TrackpadPinches.kt` (KDoc), tests below

### Problem
`58a108809` anchored the wheel zoom at the pointer and added the zoom readout. Pinching a trackpad still does nothing on
the Scene canvas on macOS: only the sprite canvas collects `LocalTrackpadPinches`
(`ui/sprites/SpriteCanvas.kt`: `LaunchedEffect(pinches, zoom) { pinches.collect(zoom::onPinch) }`). On Windows a pinch
arrives as Ctrl+scroll, which already zooms.

### Fix
1. `SceneCanvasGestures` keeps the pointer's last position over the canvas (`var pointerPosition: Offset?`, set from
   `PointerEventType.Move`/`Enter`, null on `Exit`) and gets `fun onPinch(magnification: Double)`, which, while the
   pointer is over the canvas, calls `zoomAt(pointerPosition, 1f + magnification.toFloat())`, the scale clamped by
   `ViewportManager.multiplyScaleFactor` as the wheel's is. The Scene zooms continuously, so no step accumulation as in
   `SpriteZoomGestures`.
2. `SceneCanvas` adds the two `onPointerEvent`s and `LaunchedEffect(pinches, gestures) { pinches.collect(gestures::onPinch) }`
   with `val pinches = LocalTrackpadPinches.current`. The flow is collected on the main thread, as the canvas's other
   input.
3. `LocalTrackpadPinches`'s KDoc names both canvases.

### Tests
`SceneCanvasGesturesTest`: `aPinchZoomsAroundThePointer` (the Scene point under the pointer stays put) and
`aPinchWhileThePointerIsElsewhereChangesNothing`.

## E20: Show and change the values the selected Actors share

**Kind:** UX  ·  **Severity:** medium
**Challenged:** amended — a typed change merges by its key and by `Applied.mergePart`, which `SetActorValues` sets
from the Properties' changed parts (`mergePartOf`) so that typing into one item of a list Property and then another
doesn't merge; `SetActorsValues` returns none, so it now computes it the same way.
**Files:** `ui/scenes/SceneInspector.kt`, a new `ui/scenes/SharedActorValues.kt` (the pure part) and
`ui/scenes/ActorsInspector.kt` (the UI), `ui/scenes/ActorInspector.kt` (shared pieces),
`ui-components/…/ui/components/NumberField.kt`, `commands/…/commands/scenes/SetActorsValues.kt`,
`creator/src/main/composeResources/values/strings.xml`, `commands/…/commands/scenes/CLAUDE.md`, `ui/scenes/CLAUDE.md`,
tests below

### Problem
With several Actors selected the inspector shows only their count and two buttons:

```kotlin
// ui/scenes/SceneInspector.kt
selectedIds.size > 1 -> PanelHeader(icon = …, title = pluralStringResource(Res.plurals.scene_actors_selected, …), accent = Accent.CAST) {
    IconActionButton(icon = Res.drawable.ic_copy, label = Res.string.action_duplicate_actors, …)
    IconActionButton(icon = Res.drawable.ic_delete, label = Res.string.action_remove_actors, …)
}
```

Giving ten Actors the same size, color, or Property value means selecting them one by one.

### Fix
1. **What is shared** (pure, in `SharedActorValues.kt`): from the selected Actors' `ActorBodyValues` and entries, each
   field's value if they all have it and agree, `null` for mixed, absent if not every Actor has the field: X, Y, and
   for Actors that all have a box, width, height, rotation, and scale; color when every type is block-built and tints
   (`ActorAppearance`); and the Properties every Actor's type has with the same name and kind
   (`ActorTypeFamily.propertiesOf`). Names, Markers' names, and hand-written state values are left out. Manager value
   entries and the Scene settings never count as selected Actors here.
2. **Fields:** reuse `ActorInspector`'s field Composables (make `NumberPair` and the color and Property fields take a
   nullable value). `NumberField` gets `value: Float?` and `placeholder: String?` overloads: a null value shows an
   empty field with the placeholder `scene_inspector_mixed` ("Mixed"), and typing sets the number for all.
3. **The change:** one `SetActorsValues` with the same `ActorValueChanges` for every selected Actor, so it is one undo
   step and the canvas reloads once. Give `SetActorsValues.Input` `@Transient val isTyped: Boolean = false` (the
   `EditBlock` pattern, so the AI's tool schema doesn't change and drags keep never merging) and
   `mergeKey = if (isTyped) listOf(scene, actorIds, which fields are set, property names) else null`, as
   `SetActorValues.mergeKey` lists them for one Actor; `apply` returns `mergePart` as `SetActorValues` does
   (`mergePartOf(properties, the first Actor's previous state, ActorTypeFamily.propertiesOf(its type))`: every Actor
   gets the same change, so the first one's changed parts stand for all), since the history merges only entries whose
   `mergePart` is equal. The inspector passes `isTyped = TypedEdits.isTyping` (T5). Update the commands `CLAUDE.md` and `ui/scenes/CLAUDE.md` ("never
   merges" becomes "never merges unless typed into the inspector").
4. Setting X or Y lines the Actors up on it, as every editor's shared fields do; say so in the field's tooltip
   (`scene_inspector_shared_position_hint`).
5. Keep the header with Duplicate and Remove above the fields.

### Tests
- `SharedActorValuesTest`: agreeing values shown, disagreeing ones mixed, a field missing from one Actor absent,
  Properties shared only by name and kind, hand-written types contributing only their body.
- `commands`: a new `SetActorsValuesTest` (with `CommandTesting.kt`): `typedChangesOfTheSameFieldsMerge`,
  `typedChangesOfAnotherFieldDoNot`, `typedChangesOfAnotherItemOfAListPropertyDoNot`, and `untypedChangesNeverMerge`.
- `ActorInspectorTest` (offscreen): two Actors of different widths show Mixed; typing a width changes both in one step.

## E9: Make the custom Events editor resizable, with row menus and links to who sends and receives each

**Kind:** UX  ·  **Severity:** low
**Challenged:** sound
**Files:** `ui/customEvents/CustomEventsEditor.kt`, `ui/customEvents/CustomEventDetails.kt`, `ui/WorkspaceCenter.kt`,
`ui-components/…/ui/components/PanelWidths.kt`, `creator/src/main/composeResources/values/strings.xml`,
`ui/customEvents/CLAUDE.md`, tests below

### Problem
The list has a fixed width and plain rows, and who sends and receives an Event is a line of text:

```kotlin
// ui/customEvents/CustomEventsEditor.kt
CustomEventList(modifier = Modifier.width(220.dp).fillMaxHeight(), …)
// rows: Column(Modifier.fillMaxWidth().background(…).clickable { onSelected(customEvent.name) }…)
// ui/customEvents/CustomEventDetails.kt
UseLine(Res.string.custom_event_sent_by, Res.string.custom_event_sent_by_none, use.senders)  // names joined with ", "
```

Long names are cut, rows offer nothing on right-click and pop in without motion, and going from an Event to a type
that sends it means finding the type in the sidebar.

### Fix
1. Add `PanelWidths.Panel.CUSTOM_EVENTS(220.dp, "customEvents", PanelSide.START)`; `CustomEventsEditor` takes
   `panelLayout: PanelLayout` (from `WorkspaceCenter`, which has it) and lays out with `BoxWithConstraints`,
   `PanelRow(maxWidth, panelsInRow = 1)`, `rememberPanelWidth`, `Modifier.sidePanel(width.widthIn(row))`, and
   `PanelSplitter`, as `SceneEditorPane` does for its Actor list.
2. Rows get `Modifier.animateItem()`, `hoverReveal`, `rightClickMenu`, and a `RowActionsButton` with Rename (T17's
   in-place rename, if it landed; otherwise left out), Find usages (`LocalUsageFinder` with
   `RelationSubject.CustomEvent(name)`), and Delete (`DeleteCustomEvent`, which `WorkspaceUiState.dispatch` already
   turns into the confirmation listing every usage). The description line gets `overflow = TextOverflow.Ellipsis`.
3. Senders and receivers become link-styled chips (the `ChildTypes` links of `BlockTypeHeader` are the model), each
   calling a new `onTypeSelected: (String) -> Unit` that `WorkspaceCenter` passes from its own `onTypeSelected`.
4. Strings: `action_find_usages`, `action_delete_custom_event`, `action_more_options` exist; nothing new unless the
   chips need a tooltip (`action_open_type`, "Open %1$s").

### Tests
`CustomEventsEditorTest` (offscreen): the list's width follows the splitter and is kept in `PanelLayout`; clicking a
sender chip calls `onTypeSelected` with its name; the row menu's Delete dispatches `DeleteCustomEvent`.

## E12: Keep the sprite editor fast on large images

**Kind:** performance  ·  **Severity:** low
**Challenged:** sound
**Files:** `ui/sprites/SpriteStrokes.kt`, `ui/sprites/SpriteCanvas.kt`, `ui/sprites/SpriteImages.kt`,
`ui/sprites/SpriteEditor.kt`, `core/src/main/kotlin/com/pandulapeter/kubrikoCreator/sprites/pixels/PixelImage.kt`,
tests below

### Problem
While a line, rectangle, or ellipse is dragged, every pointer move rebuilds a whole-image overlay and converts it:

```kotlin
// ui/sprites/SpriteCanvas.kt
val overlay = remember(frame.width, frame.height, state.strokeShape) { overlayOf(frame.width, frame.height, state.strokeShape)?.toImageBitmap() }
// ui/sprites/SpriteStrokes.kt
val overlay = IntArray(width * height)
…
return PixelImage(width, height, overlay)   // the constructor copies the array again
```

`toImageBitmap` then copies the pixels once more (`toIntArray()`) and fills a byte array, so a 2048 × 2048 sprite
allocates about 64 MB per mouse move for a small rectangle. After each stroke, the editor counts the frame's colors in
composition on the main thread, boxing every pixel:

```kotlin
// ui/sprites/SpriteEditor.kt
frameColors = remember(frames.frames.getOrNull(frameIndex)) { frames.frames.getOrNull(frameIndex)?.colors()?.take(MAXIMUM_FRAME_COLORS).orEmpty() },
// core/…/PixelImage.kt
public fun colors(): List<Int> = pixels.filter { it ushr 24 != 0 }.groupingBy { it }.eachCount().entries…
```

### Fix
1. `overlayOf` returns the overlay of the shape's bounding box only (`SpriteOverlay(left, top, bitmap)` or null),
   writing the BGRA bytes straight from the pixel list into a box-sized `ByteArray` and installing them as
   `toImageBitmap` does (share that step as `imageBitmapOf(width, height, bytes)` in `SpriteImages.kt`), with no
   `PixelImage` in between. `SpriteCanvas` draws it at `geometry.positionOf(left, top)` sized by the box times the zoom.
2. `PixelImage.colors()` counts without boxing: copy the opaque pixels into an `IntArray`, sort it, count runs, and
   sort only the distinct colors by count (then by color, as now). Same result order, which `PixelImageTest` pins.
3. `SpriteEditor` reads the frame's colors through `produceState(emptyList(), frame) { value = withContext(Dispatchers.Default) { … } }`,
   so a large frame never stalls a stroke's frame; the palette shows the last colors meanwhile.
4. Leave pencil trails (`drawTrail`, already proportional to the stroke) and the shapes' pixel lists
   (`PixelShapes`, proportional to the shape) as they are.

### Tests
- `SpriteStrokesTest` (new): `theOverlayCoversOnlyTheShapesBounds` (offset and size) and an erased pixel's color.
- `core`: `PixelImageTest.colorsAreOrderedByUseThenByColor` still passes (add it if missing) and
  `colorsLeaveOutSeeThroughOnes`.

## T17: Rename things one way everywhere

**Kind:** UX  ·  **Severity:** low
**Files:** a new `ui/actorTypes/RenamableName.kt`, `ui/actorTypes/RoutineName.kt`, `ui/actorTypes/BlockTypeHeader.kt`,
`ui/actorTypes/StatesSection.kt`, `ui/actorTypes/CustomBlockSection.kt`, `ui/customEvents/CustomEventDetails.kt`,
`ui/actorTypes/TimerChoice.kt`, `ui/CLAUDE.md`, `kubrikoCreator/CLAUDE.md` (Look and feel), tests below

**Challenged:** amended — the renaming state is remembered by the name, as `BlockTypeHeader`'s `isRenaming` is now and
T13 relies on (a finished rename closes the field even though T13 keeps the editor); the sidebar's F2 is shared with
S17 (`workspace-and-shell.md`).
**Decision:** one way for every name that titles something: a click on the name (recommended), against a pencil
button beside it, or Rename in a menu only.

### Problem
`bf54ca68b` made a routine rename by a click on its name. Every other thing still renames its own way:

- the type header: a separate pencil button beside the title (`BlockTypeHeader`, `IconActionButton(icon = Res.drawable.ic_edit, …)`);
- a state: only Rename in its row's menu (`StatesSection`, `ContextAction(stringResource(Res.string.action_rename), …)`);
- a timer: Rename among the choices of its menu (`TimerChoice`);
- a custom Block and a custom Event: an always-editable `CommittedNameField` at the top of their details;
- sidebar items: Rename in the row's menu, typed in place.

### Fix
1. `RenamableName` (from `RoutineName`'s two halves): the name as text with the pencil faded in on hover or focus
   (`hoverReveal`), clickable, focusable, F2 starting it too; renaming shows `NewNameField` in place
   (`confirmLabel = Res.string.action_rename`, Escape cancels), validated by a `(String) -> FieldError?` the caller
   gives. Its `isRenaming` state can be raised from outside (`RenamableNameState`, remembered by the name it renames,
   so a rename that lands closes the field: T13 keeps the type editor's state across a rename and relies on the
   header's `remember(definition.name)` for that), so a row menu's Rename opens the same field.
2. Use it for the type header (drop the pencil button), state rows (keep Rename in the menu, now opening the same
   field), routines (`RoutineName` becomes a thin caller), and the custom Block's and custom Event's titles in place of
   their `CommittedNameField`. A timer stays renamed from its choice's menu, since its name is a value picked in a
   Block, not a title; it already uses `NewNameField`.
3. Names that are fields of a form beside a value (Properties, parameters, local values, rule groups, a custom Block's
   category) keep `CommittedNameField`, as an inspector's fields do. The sidebar keeps Rename in its menu and gains F2,
   since a click there opens the item (S17's keyboard walk adds F2 too: whichever lands second reuses the first's).
4. Write the rule into `kubrikoCreator/CLAUDE.md` → Look and feel, and the sidebar's F2 into `ui/CLAUDE.md`.

### Tests
`RenamableNameTest` (offscreen): click starts renaming, Escape restores the name, Enter with a refused name shows the
error and stays, F2 starts renaming. Update `RoutineUiTest`, `StatesUiTest`, `BlockTypeHeaderTest`, and the custom
Event and custom Block tests that typed into the always-visible field.

## E21: Keep the sprite editor on its sprite when the sprite is renamed, and close it when the sprite is gone

**Kind:** bug  ·  **Severity:** medium
**Challenged:** amended — a draft of a sprite that is gone goes with it and the console says so (`SaveSprite` refuses
a sprite that doesn't exist); the follower remembers the files' paths while the scan lists them, and follows before
the scan knows the new name, so the "can't be read" notice never shows for a rename; the editor's identity is
`SpriteEditorState`'s own, so nothing waits for T13.
**Files:** `commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/resources/RenameResource.kt`,
`core/src/main/kotlin/com/pandulapeter/kubrikoCreator/screenplay/MovedFiles.kt` (its KDoc names pages and documents),
`workspace/src/main/kotlin/com/pandulapeter/kubrikoCreator/workspace/SelectionController.kt`, `ui/WorkspaceCenter.kt`,
`ui/sprites/SpriteEditor.kt`, `ui/sprites/SpriteEditorState.kt`, a new `ui/sprites/OpenSpriteFollowing.kt`,
`ui/sprites/CLAUDE.md`, tests below

### Problem
`SelectionController.openSprite(path)` keeps the path in `WorkspaceSelection.Sprite`, and nothing updates it. A page
or document follows its file (`rememberOpenMarkdownText` asks `MovedFiles.whereIs` and calls `onMoved` or `onGone`);
a sprite has no such follower:

```kotlin
// ui/WorkspaceCenter.kt
key(selection.path) {
    SpriteEditor(
        path = selection.path,
        file = remember(resources, selection.path) { SpriteFiles.of(resources).files[selection.path] },
```

So renaming the open sprite (the sidebar's Rename, `RenameResource` from the AI, or undoing either) leaves the editor
on the old path: after the resource scan `file` is null, `rememberSpriteFrames` answers `Unreadable`, and the center
reads "… can't be read: it isn't a PNG, JPEG, or WebP image, or it is gone" while the sidebar highlights nothing. A
draft with changes is still held by `SpriteEditorState` (`showSprite` clears it only for another path), unreachable
behind the notice, and the leave guard still asks to save it, to a path that is gone. Deleting the open sprite
(`DeleteResource`, undoing `CreateSprite`) leaves the same notice instead of closing. Sprite folders are virtual, so
only `RenameResource` changes a sprite's path.

### Fix
Several designs are reasonable; this is the one that reuses what pages have:

1. `RenameResource.apply` records the move in `context.movedFiles` by the paths from the project's root it already
   has (`moves`, the `PathMove`s of every `composeResources` folder holding the file), for a `movesOnly` restore too,
   so undo and redo are followed.
2. `SelectionController` gains `followSprite(path: String, newPath: String)`: when `current` is
   `WorkspaceSelection.Sprite(path)`, it sets `openText` to the new one **without** `leaving` (the user isn't leaving
   the sprite, so a draft must not ask), and does nothing otherwise.
3. `rememberOpenSpriteFollowing` (the new file, beside `SpriteEditing`): a `LaunchedEffect(selection, resources)` that,
   while the selected sprite isn't in `SpriteFiles.of(resources).files`, asks `movedFiles.whereIs` for each project path
   the sprite had, and calls `followSprite` when the destination is a sprite the scan knows, or
   `SelectionController.clear()` past the guard when the file is gone from the disk (checked on `Dispatchers.IO`, as
   `rememberOpenMarkdownText` does; a scan that is merely behind must not close the editor). It remembers the project
   paths of the sprite's files while the scan still lists them, which is what it asks `whereIs` with. The effect is
   keyed by `sprites.imagesRevision` too, which `RenameResource` raises at once, and follows as soon as `whereIs` names
   a file that exists, handing the editor that file until the scan lists it, so the "can't be read" notice never
   shows for a rename. A draft with changes of a sprite that is gone goes with it (`SaveSprite` refuses a sprite that
   doesn't exist), and the console says that the unsaved changes to it were dropped, so it isn't silent.
4. The draft follows: `SpriteEditorState.showSprite` gets a sibling `followSprite(newPath)` that only replaces
   `shownSprite`, and `WorkspaceCenter` keys the editor by an identity that a follow keeps (one `SpriteEditorState`
   holds: new when `showSprite` gets another path, kept by `followSprite`, as `MarkdownIdentity` keeps a moved page's)
   instead of `selection.path`, so zoom, pan, the frame shown, and the draft's own undo survive. `SpriteFramesRead`
   reads the new file, whose bytes equal what the draft was read from, so `onRead` raises no `outsideChange`.

### Tests
- `commands`: `RenameResourceTest.aRenamedSpriteIsRecordedAsMoved` and `undoingARenameRecordsTheMoveBack`.
- `workspace`: `SelectionControllerTest.followingASpriteKeepsItShownWithoutAsking` (a leave guard set, never called)
  and `followingASpriteThatIsNotShownChangesNothing`.
- App, offscreen with the shared fakes: rename the open sprite and the editor shows it under its new name with the
  sidebar's row highlighted, the "can't be read" notice never shown while the fake scan is held back; the same with a
  stroke drawn first, and the stroke is still there and Save writes the new path; delete the open sprite and the
  center shows the workspace hint, with a console line when a stroke was drawn first.

## Dropped after verification

- E9's "delete doesn't say usage": `DeleteCustomEvent` is a `DeletingCommand`, which `WorkspaceUiState.dispatch`
  turns into the `DeleteConfirmation` listing every usage, from the custom Events editor too.
- E5's long name and outdated note: cut short with an ellipsis by `735d5a1fb`.
- E6's zoom around the pointer and its readout: done by `58a108809`.
- T17's routine: renamed by a click since `bf54ca68b`.
