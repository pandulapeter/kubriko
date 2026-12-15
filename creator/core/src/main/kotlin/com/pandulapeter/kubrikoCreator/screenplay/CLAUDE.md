<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# screenplay

The screenplay's pages (`screenplay/**/*.md`) and the project's other Markdown files (the documents), which are the
user's.

- Pages are written only by the page commands through `ScreenplayStore`, which checks the folder again before writing,
  so a page made outside meanwhile is never written over, and neither reads nor writes one that isn't UTF-8 text. Such
  a page can still be deleted, and every deleted page comes back with the bytes it had.
- A page's images lie next to it (`<page>-<n>.<ext>`), are only ever written as new files, and are scaled to
  `PageImages.MAXIMUM_WIDTH`, since pages live in git.
- `DocumentStore` knows the documents from the last scan and its own writes, and never creates or moves one over a
  file. Like a page, a document that isn't UTF-8 text is neither read nor written, whichever command asks, but can
  still be deleted, and every deleted document comes back with the bytes it had.
- Links are relative Markdown links to the thing's own file (`PageLinks`), so they work on GitHub and in IntelliJ too;
  `Mention` tells what they name from the path alone, so a mention of something deleted still says what it was.
- Creator's own moves are recorded (`MovedFiles`), sprites' and the other resources' too, so the open page or sprite
  follows them, keeping what is being typed or drawn.
- A page's shape (a `# Title`, a one-sentence summary as its first paragraph, headed sections, and an optional `##
  Planned` list at the end, read by `PageText`) is checked by the health checks, never forced on the user. With AI
  features off, pages, mentions, and their checks all stay, being the editor's.
- `ScreenplaySettings` has a file of its own (`.kubriko/screenplay.json`), absent while it would hold only the defaults,
  so undoing the first change leaves no file.
