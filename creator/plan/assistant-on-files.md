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

- **Checking:** Creator runs `check_project` when a turn that changed
  files ends, and hands new mistakes back to the agent once.
- The commands stay as the UI's path and its undo history. They stop being tools, with no schema, description, or English
  rejection of their own.

## Order

1. `check_project` at the end of a turn, and a page's review (`PageReviews`) from the turn's checkpoint, since a page edited
   as a file has no undo step.
2. Deleting what only served the tools: schemas and their descriptions, `check_change`, read deltas, notations only the AI
   read, the read-only modes, and the eval set's recorded calls (recorded again on the new approach).
3. Principle 5 in `creator/CLAUDE.md`, and "Every change to a project is a command", say what holds now.
