<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# kubrikoCreator (the app)

The app's entry point, state, and every screen. These rules hold for all of the UI, in `ui` and below.

## Shared building blocks

Use these rather than your own:

- `BufferedTextField`, with `ListItemKeys` for the rows holding one, so a row keeps its text when one above it goes;
  `LabeledSwitch`.
- `CreatorDialog`, whose text scrolls in a low window (one that scrolls a part of itself says so, `isTextScrolled`), and `MasterDetailDialog` (with `SettingsRow`) for every dialog of several groups.
- `SearchableChoiceButton` for every choice of the project's contents, which grow without bound (it filters once there
  are more than eight); `KeyChoiceButton` ranks keys by the same `matchingOptions`.
- `PanelWidths` with `sidePanel` and `PanelSplitter` for every resizable panel, and `AnimatedSidePanel` for one that
  opens and closes.
- `RightClickMenu` and `hoverReveal` for what a row offers besides its main action, `DragPreviewChip`, and
  `CreatorMotion` for every transition.

## Look and feel

- Desktop-sized from the start, at Campfire's 0.85 interface scale, with the JetBrains Runtime title bar the content
  extends under; icons are vector drawables, and every string is in `strings.xml` with plain apostrophes. Only the UI
  reads `Res`: the model, commands, and workspace hand it `DomainText`s, worded by `DomainText.text`.
- **Friendly, and told as a film:** Actor types are the actors, the members of the Cast the characters with a name,
  Manager types the crew, and Scenes the scenes being shot, never scenery. Each kind of thing keeps one `Accent` everywhere it shows (the cast, the crew, the Scenes, Events, and
  every Block category), and Play is green.
- What a game is built for (the desktop, the web, Android, iOS) is a **platform** in every text the user reads; "target"
  is the code's and the commands' word for it.
- Beginner-friendly by default: one Block category at a time, Blocks added by a click or a drag, and anything advanced
  under More options.
- **Calm and desktop-like:** soft, low-contrast colors, compact controls, small corners, and dialogs of several groups
  as a list of pages beside the chosen one rather than one long scroll.
- What moves for as long as something works (the AI may for an hour) is a `Spinner` or `pulsing`, never an infinite
  transition or one of Material's own spinners, which redraw the window on every display frame (`CalmMotionTest`).
- A row shows its main action; the rest (remove, or a ⋮ `RowActionsButton` opening the same `RightClickMenu` as a
  right-click) fade in while it is pointed at or focused, never only in the right-click menu.
- A name that titles something (a type, a state, a routine, a custom Block, a custom Event) is renamed one way: by a click
  on it or F2, in place (`RenamableName`), its row's menu, if it has one, opening the same field. A name that is one field of
  a form beside a value (a Property, a parameter) is a `CommittedNameField`, and a row a click opens (the sidebar's, the custom Events') is
  renamed in the row, from its menu or by F2. A menu's Rename is a `renameAction`, whose shortcut the row's `renamedByShortcut` takes (in the sidebar, `SidebarWalk`).
- Settings that rarely change stay behind a button rather than on screen.
- A clickable row's background and press feedback span its whole panel (`fullBleed` on a padded page); only what is
  drawn as a card (a Block, a chip) keeps its own shape.
- **Nothing pops in:** panels, pages, notices, list rows, and dialogs move or fade with `CreatorMotion`'s durations.
- **Usable at any window size:** what sits side by side shrinks together and then stacks, never squeezing only the last
  of them, and labels end in an ellipsis rather than wrapping a header. What is composed at one place or another by the room
  there is goes through `rememberMovable`, or resizing the window closes the dialog open over it and drops what is typed in it;
  and what a low window leaves no room for scrolls, so that no control is ever out of reach (`OddWindowsTest`, `RandomWindowTest`).

## The app

- Only the screens' entry files (`ui/AppContent.kt` and `ui/WorkspaceScreen.kt`) take the app, workspace, or assistant
  controller (`PackageLayeringTest`).
- Every way of quitting goes through `AppQuit`: the window's close button and the system's own Quit (on macOS the app
  menu's, the Dock's, and logging out, through `handleSystemQuit`, since the JDK's default ends the process at once). The
  system is answered once the app has shut down, so a logout goes on, or refused at once when leaving the project has to
  ask: a dialog can close without calling back, which would leave the logout waiting.
- Every way of leaving a project (closing it, opening or starting another, quitting) goes through `LeavingGuard`, which
  asks about a running assistant turn before the sprite editor's unsaved changes, since that dialog's Discard drops the
  draft at once while keeping the assistant working loses nothing; the turns are stopped only once both let the user go.
- Files and folders are asked for through `LocalFileChoosing`, never a chooser made where it is needed: the app gives it
  the system's dialogs (`SystemFileDialogs`), and a test its answers, without which asking fails it.
- What a click opens outside Kubriko Creator (an address, a file) goes through `LocalSystemOpening`, which never blocks the
  window, never throws into it, and shows what couldn't be opened, so that it can be copied.
- What the app does from its menus and shortcuts is an `AppAction`, the one table of shortcuts, which the key handlers,
  the menus, and the tooltips read; `AppActions` holds what each does now, and nothing for one that can't be done, so a
  menu entry and its key are never out of step with the toolbar. They do nothing past an open dialog, which the system's
  menu bar doesn't know about.
- The menus are in the system's menu bar on macOS and under the toolbar's ⋮ elsewhere, since a Swing menu bar would sit
  inside the window, and the title bar's strip takes no clicks (and doesn't exist on Linux).
- While the app quits, the window shows only `QuittingScreen`, which takes no input: closing the project puts the
  welcome screen behind it, where a click could otherwise open another project halfway through.
- Quitting (`AppGraph.shutdown`) closes the AI server and the agent off the UI thread, side by side with the open project,
  then waits for the settings' last save, all within `CLOSING_TIMEOUT_IN_MILLISECONDS`, which is derived from the
  workspace's own bounded waits plus 5 seconds, never written as a literal.
- The screen left goes at once and the next one fades in (`fadeInOnChange` by `transitionKey`), never as a crossfade,
  which would keep a closed project's workspace on screen, taking clicks.
- An exception nothing catches (`unexpectedProblemHandler`, on the app's scope and each workspace's) is reported in the
  open project's console, or on the welcome screen, and the rest keeps running.
