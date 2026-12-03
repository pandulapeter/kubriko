<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# mcp/clients

One-click setup of outside AI clients.

- Commands run through the user's shell as an interactive login shell (`ShellProcessRunner`), since an app started from
  the Finder lacks its PATH and aliases such as `claude-personal`.
- A client counts as connected only when its output names the server, since a wrapper alias can succeed without doing
  anything. Editing a client's configuration file (`McpConfigFile`) changes only Creator's entry, keeps the rest as it
  was, and never writes a file that isn't valid JSON.
