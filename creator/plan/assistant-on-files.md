<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# The assistant works on files

Decided by the user on 2026-12-03: the in-app assistant works the way an agent does in Android Studio. It reads and edits
the project's files with its own tools instead of through Creator's ~140, which cost 33,000 tokens of schemas, hold it to
what Creator's commands can do, and need new code for every Block. **Behavior is built from Blocks by default**, so the user
can read and change it; Kotlin is for what Blocks can't do, or when the user asks for code.

## Design

- **Files:** every agent works in the project's folder with its own reading, writing, and editing tools. Editing a file in
  the project needs no question, since Undo restores it; running a command, or touching anything outside, asks the user.
- **Blocks on demand:** Creator writes the format of the files in `.kubriko/` (Events, Blocks, conditions, values, Scenes)
  as Markdown into `.kubriko/local/guide/`, generated from the model, one file per topic. The system prompt says where it is
  rather than holding the 14,000-token catalog.
- **Checking:** `check_project` reads the files again and names every mistake with its file, type, Event, and Block: what
  can't be read, what the editor would refuse, and what names something missing. Creator runs it when a turn that changed
  files ends, and hands new mistakes back to the agent once.
- **Undo:** a checkpoint of the project's files is taken before each turn. Undo puts back the files the turn changed, except
  those changed again since, which it names.
- **Tools that stay** are what files can't do: playing (start, stop, wait, press keys, screenshot, console), building,
  `check_project`, `ask_user`, `set_plan`, `remember_for_next_time`, and renaming and deleting with everything that refers to
  it, as an IDE's refactorings do.
- The commands stay as the UI's path and its undo history. They stop being tools, with no schema, description, or English
  rejection of their own.

## Order

1. `check_project`.
2. Checkpoints, and a turn's Undo through them.
3. The guide files.
4. The switch: the agents' own file tools, the project's folder, the short system prompt, and the short tool list.
5. Deleting what only served the tools: schemas and their descriptions, `check_change`, read deltas, notations only the AI
   read, the read-only modes, and the eval set's recorded calls (recorded again on the new approach).
6. Principle 5 in `creator/CLAUDE.md`, and "Every change to a project is a command", say what holds now.
