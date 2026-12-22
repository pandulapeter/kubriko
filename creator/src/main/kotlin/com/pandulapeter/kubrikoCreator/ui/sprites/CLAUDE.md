<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/sprites

The sprite editor (`ui/sprites`) is the one exception to saving every change as it is made: it keeps what is drawn in a
`SpriteDraft` (with undo and redo of its own, stroke by stroke) until the user saves it, as an image editor does, so a
half-drawn sprite reaches neither the game nor git; the save is one `SaveSprite` command (not a tool: the AI draws
through `DrawPixels` and `EditSprite`, which save as they go), and the Image menu applies `EditSprite.edited` to the
draft, so it changes pixels exactly as the AI's command, as the frame strip applies `EditSpriteFrames.edited`; the
preview's speed is the draft's sheet too, so it is saved with the frames rather than through `set_sprite_sheet`, which
would be written over.

- Undo and redo, the toolbar's buttons as well as the shortcuts (`EditorHistory`, which `WorkspaceUiState` holds the
  editor's state as), pass on to the workspace once the draft has no steps left.
- While it holds changes it sets `SelectionController.leaveGuard`, so showing something else, closing the project, or
  quitting asks to save first, and following the AI's steps pauses. A change to the sprite from elsewhere replaces an
  unchanged draft, and is offered beside a changed one rather than dropping either. Its `SpriteEditorState` lives as
  long as the workspace, so the colors, the tool, and what was copied go from one sprite to the next, while the view and
  the selection start over.
- The editor follows its sprite (`rememberOpenSpriteFile`): renamed in Creator, it stays open with its view and its
  changes, under an identity of its own rather than its path; gone from the disk and the scan, it closes without
  asking, since its changes could be saved nowhere, and the console says they were dropped. A file that isn't there
  leaves the frames read before shown until then, so a rename never flashes a notice, and a project whose whole folder
  is gone keeps its draft. One just made opens before its file is there (`makeSprite`), showing progress until a scan
  found it.
