<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# myBlocks

The user's own Blocks, a library in Creator's settings folder that every project can copy from. The rules of what may go in and out
are commands (`commands/myBlocks/CLAUDE.md`).

- A file per Block, named after it, holding a custom Block in the project format and that format's version. A migration of
  the project format has to migrate these files too.
- **Read strictly**, unlike a project's files: a key this Kubriko Creator doesn't know makes the file unreadable, since a copy of it would
  lose what the key says. A file that can't be read, broken or newer, is never written or deleted, and keeps its name taken. So it
  is no `JsonFileStore`, which sets such a file aside and knows of no other Kubriko Creator.
- **A Block's version is a hash of its content**, with the names it has in the library, without its origin and what is left at its default, so
  that two computers agree on it and a new field with a default changes none.
- Several Kubriko Creators may write at once: a change says which versions it was made for, checked and written under a lock file.
