<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# UX review of Kubriko Creator (eighth sweep, area `ux`)

Method: looked at about 150 of today's PNGs in `creator/build/ui-snapshots` and `creator/ui-components/build/ui-snapshots`
(every whole-window one, and a wide sample of Blocks, conditions, menus, dialogs, sidebar, assistant, git, console), read
`strings.xml`, then re-read the composable behind each candidate to rule out snapshot artifacts. Paths are relative to
`creator/`; `ui/` stands for `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/`. Interface scale is 0.85, so a 260.dp
panel is 221 px in the PNGs. Findings are ranked by user impact. "Redesign" and "quick polish" are marked per finding.

Discarded as snapshot artifacts (not reported): `ai-off-workspace.png` (several screens composed in one test),
`map-narrow.png` showing no empty text (the test gives no digest; `GameMapView.kt:118` has `game_map_empty`), the dimmed
"Kotlin files" group (empty groups are dimmed on purpose, `SidebarGroupHeader.kt:70`), `turn-review-offered.png` being
only two buttons (the card sits under the answer in `transcript.png`), `empty-scene.png` (brush only).

---

### UX-1 The Scene editor never shows the Scene's bounds or what the game's window shows
severity: high · kind: ux · effort: M · verified (redesign)
where: `ui/scenes/SceneCanvas.kt:236-285` (`SceneOverlay` draws `drawSceneGrid`, `drawSceneMarkers`, the flash, the
selection, the marquee, and nothing else); the bounds and camera exist only as numbers in `SceneSettingsFields`
(`scene-settings-sections.png`: Center X/Y, Width 1280, Height 720, Camera X/Y). A grep for anything drawing them in
`ui/scenes` and `scene-runtime` finds only hit-testing (`SceneBoundsGrid`) and `SceneFraming`.
PNGs: `scene-editor-handles.png`, `scene-editor-grid.png`, `scene-editor-health-hints.png`: an endless checkerboard.
scenario: a beginner drags a Ball and a Paddle into `level` and presses Play. In the game the Paddle is half off screen
and the Ball's "Stays inside the Scene" (Movement, `details-column.png`) and "When it reaches an edge of the Scene" Event
act at edges the editor never drew. The only way to find the edges is to open ⋮ → Scene settings and do arithmetic with
Center and Width. This is the "place Actors and play" journey's main break: placing is easy, placing *where it will be
seen* is guesswork.
fix: in `SceneOverlay`, after the grid, draw from the Scene's settings (already loaded for `SceneSettingsDialogOf`):
1. the bounds as a 1.dp `outline`-colored rectangle, and the checkerboard outside them dimmed with `scrim` at 0.25 alpha
   (the area "outside the Scene");
2. the game's starting view (camera position, with the project's aspect ratio from Project settings → Game) as a dashed
   1.dp `tertiary` rectangle with a small "What the game shows first" label at its top left, `labelSmall`, hidden below
   60 px of width; skip it when "Fit the game's view to the bounds" is on (it equals the bounds);
3. a 9 px cross at 0, 0.
Add a header toggle in the grid group ("Show the Scene's edges", on by default, a Creator setting like the grid), and
make zoom to fit (`onZoomToFit`) frame the bounds rather than only the Actors when the Scene is empty. Dragging a bounds
edge to resize it can follow later; the outline alone removes the guesswork.
test: a `SceneCanvas` snapshot `scene-editor-bounds.png` with bounds smaller than the canvas, and a unit test of the
pure function that maps settings and aspect ratio to the two rectangles.

