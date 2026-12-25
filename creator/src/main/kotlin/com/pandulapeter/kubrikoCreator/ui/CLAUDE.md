<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui

The workspace's screen (sidebar, center, panels, and console), and what its editors share. The editors have packages of
their own.

- The workspace screen's own panels, dialogs, and the AI step the user went back to live in `WorkspaceUiState`, a plain
  class its tests reach without a UI. `AppScreen.Workspace` holds it, not the composition, so a window built again
  after its UI threw keeps everything but the open dialogs (`closeDialogs`).
- A side panel leaves the composition when it closes (`AnimatedSidePanel`), so what the user was writing in it (the
  commit message, the text for the assistant, one per conversation) and what it had open (the assistant's forms and
  its search of the conversations) is kept in `WorkspaceUiState` too, never in a `remember` of the panel. The
  sidebar's filter and whether the console is open are kept there for the window built again. The open panel is kept
  with the project (`KeepingTheOpenPanel`); the AI's never opens by itself where that would start its agent.
- A composition local of the workspace is provided in `WorkspaceLocals`, from the controller's parts, so that
  `WorkspaceScreen.kt`, the only part of it that may take the controller, doesn't grow.
- What names a place of the project goes there through `LocalPlaceOpening`, and words it through `typePlaceText`, so that every
  name of a place reads and works the same.
- The workspace takes the focus back when nothing in it is focused, also when what was focused goes, so Cmd/Ctrl+Z always
  reaches the undo history.
- What commits something as it leaves the screen does it through `CommittingOpenEdit`, so that closing the project loses
  nothing.
- An editor whose value fields report every edit as a command is shown in `ProjectBoundFields`: Cmd/Ctrl+Z in such a field
  steps the project's history instead of the field's own text, which would be one more command. A field with text of its
  own (a search, a name before it is committed, what isn't a number) keeps its own undo, as does every field in a dialog, past which the
  history must not be stepped.
- The keys of the editor's lists are one table, `ListShortcut`, which their key handlers and menus both read; a list that
  takes keys holds the focus for its rows (`listFocus`).
- The workspace's shortcuts read `isPrimaryModifierPressed` (Cmd on macOS, Ctrl elsewhere), never either key, since
  the other one belongs to the system or the text field.
- A shortcut runs by one path: the system's menu bar takes those marked `AppAction.isMenuAccelerator` (the window's key
  handler elsewhere), and the rest stay with the workspace. A key a text field needs (undo, redo, find) must never be an
  accelerator, which the field would lose.
- The search shortcuts are read before the focused element sees the key (`onPreviewKeyEvent`), so a text field never
  swallows them.
- Where the story of the game played is (`StoryPanel`) is never dropped for want of room: it is beside the console's
  lines, above them in a narrow one, and in the header of a collapsed one (`CollapsedStory`), in as few words as fit.
- Quick open offers what a page can mention, plus every type's Properties, custom Blocks, and beats, the custom Events, the
  cast, and the conversations, and opens what Creator has no editor for in the system's app, as a page's link does.

## The sidebar

- Groups, folders, and items all work alike: the same ⋮ and right-click menu, the keys written in it (`ListShortcut`, and F2 for Rename), names typed in place as a field looking
  like the row it becomes, and an item or folder dropped on any row moves into that row's folder (onto the header or an
  item outside every folder, out of them all), through `move_folder` for a folder, never into itself.
  Whatever can be dragged has "Move to folder…" in its menu too (`SidebarItem`'s and `SidebarFolderRow`'s `moved`, `SidebarMoving`), which reaches
  folders the filter or a closed group hides, and the list scrolls while something is held at its edge (`ScrollingAtEdges`).
- Every file of the project is listed: what has no group of its own is among the Other files (`otherFileItems`), by its folder.
- A dragged row stays composed while the list scrolls it away (`rememberDragPin`), and a row that goes ends its drag.
- **The keys walk the list, not its rows:** the list holds the focus as one Tab stop, and `SidebarWalk` keeps the row it is
  at by key, since a row's own focus would go with the row when it is deleted, closed over, or brought back late under a new
  name. So every row is listed through `SidebarListScope`, which gathers the order the arrows follow, does what keys ask of
  it through `sidebarRow` (never its own `clickable`), and gives its buttons `sidebarRowButton`. A naming ends through
  `SidebarNamingState.finish`, which gives the focus back to the row of what was named.
- A type's copy is verbatim, so Blocks of it that name the original go on naming the original, as Actors of one kind
  meeting each other need.
- What belongs to the whole game rather than to one kind of type is a `SidebarFixedRow` of the Game group (`gameSection`),
  first in the module holding the game. The shared custom Blocks stay under Actor types, the only ones that call them. The
  filter finds both by their titles, and keeps their group for them.
- Story opens an overview of what is listed elsewhere too, the storylines among the Manager types, so filtering finds a beat
  under its type, never twice.
