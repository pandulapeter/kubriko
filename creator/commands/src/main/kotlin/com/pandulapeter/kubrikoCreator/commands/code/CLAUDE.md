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

`CreateFile`, `RenameFile`, and `DeleteFile` change the files the sidebar lists as Kotlin or as others, no tools either. What has a
list of its own (a sprite, a Scene, a document) is made and renamed by that list's commands, which know what refers to it, so
`FileNaming` refuses a name that would put a file there. Renaming a file changes nothing in it nor in the build: a class keeps
its name, and a build file naming the class a Kotlin file is compiled to is told in the console.