### UX-2 Searching the palette for a Block another Event takes ends in "No Block this Event can use matches."
severity: high · kind: ux · effort: M · verified (redesign)
where: `ui/actorTypes/BlockPalette.kt:142` (`noneText = Res.string.block_palette_search_none`), fed by
`PaletteTab.availableIn` / `paletteEntriesOf` (`PaletteTab.kt:38-70`), which drop every kind whose
`isAvailableIn(eventType, …)` is false; `core/.../actors/BlockKind.kt:38`: `MOVE_WITH_KEYS(… onlyIn = EventType.EVERY_FRAME …)`.
PNGs: `block-palette-search.png` (the search), `workspace-wide.png` (a "When added to the Scene" Event: no Move with
keys in Movement), `with-actors.png` (Every frame: it is there).
scenario: journey "make an Actor type that moves with keys". A new type's first Event is usually "When added to the
Scene" (the Starter's Ball has it selected). The user types "keys" in Find a Block and reads "No Block this Event can use
matches." Nothing says that the Block exists and belongs in Every frame, so the user concludes Creator can't do it, or
asks the AI. The same happens for Bounce off it (collision Events), Wait (routines), Result Blocks, and the other-Actor
Blocks.
fix: let the search also match the kinds this type has in *other* Events (`BlockCategory.entries.flatMap { it.kinds }`
filtered by `needsActor`/type kind only). List them under the usable ones, after a `labelSmall` divider "In other Events",
at 0.6 alpha, each with a second line saying where it works, from data that already exists
(`BlockKind.onlyIn`, `routines`, `needsOther`): "Works in Every frame", "Works in a routine", "Works where there is
another Actor". A click on one whose `onlyIn` Event the type can have offers a one-step action in place of adding:
"Add an Every frame Event with this Block" (one composite command: `add_event` if absent, then `add_block`), selecting
that Event. Replace the none text with "No Block matches." only when nothing matches anywhere.
test: `PaletteSearchTest`: query "keys" in `ADDED_TO_SCENE` returns Move with keys in the other-Events group with
`EVERY_FRAME`; a UI test clicking it adds the Event and the Block as one undo step.

### UX-3 "Worth a look" hints push every editor down, can't be clicked or put away, and nag from the first second
severity: high · kind: ux · effort: M · verified (redesign)
where: `ui/HealthHintsList.kt:41-77` (a `Column` of plain `Text`s, no `clickable`, three lines plus "Show N more"),
placed above the editor in `ui/actorTypes/BlockTypeEditor.kt:318`, `ui/scenes/SceneEditorPane.kt:367`,
`ui/screenplay/PageEditor.kt:148`, `ui/customEvents/CustomEventDetails.kt:116`; the same findings are `colorScheme.error`
red on the map (`ui/gameMap/GameMapHealth.kt:52`). `commands/.../context/HealthChecks.kt:75` flags every Actor type no
Scene places the moment it exists, and line 78 onward every Property nothing reads yet.
PNGs: `workspace-wide.png`, `workspace-narrow.png`, `workspace-narrowest.png` (five lines, about 105 px, between the type's
name and its Events at a 600 px tall window: a sixth of the height), `workspace-game-map.png` (eight red lines).
scenario: the user makes a new Actor type. Before the first Event is added, the editor already says "Ball: no Scene
places it and no Block adds it." Adding a Property adds "speed of Ball: nothing reads it." These are true and useless for
the next minutes, they repeat the type's own name on its own page, they take the room Blocks need on a laptop, and a
click on one does nothing (on the map the same line is a link). On the map they are in the color of errors, so a healthy
Starter project looks broken.
fix:
1. In the four editors replace the block with one chip at the right end of the header's line (beside the ⋮ in
   `BlockTypeHeader`, after the title in `SceneHeader`): icon `ic_hint` 14.dp, text "3 hints", `labelMedium`,
   `tertiary`, no background until hovered. A click opens a `Popover` (max width 420.dp, max height 320.dp, scrolling)
   listing each finding without its "Ball: " prefix, as a full-bleed clickable row that goes to its place
   (`HealthFindingPlace` already carries it; findings with an Event or Property should select it and flash it through
   the existing `RevealHighlights`). This gives back the 105 px.
2. On the map draw them in `onSurface` with a 14.dp `tertiary` hint icon; keep `error` for what breaks the game
   (`REFERENCE_MISSING`, `FIRST_SCENE_MISSING`, `PAGE_IMAGE_MISSING`, `MENTION_MISSING`): add
   `HealthFinding.Kind.isProblem` so the split is one property.
3. Grace for what is being built: don't report `UNUSED_ACTOR_TYPE` for a type with no Events yet, nor
   `UNREAD_PROPERTY` for a Property added in this session's last undo steps (or simply for a type with no Blocks).
Nothing is hidden: the chip always shows the count and the map shows everything.
test: `HealthHintsListTest` (chip count, popover rows call `onOpen` with the place); `HealthChecksTest` for the grace
rules; snapshots `type-editor-health-hints.png`, `map-worth-a-look.png` again.

