<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/managerTypes

Manager types, the texts they draw, and their hand-written Composables; their Events, Blocks, and Properties are changed
by `actorTypes`' commands.

- A Composable's file (`<package>/ui/<Name>.kt`) is made by `create_composable`, never over a file. Undoing that removes
  it only while it still holds what it was made with (`RemoveCreatedFile`), and redoing writes it back only where no
  file is (`RestoreCreatedFile`). It is the one kind of Kotlin file the AI is told to write, since a game's UI beyond
  texts is Compose.
