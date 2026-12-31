<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/code

The code editor: a text file of the project in the center, among the tabs of those open (`CodeCenter`).

- **A save is asked for,** by its shortcut, by leaving the text (another panel, another window), and by leaving the center,
  closing the project, or building (`OpenEdit.saveForBuild`), never by a pause in typing as a page's is: everything the project
  is made of follows a saved file, so an unfinished line would build the Scene view and the playing game again and fail.
- What is typed is never dropped (`CodeEditorState`): the file is written only while it is as it was last read, so one changed
  elsewhere meanwhile is a conflict the user settles, seeing what differs, and one that is gone stays open to be put back, with the line breaks
  it had. One that is no text any more, or too long, stays too while something typed isn't saved, and nothing is saved that
  couldn't be shown again (`CodeFiles.canHold`).
- **The undo steps are the editor's own** (`CodeHistory`): a field forgets its steps whenever its text is changed by anything
  but typing, which every key that indents or comments does. So every change goes through `CodeEditorState.apply`, or through
  `CodeTyping`, which notes what is typed. The project's history has a save as one step.
- Lines never wrap, so the editor scrolls itself, following the caret, and the gutter draws only the lines shown. Colors come
  from an `OutputTransformation` that adds styles and changes no character, so the caret and the copied text are the file's.
- The problems are the last build's, at the lines it named: they move with nothing typed since.
- A function Blocks can call has a mark in the gutter that finds them (`CodeWords`), and what uses hand-written Kotlin, a Block or a
  type, opens it where it is declared (`LocalKotlinCodeOpener`). One without a sentence gets a mark at the caret's line that asks
  for it (`MakeWordDialog`); whether Blocks can use it is told by reading the words with the changed text (`KotlinWordMaker`),
  never by rules of the editor's own.
- A file renamed from the sidebar, or by an undo, keeps its tab and what is typed into it (`FollowingMovedFiles`).
- Kotlin that is no file, a Kotlin Block's or a Manager type's Kotlin UI, opens in the same editor in a dialog
  (`KotlinCodeDialog`), which lists what a Block's code can name (`KotlinBlockNames`). It saves as it goes too, whatever closed
  it: once its Block is gone, or its code was changed elsewhere too, what was typed is a refused edit the user can copy it from.
- Kubriko Creator edits any file that `CodeLanguage` knows to be text. Everything that leads to one goes through `openInCode`,
  and only what it doesn't know opens in the system's app.