- What a row opens in one editor (the members of the cast, the conversations, the shared custom Blocks, a storyline's beats) is no row of its own but
  while the filter finds it (`SidebarFindable`), under the row it is in.
- Headers have no + of their own: the one + is the New menu beside the filter, offering every kind the project can make
  (a document always, so a project without bands or documents can still start one). It opens the band the new thing goes
  in and scrolls its name field into view (`revealItem`, since a lazy list knows only what it laid out).
- Whatever else offers to make something asks the sidebar to (`WorkspaceUiState.newItemRequest`), so a new thing is always
  named in one place, where it goes.
- Whatever is selected from elsewhere is shown in the sidebar too (`RevealingSelection`), once: a folder the user closes
  over it afterwards stays closed.
- The filter shows the folders that hold matches opened; the ones the user collapsed come back once it is cleared.
- Opening a closed folder, container, group, or module opens it with every folder in it closed, so a deep tree opens a
  level at a time.
- What is open is kept by key (`SidebarKeys`), so a folder keeps its state while rows come and go, and follows it
  whoever moves or renames it (undo, redo, and an AI too), told by the command before anything moves (`FolderMoves`),
  since the moved folder shows before any later notice would arrive. The types are read after the files, so a kept
  choice about what isn't shown is forgotten only once the whole project was read.
- Buttons are laid over the end of a row's name (`SidebarRowTitle`), so a long name isn't cut while nothing is pointed
  at. Every row moves with `sidebarItemMotion`, and the list starts with a row that never changes, so bands inserted
  above the first group keep the top in view.
- **Modules** show their groups under a band each (none in a project of one), nested as the folders are and named by the
  folder's own name, never by a Gradle path. The branch holding the game's module comes first and is the only one open
  at first.
- A module naming a Kubriko library lists every group, an empty one as only its faded header; any other lists what it
  has, and is left out when that is nothing.
- Modules are only read: types and new Scenes stay in the modules Creator writes them to (`ProjectLayout`), whose groups
  alone add items and folders, while another module's Scenes still open, move between its own folders, and are deleted.
  New Scenes go where the generated code loads them from (`BlockTypeStore.scenePath`), even when other modules have
  Scenes.
- The Screenplay group is in the module holding the game only, since pages are the whole project's, and in a project
  that isn't opted in only once it has pages.
- Documents have no group: each is a row in the band of the folder it is in, after the groups, so where it lies stays
  visible. Deleting one or adding it to the screenplay waits for its own confirmation, since the file is the user's and
  has no usages to list.
- Kotlin files are grouped by what the code is: the shared source sets at the top, each platform's in a
  container, and a folder per package each file declares (`KotlinPackages`), since Kotlin lets folders leave out the
  shared root package. A new one goes where the row's files are (`kotlinPlaceOf`), for the same reason. The files without a
  list of their own are changed there too, and deleting any of them asks first, as for a document.
- The folder new audio goes to (`sounds`) is hidden while it holds everything its group shows
  (`FolderTreeGroupState.root`).

## Health hints

- A finding is one line where its subject is edited (`HealthHintsList`), never sentences in the Blocks' room, and is
  routed only through `LocalPlaceOpening`, so the Game map and the editors never differ. What a type only lacks because it
  isn't finished yet (`isAboutUnfinished`) is said by the map alone. Only problems and the screenplay's also mark the
  sidebar row, and the closed folder it is in, since a dot on every row nothing goes to would be noise. A first Scene that
  doesn't exist keeps the game from starting, so it is a notice under the toolbar (`GameSettingsNotice`) instead.

## The AI in the editor

- Following the AI goes only to what a step changes (`AiStep.changesProject`), each step staying at least the settings'
  delay (`AiStepPacing`). A placed Actor's ID is known only once it is placed, so a change can name what it was about
  through `Applied.target`. The activity bar's Follow switch writes the same setting as Creator settings
  (`LocalAiActivitySettings`).
- Following waits while the user works in the center (`UserActivity`: a key or pointer press, or a drag, within the last
  3 seconds), then goes to the newest change only, so typing or dragging is never pulled away; the activity bar says it
  is paused and offers to go at once.
- The AI button of a description (`WriteDescriptionButton`) sends its prompt to the conversation shown rather than a
  hidden one, so the change is reviewed like any other turn, and shows only while that conversation takes prompts.
- The toolbar's AI toggle says what the assistant needs while its panel may be closed (`AssistantAttention`): a dot while
  a permission or a question (an outside client's too) waits, which also asks the system for the user's attention once
  when the window isn't focused, and a slow pulse while a turn runs.
- Asking the assistant about build problems (from a console line, or the summary above the lines) only writes the request
  and adds the problem to what goes with the next message (`AssistantDrafts.chosenProblem`), so the user reads it, or adds
  to it, before sending it.
- What the center shows beyond the selection reaches the AI panel as chips through `EditorAttention`, which the editors
  report to, since only they know it. A picture costs far more than a link, so the Scene's is off until the user turns
  it on.