### UX-4 Places are told by position ("Ball, Event 1, Block 2"), and one hint shows the tools' raw address ("Game#0.1")
severity: medium · kind: ux (the raw address: bug) · effort: S for the bug, M for the wording · verified
where: `ui/UsageTexts.kt:103-107` (`usage_place_event` "%1$s, Event %2$d", `usage_place_block`),
`ui/CommandTargetDescription.kt:37` (`ai_target_block`), and `commands/.../context/MissingReferenceChecks.kt:86`
`HealthFinding(Kind.REFERENCE_MISSING, place.owner, detail = place.toString(), …)` with
`RelationPlace.Type.toString()` = `"$name#$eventIndex.$blockIndex"` (`RelationPlace.kt:31-34`, counted from 0, "as tool
results address it"), shown by `ui/gameMap/HealthFindingText.kt:115`.
PNGs: `workspace-game-map.png` ("Game#0.1: names Scene game-over, which no longer exists."), `transcript.png` and
`turn-changes.png` ("Edit Block: Ball, Event 1, Block 1"), `delete-confirmation.png` ("Ball, Event 1, Block 3 · Adds
Brick"), `search-texts.png` ("Ball, Event 2, Block 1"), `workspace-usages.png` ("Ball, Event 3").
scenario: the editor never numbers Events or Blocks; it lists them by title ("When it collides with Brick"). So in the
delete dialog, the AI's "What changed" card, Find usages, and Search the user has to count rows to know what is meant,
and in a type of 30 Events can't. The map's line is worse: "Game#0.1" is the AI tools' 0-based address, so even counting
gives the wrong Event.
fix: one function `placeText(place, types)` used by all four call sites, which names the Event by the title the Event
list shows (`EventTitle`) and the Block by its palette title: "Ball › When it collides with Brick › Add an Actor". Keep
the number only to tell apart two Events with the same title ("… (2nd)"). Fall back to today's wording when the type is
gone. For `REFERENCE_MISSING` pass the `RelationPlace` itself in the finding (a field beside `detail`) and word it
through the same function; never show `toString()`.
test: `UsageTextsTest` with a type of two collision Events; `HealthFindingTextTest` asserting no `#` in any finding's
text (one loop over every `Kind`).

### UX-5 "Ask the assistant to fix this" exists only in the console's right-click menu
severity: medium · kind: ux · effort: S · verified (quick polish)
where: `ui/Console.kt:231-236` (the `RightClickMenu` is the only caller of `problemActions.onAskToFix`), while
`ConsoleLine` (line 258) already has an inline `action` slot used for the web game.
PNGs: `console-problem-menu.png`, `console-rejections.png`.
scenario: journey "fix a build error". Play fails; the console opens by itself (good), red monospace lines appear, the
location is a link (good). A beginner who can't read Kotlin has one useful next step, and it is behind a right-click on
a text line, which the app's own rule forbids ("never only in the right-click menu"). The collapsed console also shows
only the last line, which after a failed build is usually Gradle's "BUILD FAILED", not the problem.
fix: (a) give every `ConsoleEntry.Problem` line the inline action "Ask the assistant" through `actionOf` (same underlined
`primary` link as "Run it"), only when `LocalIsAiEnabled`; (b) when the newest build left problems, show a one-line
summary row pinned above the list: "2 problems in the last build" + buttons "Show the first" and "Ask the assistant to
fix them" (one message with all of them); (c) while collapsed, show the first problem of the last build rather than the
last line, and a count chip ("2") in `error` beside the Console title.
test: `ConsoleTest`: a Problem line shows the action with AI on and not with it off (joins `AiFeaturesOffTest`); the
collapsed header shows the problem.

### UX-6 An AI turn's card says what changed but offers no Undo unless a setting is switched on, and its rows lead nowhere
severity: medium · kind: ux · effort: S · verified (quick polish)
where: `ui/assistant/TurnChangesCard.kt:38-66` (plain `Text`s, `maxLines = 1`, "and N more" not expandable),
`ui/assistant/TurnReviewCard.kt` shown only with `CreatorSettings.isTurnReviewShown`, default `false`
(`settings/CreatorSettings.kt:46`).
PNGs: `transcript.png`, `turn-changes.png`, `turn-review-offered.png`, `creator-settings-ai.png`.
scenario: journey "undo an AI turn". By default the user sees "What changed: Edit Block: Ball, Event 1, Block 1" and
then must know that the toolbar's Undo (an unlabelled arrow, far left of the AI panel) undoes the whole turn. Someone who
expects per-step undo presses it several times and undoes their own earlier work too. The rows can't be clicked to see
the change, and a ninth change is only "and 3 more".
fix: keep Keep/Undo as the opt-in review, but always end `TurnChangesCard` with a quiet `TextButton` "Undo these
changes" (calling the same `onUndo` as the review card; it becomes the status text "Undone." afterwards, with "Redo"
while the redo is still there). Make each row clickable to its place (the `target` is already a `RevealedPlace` in
`description()`), with the full text in a tooltip, and turn "and N more" into a toggle that lists them. Together with
UX-4 the rows then read "Ball › When added to the Scene › Set velocity".
test: `TurnChangesCardTest`: Undo calls back once and the card shows "Undone."; a row click reveals its place.

### UX-7 The "#" before every number is the door to Properties, random numbers, and sensing, and looks like a label
severity: medium · kind: ux · effort: S · verified (quick polish)
where: `ui/actorTypes/NumberValueField.kt:103-110` (`MenuIconButton(icon = kind.icon, label = Res.string.number_value_kind, …)`);
the same pattern for colors, texts, toggles, Scenes, sounds.
PNGs: `workspace-wide.png` ("# X 200  # Y -300"), `move-with-keys.png`, `number-value-whole-menu.png`,
`if-checked-every-kinds.png`.
scenario: to make "Change score by the brick's points" or "speed = a Property" the user must discover that the grey
"#" glyph in front of the field is a button (tooltip "Kind of number"). It has no chevron, no outline, and the same
weight as the drag grip. Until hovered it reads as a type icon. Beginners will type numbers forever and ask the AI for
the rest.
fix: draw the kind button as the field's leading segment: inside the field's outline, 22.dp wide, the kind icon plus a
6.dp chevron (`ic_chevron_down`, as `SearchableChoiceButton` has), separated from the number by a 1.dp `outlineVariant`
line, hover background `surfaceContainerHigh`. Tooltip: "A number. Click to use a Property, a random number, …" (new
string per kind family). When the kind isn't the fixed one, keep today's layout. One change in the shared
`MenuIconButton` call sites' face covers all value kinds.
test: update `number-field` snapshots; a UI test that the segment has `Role.DropdownList` semantics and opens the menu
with Enter.

### UX-8 After a project opens there is nothing to click in the middle, and an empty type offers only a "+"
severity: medium · kind: ux · effort: S · verified (quick polish)
where: `ui/WorkspaceHint.kt:117-205` (`HintCards`, `HintCard`, `HintLine`: no `clickable`, no button);
`ui/actorTypes/EventList.kt:92-99` with `EventListLabels.kt:30` (`actor_type_events_empty`: text, the add being the
header's 16.dp "+"); `ui/actorTypes/EventBlocks.kt:216` (`event_blocks_empty`).
PNGs: `workspace-center-hint.png`, `workspace-hint-stacked.png`, `event-list-adding.png`.
scenario: journey "first launch to a running game". The Starter opens on "Lights, camera, action!", which explains the
film metaphor well, then tells the user to find things "on the left" and "the + at the top of the list". The three
cards look like buttons and aren't. In a new type the user reads "Add an Event, then give it Blocks to run." and has to
find a small "+" at the far right of the Events header.
fix: (a) under each card's text add a `TextButton`, left-aligned with it: "Open Ball" (the first Actor type, or "New
Actor type" when there is none), "Open Game" / "New Manager type", "Open main" (the first Scene) / "New Scene"; make the
Play line a real green `Button` "Play" with its shortcut beside it, and the quick-open and AI lines clickable (they call
existing `AppAction`s). (b) In `EventList`'s empty state put an `OutlinedButton` "Add an Event" under the text that opens
the same `SearchableChoiceButton` popup as the "+" (its `face` parameter already allows another face). (c) In an empty
Event keep the text and flash the palette's hint once.
test: `WorkspaceHintTest` clicks; snapshot `workspace-center-hint.png`; `EventListTest` for the button.

### UX-9 Labels cut to the same stub at default panel widths
severity: medium · kind: ux · effort: S · verified (quick polish)
where and PNG:
- `ui/scenes/ActorInspector.kt:100-107` with `scene_inspector_scale_horizontal` "Scale across" and
  `scene_inspector_scale_vertical` "Scale down" in a `NumberPair` inside `Panel.SCENE_INSPECTOR(260.dp)`:
  `scene-editor-handles.png` shows "Scal… 1 | Scal… 1", two fields that can't be told apart. Same panel: "Height Mix…"
  in `scene-editor-several-selected.png`.
- `Panel.SIDEBAR(260.dp)` (`ui-components/.../PanelWidths.kt:29`): `workspace-wide.png` shows "Shared custom Bloc…" and
  the filter's placeholder "Filter types, Scenes, a…".
- `ui/actorTypes/SpriteChoice.kt:50`: "None: draw the sh…" in the default details column (`workspace-wide.png`).
- `ui/sprites/SpriteAnimationPreview.kt:81` `sprite_editor_preview_speed` "Speed (fps)" → "Speed (f…" in the
  fixed-width colors column (`sprite-editor.png`).
- `ui/scenes/SceneOutdatedNote.kt` → "The pr…" (`scene-editor-header-cut-short.png`), a notice cut to two letters with
  the rest only in a tooltip.
scenario: at the sizes Creator opens with, a first-time user sees stubs where the two most similar fields are.
fix: Scale: one label "Scale" before the pair and fields labelled "X" and "Y" (as position is), or strings "Scale X" /
"Scale Y"; "Mixed" placeholder → "—" with tooltip "Mixed" when the field is under 90.dp. Sidebar: default 280.dp,
placeholder "Filter" (the tooltip and the menu keep the long text), row "Shared Blocks". Sprite: "None (a shape)".
Sprite editor: "Speed" with unit text "fps" after the field (`UnitText` exists). Outdated note: when under 160.dp wide
show only a 16.dp `tertiary` warning icon with the tooltip, plus Reload.
test: a `uiTest` per place asserting the full label exists at the default width (`onNodeWithText("Scale X")`), which the
ellipsis makes fail today.

### UX-10 The open Scene is titled by its file name, and its header differs from every other editor's
severity: low · kind: ux · effort: S · verified (quick polish)
where: `ui/scenes/SceneEditorPane.kt:121` `sceneName = state.scene.name` (`ProjectResource.name` = `file.name`,
"level.json") while every command and the sidebar use `state.sceneName` (`SceneStore.nameOf`, "level");
`ui/scenes/SceneHeader.kt:119` play button with no tint; `:100` the Actor list toggle uses `ic_actor_type`.
PNGs: `scene-editor-handles.png` ("level.json"), `scene-editor-health-hints.png` ("level: nothing goes to it" under a
title "level.json"), `sidebar-context-menu.png` ("Level").
scenario: the user clicks "level" in the sidebar and gets "level.json"; hints, the map, Blocks' Scene choosers, and the
delete dialog all say "level". The header's Play is white although "Play is green" everywhere; the title can't be
clicked to rename although a type's can.
fix: pass `state.sceneName`; make it a `RenamableName` dispatching `RenameScene` (click or F2, as the look-and-feel rule
says for names that title something); tint the play icon with the toolbar's play green and label its tooltip "Play from
this Scene" with the shortcut; use a list icon (`ic_list`) for the Actor list toggle so the cast icon keeps one meaning.
test: `SceneHeaderTest`: title is "level"; renaming dispatches `RenameScene`.

### UX-11 Blocks and Events can't be worked with from the keyboard, nor copied anywhere
severity: medium · kind: ux · effort: L · verified (redesign)
where: no `onKeyEvent`/`onPreviewKeyEvent`/`focusable` in `ui/actorTypes/BlockRow.kt`, `EventBlocks.kt`,
`EventListItem.kt`, `EventList.kt`, `BlockPalette.kt` (grep of the package: only `KeyChoiceButton.kt` handles keys);
`BlockRowActions` offers Move up, Move down, Duplicate, Remove (`block-row-menu.png`); no command or string for copying
a Block, an Event, a type, or a Scene (`grep -i 'DuplicateType|DuplicateScene|DuplicateEvent|paste'` in `commands` and
the UI finds only the sprite editor and text fields).
scenario: an experienced developer builds 5,000 Blocks with the mouse only: no Delete on a Block, no arrows between
Events, no Alt+Up/Down to reorder, no Cmd+D. A beginner who made "Brick" and wants "GoldBrick" with the same collision
Event rebuilds it Block by Block, or uses Based on (which is inheritance, not a copy). The same Blocks in two Events of
one type also mean rebuilding.
fix, in this order (each its own command with tests, as every UI change is):
1. Selection: a click on a Block's title bar selects it (1.dp `primary` outline), Shift-click a range of the same
   nesting, Esc clears. Keys while a Block is selected: Delete/Backspace remove, Cmd/Ctrl+D duplicate, Alt+Up/Down
   move (the existing commands), Up/Down move the selection. Events list: Up/Down, Delete (with the existing
   confirmation rules), F2 where renamable.
2. Clipboard: Cmd/Ctrl+C/X/V on selected Blocks, as JSON of `BlockDefinition`s on the system clipboard under a Creator
   prefix; paste validates through the placement rules that `add_blocks` already applies and says why something can't
   go there. "Copy" / "Paste" join the Block's and the Event's ⋮ menus.
3. "Duplicate" in the sidebar menu of an Actor type, a Manager type, and a Scene (`Ball copy`, renamed in place at once).
Shortcuts go into `AppAction` so the menus and tooltips show them.
test: command tests for copy/paste placement refusals; `EventBlocksTest` keys; `ProjectSidebarTest` duplicate.

### UX-12 With no sprites, the Appearance section sends a beginner into `composeResources`
severity: low · kind: ux · effort: S · verified (quick polish)
where: `ui/actorTypes/SpriteChoice.kt:57-63` with `actor_type_sprites_empty` "Put .png images right in the drawable
folder of composeResources to draw Actors as sprites." (strings.xml:741).
PNG: `workspace-wide.png`, `details-column.png`.
scenario: the first thing under Appearance in every new project is an instruction to use the file manager and a folder
name the user has never seen, while the sidebar's + already has "New sprite…", "Sprite from frames…", and "Add sprite…"
(`sidebar-new-menu.png`).
fix: replace the text with "No sprites yet." and two `TextButton`s on one line: "Draw one…" (opens `NewSpriteDialog`,
then selects the new sprite for this type) and "Add an image…" (the file chooser of Add sprite). Keep the folder
sentence as the tooltip of the Sprite label for those who want it.
test: `SpriteChoiceTest`: the buttons call back; snapshot `details-column.png`.

### UX-13 Rule summaries stop before the comparison: "If the game", "If the distance to the nearest Actor of Goblin"
severity: low · kind: ux · effort: M · verified
where: `ui/actorTypes/RuleTexts.kt:36-47` (`rule_if` with only `ConditionKind.title` lowercased, plus a subject for some
kinds).
PNG: `rules-section.png`.
scenario: the Rules list exists so that a state machine can be read top to bottom without opening each Event. "Switch
to sleeping · If the game" doesn't say what about the game; two distance rules with different limits read the same.
fix: a pure `ConditionDefinition.sentence(scope): DomainText` in `commands` or `core` beside the conditions ("the game is
paused", "the distance to the nearest Goblin is less than 200", "speed is more than 0"), used here as "If …" /
"Unless …", cut with an ellipsis and whole in a tooltip. The same sentence then serves UX-4's place texts and the AI's
digest.
test: one golden line per `ConditionKind` (a loop over `ConditionKind.entries` so a new kind without a sentence fails).

### UX-14 The toolbar says "Building…" for every phase of starting, with no time and no phase
severity: low · kind: ux · effort: S · verified (quick polish)
where: `ui/WorkspaceToolbar.kt:438-440` (`is SessionState.Starting -> Res.string.session_starting`), state in
`workspace/.../SessionState.kt:28` (no phase).
PNG: `workspace-toolbar-building.png`.
scenario: the first Play of a new project downloads and compiles for minutes; an Android Play spends most of that
"Starting the emulator…" or "Installing the game…" (strings the console has, lines 181, 189), while the toolbar still
says "Building…" beside an indeterminate ring. Build output doesn't open the console, so a beginner sees no sign of
progress. The project-creation screen already does this well (step name + seconds, `creating-project.png`).
fix: show the newest `ConsoleEntry.Status` of the running start as the toolbar's text (it is already worded for
people), followed by the elapsed time after 5 s: "Starting the emulator Pixel 8… · 42 s". First build of a project:
"Building for the first time, which takes a few minutes…".
test: `WorkspaceToolbarTest` with a Starting state and a status line; snapshot.

### UX-15 Version control: rows that open nothing, Undo's icon on an action that can't be undone, and a promise not kept yet
severity: low · kind: ux · effort: S · verified (quick polish)
where: `ui/git/ChangeRow.kt:36-93` (no `clickable`; discard is `IconActionButton(icon = Res.drawable.ic_undo, …)` at
line 90, always visible; kind as the letters `git_change_added` "A" / "M" / "D" / "!" with no tooltip),
`ui/git/CommitRow.kt:35` (no click), `git_no_repository` "…save versions of your game you can always go back to."
PNGs: `git-many-changes.png`, `git-history-scrolled.png`, `git-screenplay-reminder.png`.
scenario: journey "recover from a mistake". The user opens Version control to see what they changed: "M Ball" can't be
clicked. The only control on the row is the same arrow as the toolbar's Undo, but it throws away everything since the
last commit (a confirmation does say "This can't be undone"). History lists commits that can't be opened or gone back
to, which the empty state promised. Restore and "show what a commit changed" are planned (`plan/08-git.md`); this is
about what is on screen today.
fix: a click on a change row opens what changed (the type, the Scene, or the file, through the existing
`UsageOpening`); the discard button uses a distinct icon (`ic_discard`, an arrow into a bin, or `ic_delete`), is
`hoverReveal`ed like other row extras, and its tooltip reads "Discard the changes to Ball…"; the letter gets a tooltip
("Changed", "New", "Deleted", "Clashes") or is replaced by a 6.dp dot in the same colors with the word in the tooltip;
until Restore lands, word the empty state "…save versions of your game as you go." 
test: `GitPanelTest`: row click calls `onOpen`; snapshot.

### UX-16 A Scene that can't be edited says "The project has no CreatorEntryPoint" and offers "Try again"
severity: low · kind: ux · effort: S · verified (quick polish)
where: strings.xml:816 `error_entry_point_missing` (also 817-819), `ui/texts/SceneProblemTexts.kt:33`, shown by
`CenterNotice` with "Try again" and "Close the Scene".
PNG: `workspace-center-scene-failed.png`.
scenario: someone opens a Kubriko game made by hand. The Scene's notice names a class, doesn't say what to do, and its
primary button repeats what just failed. Most of Creator's errors end with the next step; this one doesn't.
fix: "This game isn't set up for Kubriko Creator's Scene editor yet: it has no CreatorEntryPoint, which hands Creator
the game's Actors." with the primary button "Ask the assistant to set it up" (AI on) and a secondary "How to set it up"
opening the documentation; "Try again" stays as the third, quiet one. `…_multiple`: name the two classes found.
test: `SceneProblemTextsTest` literals; `WorkspaceCenterTest` snapshot.

### UX-17 Every category of the project's own custom Blocks is the same Σ tab
severity: low · kind: ux · effort: S · verified (quick polish)
where: `ui/actorTypes/BlockPalette.kt:217-227` (`is PaletteTab.Own -> BlockCategory.CUSTOM.icon` and `.accent`). The tabs
being icons is a documented decision (`ui/actorTypes/CLAUDE.md`); it fails for exactly these tabs, since the icon is all
that tells tabs apart.
PNG: `block-palette-tabs.png` (two identical Σ side by side).
scenario: a project with own categories "Combat", "Dialogue", "Inventory" shows Σ Σ Σ Σ; the user hovers each for its
tooltip every time.
fix: an own tab shows the first two letters of its name ("Co", "Di", "In") in `labelSmall`, bold, in the custom accent,
inside the same 28.dp tab; or let a category take the icon of its first custom Block (`CustomBlockIcons` exists).
test: `BlockPaletteTest`: two own tabs have different faces; snapshot.

### UX-18 A project reopens on the welcome hint rather than where the user left it
severity: low · kind: ux · effort: S · plausible (no persistence of the selection found: `SelectionController.kt:37`
starts `openText` at null and nothing in `settings/`, `recent/`, or `workspace/` stores a last selection; I did not
trace `BlockTypesController.selectedName`'s first value)
scenario: an experienced user with 500 types quits on `enemies/Bat`, Event 12, and next morning starts from "Lights,
camera, action!" and the sidebar's top.
fix: keep the last `WorkspaceSelection` (and the open side panel) per project in `.kubriko/` editor-private state or in
`RecentProject`, restored after the project loads if it still exists; the hint stays for projects opened the first time.
test: `WorkspaceControllerTest`: close and reopen restores a type selection; a deleted one falls back to the hint.

### UX-19 A switch inside a Block lights up as a tight square box
severity: low · kind: ux · effort: S · plausible (seen where the tests clicked; the shape follows from the code)
where: `ui-components/.../components/LabeledSwitch.kt` (`toggleable` on a `Row` with `contentPadding = PaddingValues()`
and no clip), as Blocks call it.
PNGs: `move-with-keys.png` ("Diagonally too"), `animate-position.png` ("From this Actor").
scenario: hovering or pressing a Block's switch draws a sharp-cornered rectangle hugging the text, the only square
highlight in an interface of 6 to 8.dp corners.
fix: in `LabeledSwitch`, `clip(RoundedCornerShape(6.dp))` before `toggleable` and a default
`contentPadding = PaddingValues(horizontal = 4.dp)` for the inline (non-`fullBleed`) use.
test: `labeled-switch` snapshot with a hover.

---

## What works well and must not be broken

- **Error and refusal wording** is the best part of the product: nearly every string says what happened, why, and what
  to do next (`new-project-failed.png`, `new-sprite-dialog.png`, `welcome-unreadable-project-file.png`,
  `project-settings.png`'s version name, the Android/iOS status lines, `turn-review-partly-undone.png`). Keep this voice
  for every new string.
- **The delete confirmation** (`delete-confirmation.png`): lists every place that changes with it, what happens to
  each, and what is left broken, in one undoable step. A model for every destructive action.
- **The film vocabulary and one accent per kind** (cast red, crew teal, Scenes yellow, Play green) are consistent across
  the sidebar, the map, the hint, and Blocks, and make the icon-only palette tabs learnable.
- **Blocks as cards**: the category stripe, indentation of sections with "End of If" rows, parameters as sentence-like
  chips, missing references shown in place in red ("Brick no longer exists", `block-rows-missing.png`).
- **Master-detail dialogs** (Settings, Project settings) with explanations under each label, and platform switches that
  explain why one is unavailable (`project-settings-targets.png`, `new-project-targets.png`).
- **Responsive folding** of the type editor (details, then the palette, into tabs: `workspace-narrow.png`,
  `workspace-narrowest.png`) and stacked hint cards; nothing overlaps at 960 × 600.
- **Quick open** (fuzzy, highlights matches, Properties included, `quick-open-filtered.png`), the sidebar filter with
  "Nothing matches.", Find usages in every menu, and Search's "And 3 more: search for something longer".
- **The assistant panel**: starter prompts that only fill the composer, the plan checklist with Approve, question cards
  with chips plus a free answer, permission cards, "The assistant is still working" on leaving, and the page review
  diff with Keep/Undo (`page-editor-review.png`).
- **The console opening by itself** for problems and the first log line, with locations as links.
- **Project creation**: template chips with one sentence each, the resulting path shown before Create, a named step
  with seconds and Cancel while creating.
- **Contrast**: body text is about 12:1 and secondary text about 6:1 on the dark surface, and 5.6:1 on the light one;
  the low contrast is in borders and fills, where it is calm, not in text. Field borders (`outlineVariant` on `surface`,
  about 1.3:1) rely on the label inside each field, which every `CompactTextField` has; keep that label mandatory.

## Checked and found solid

- Welcome and recent projects at short and narrow windows (`welcome-short-window.png`, `welcome-narrow-window.png`,
  `recent-projects.png` with start-ellipsis paths and "Not found:").
- New project form at a short window (`new-project-short-window.png`), name refusals, the idea start.
- Creator settings and Project settings at their smallest sizes (`creator-settings-smallest-window.png`,
  `creator-settings-narrow.png`).
- Workspace notices: folder gone (Locate… / Close project), generated file changed by hand (Discard the edits / Not now).
- Sidebar: context menu with F2, hover ⋮, folders, drag preview, new-item menu, filter states, module headers.
- Assistant setup popover with long account names (`assistant-setup-long-account-*.png`), sign-in cards, failure cards
  with Try again, agent download progress.
- Page editor: rendered Markdown, in-place chunk editing with a small toolbar, mentions, "Build this with the
  assistant".
- Sprite editor layout, onion skin controls, new sprite and sprite sheet dialogs (apart from the one label in UX-9).
- Play target menu with empty Android state ("Set up more emulators…", "Configure platforms…").
- Snapshot artifacts listed at the top were checked in code and are not findings.
