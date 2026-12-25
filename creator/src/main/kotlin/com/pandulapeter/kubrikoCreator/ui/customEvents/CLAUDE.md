<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/customEvents

The project's custom Events, shown in the center as a selection of their own (`WorkspaceSelection.CustomEvents`).

- The one shown is the one chosen or else the first by name, and a rename keeps the one shown
  (`selected`, or `steady` when none was chosen): a new name sorting first must not change what the details show. Only a chosen one opens the folders it is in,
  so that a folder left closed stays closed over the first by name.
- The list is the sidebar's tree for one group (`FolderGroupList`), so what the sidebar learns, the list knows. Its open folders
  are kept in a file of their own, since the sidebar forgets every key it doesn't show.
