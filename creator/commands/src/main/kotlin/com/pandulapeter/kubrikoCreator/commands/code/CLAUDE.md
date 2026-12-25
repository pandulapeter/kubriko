<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/code

`WriteCode` saves what the code editor has, and is no tool: agents edit files themselves. It goes through
`CommandContext.editing`, so the watcher reports the save and the types, the Scene view, and the playing game follow it as they
follow one made in IntelliJ, and it refuses to write over anything the editor hadn't read (`Input.known`).
