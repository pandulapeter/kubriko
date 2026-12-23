<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/project

Commands on the project as a whole: settings, targets, notes, searches, health checks, and the build.

- Renaming a Scene, or its folder, follows the first Scene; deleting the first Scene is refused, but undoing its
  creation isn't.
- Undoing a change to the settings puts the lines of `gradle.properties` back as they were (`RestoreProjectSettings`),
  since the user may have written a value Creator can't read, or none. What a change's undo puts back is read in the
  very write that makes it (`RestoreProjectSettings.change`), and how the file ended only while nothing was added there.
- `get_kubriko_api` hands the AI parts of the repository's root `CLAUDE.md`, found by their headings (`KubrikoApi`).
