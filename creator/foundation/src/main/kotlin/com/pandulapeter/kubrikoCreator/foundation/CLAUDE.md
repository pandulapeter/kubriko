<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# foundation

Files, the settings folder, typed texts, and small helpers without a project. Use these instead of writing your own:

- `writeTextAtomically` for every file Creator writes: a crash leaves the old content or the new, never half. A new file
  holding a token is readable by its owner only (`isPrivate`), as is Creator's own `mcp.json` even when an older version
  left it readable (`restrictToOwner`), and the watcher ignores the temporary files. Generated code is forced to the disk
  like every other file, since a file torn by a power loss fails `GeneratedFile.isUnchanged` and would be kept as
  changed by hand: about 4 ms a file on an SSD, paid for every file only when everything is generated at once. Only
  copies nobody reads after a restart (the checkpoints') go without (`isDurable`).
- `JsonFileStore` for every settings file: one it can't decode is set aside as `.bak` rather than replaced, and a change
  built from what the file holds goes through `update`, which reads it once.
- `ProcessFolders` for every folder of copies that lasts only while Creator runs: a Creator that crashed never deletes
  its own, so the next one does, keeping a folder noted as used by a process that still runs (`keepWhileRunning`).
- `LatestRequests` for background reads whose results may land out of order, and `ConflatedRefresh` for background work
  asked for more often than it needs to run.
- `NameMatching` for every search of names: it is IDE-like (`brk` finds `Brick`), and results rank by `NameMatch`'s
  order, so the sidebar's filter, quick open, the choice lists, and the mention suggestions never disagree about what
  matches.
- `DomainText` for every text both the user and the AI get: the AI reads its `english`, never a UI string. A new error
  or status is an entry of its owner's enum with its English, and a string in the app's `strings.xml` mapped in
  `ui/texts`. A sentence put together from several is a `Phrase` of them, never a string built where it is shown.
- `openInBrowser` and `openInSystemEditor` for everything the system opens, off the main thread: whatever keeps it from
  opening is an `IOException`, and Linux falls back to `xdg-open`. Only web and mail addresses go to the browser, since
  the system runs some of what others point at, and a symbolic link to a file of another kind isn't opened, since callers
  judge a file by its name.
- `@EditorMutation` marks every controller and store function that changes the project, so only a command can call it.
