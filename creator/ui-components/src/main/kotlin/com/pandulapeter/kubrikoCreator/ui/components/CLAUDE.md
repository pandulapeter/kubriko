<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/components

Components every screen shares. They take state and callbacks, and a `FieldError` rather than a domain text, since they
sit below the commands.

- Every menu is a `RightClickMenu` (compact rows, as tall as the window lets it, scrolling to the popover's edges;
  `MenuButton`, `MenuIconButton`, and `RowActionsButton` open one under themselves through a `MenuAnchor`), a list in a
  popup that its height still cuts off fades out at that edge (`scrollEdgeFades`), so it never looks complete when it
  isn't, and every menu and popup looks like one (`MenuStyle`: brighter than any panel, with an edge and a shadow), so
  it never reads as part of the panel it opened from, and is held by the button it belongs to (`RowActionsButton`, or a
  `Box` with it), since a popup counts as one more child of the row it is in and would move its neighbours.
- Every dialog is a `CreatorDialog` or a `MasterDetailDialog`, which count themselves in `LocalOpenDialogs`: the menu bar and
  the window's shortcuts are reached past a dialog, and stay off only while they know of it.
- What a text field reports counts as typed (`TypedEdits`) only while its `onValueChange` runs, which is how an edit typed into
  a value merges with the one before it while each choice is a step to undo: hand the change on at once, never from an
  effect or a coroutine, or every letter becomes a step.
- A field keeps what is typed into it while the command that makes it waits for its turn, and takes the value it is given again only
  if that is refused (`FieldEdits`): build one on `CompactTextField` (`FieldSourcesTest`) or `rememberFieldDraft`, never on its
  value alone, and wrap one shown for one thing after another in a `key` of that thing, or it keeps what was typed for the last.
- A panel's background reaches its divider: a `PanelSplitter` is a one-pixel line with its grip laid over both
  neighbours.
