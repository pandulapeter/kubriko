<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/screenplay

Commands on the screenplay's pages and the documents, written through `ScreenplayStore` and `DocumentStore`.

- Links follow every file a rename or move moves (`withMentionsFollowed`), which also writes a moved page's or
  document's own links again from where it is now. Undo moves back, then writes the files back byte for byte with
  `RestoreMarkdown`, so a stale link isn't turned into another.
- A page's images move and are renamed with it, and are deleted with it only when no other page shows them and the user
  agrees; undo brings back the bytes.
- A deleted page or document comes back with the bytes it had (`RestorePage`, `RestoreDocument`), so one that isn't
  UTF-8 text can be deleted, though never edited.
- Deleting a page turns the links to it into text the same way, and the AI still hears which pages mentioned what it
  deleted (`mentionedIn`), since their prose may still describe it.
- Documents are the user's, so renames and deletes leave their mentions as they are.
