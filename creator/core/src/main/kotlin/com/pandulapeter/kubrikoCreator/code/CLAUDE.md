<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# code

What the code editor does to the project's text files, without any UI: telling their languages apart, coloring them, what its
keys change, finding, and reading and writing them.

- Everything but `CodeFiles` is a pure function of the text, which has `\n` line breaks, and takes time in proportion to it: the
  editor asks again after every key pressed. Coloring goes by the text alone, never by what a name means, so an unfinished
  file is colored too (`CodeHighlighterTest` throws random texts at every language).
- Kotlin's comments and strings are told by `KotlinScanner`, as everywhere.
- `CodeFiles.follow` looks at the one file shown by its stamp rather than waiting for the watcher, which leaves out generated
  code and Kubriko Creator's own writes, and knows nothing of a file of any other kind.
