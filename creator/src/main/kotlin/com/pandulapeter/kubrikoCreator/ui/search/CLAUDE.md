<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/search

The Search panel: find usages, and the search of the project's texts.

- Usages are the same `ProjectReferences` a delete reads (`find_usages` for the AI), read off the main thread under the
  change lock and again after every change, Creator's or one on disk (`WorkspaceController.outsideChanges`), still
  showing the last list meanwhile but never another subject's.
- The text search (`ProjectSearch`) is the one `search_project` reads too, so the user and the AI search alike.
