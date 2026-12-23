<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/screenplay

The editor of pages and documents.

- The page editor edits one chunk (lines between blank ones, `PageChunks`) at a time in place, inside the text around it
  as it was when the chunk opened, so typing a blank line doesn't move the field. It saves the whole page through
  `edit_page` a moment after typing pauses, and every few seconds while it doesn't. What is typed is never dropped: a
  change from elsewhere moves the text around it (`regionAfterChange`), and one to the same chunk while something typed
  isn't saved yet is a conflict, nothing being saved until the user settles it (left unsettled, both are kept).
- A page may come from anyone, so only a web or mail address opens, after it is shown, and a project file Creator has no
  view of opens in the system's app only for kinds it can't run (`canOpenOutside`).
- While a turn offered for review (Keep and Undo after a turn) changed the open page, the page editor shows the page as
  a diff of its Markdown from before the turn, with the turn's Keep and Undo, instead of the page (`PageReview`); what
  it was comes from the turn's checkpoint (`AssistantTurns.pageBefore`), which Undo restores too, following the turn's
  moves. A page Undo would leave alone has no review, and none has one while a later turn of the conversation runs, so
  the diff is always what Undo brings back.
- A page or document that isn't UTF-8 text is neither shown nor edited: the center says so in its place
  (`OpenMarkdown.NotUtf8`), and shows nothing while a file is still being read, so no notice flashes before a page.
