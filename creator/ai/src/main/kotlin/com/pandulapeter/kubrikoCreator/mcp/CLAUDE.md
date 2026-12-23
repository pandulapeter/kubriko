<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# mcp

The MCP server that hands AI clients Creator's commands as tools, and its settings.

- **The MCP server** (`mcp/McpToolServer`) listens on `127.0.0.1` only; every request needs the token (a header, or
  `?token=` for clients that can't send one, compared in constant time), and the SDK's DNS rebinding protection limits
  hosts to localhost. Tool calls run `CommandExecutor.call` on the main dispatcher, so AI changes enter the same undo
  history; rejections and unexpected exceptions are `isError` results in plain words.
- It stays even though the panel's agents speak ACP: ACP has no way of its own to hand an agent custom tools, and
  outside clients (Claude Code in a terminal, Claude Desktop, Cursor) use it too. The panel starts it on demand,
  whatever the switch says.
- An outside client working in a folder that has nothing to do with the open project is refused (`ClientRoots`), since
  its own file tools would change one project and Creator's another. One that doesn't say where it works, or can't be
  asked in time, goes on, so the check never takes the tools away from a client that has no roots.
- Its `start_game` and `build` are refused while they would run what the panel's agent changed and the user hasn't
  allowed yet (`RunApprovals.reject`); a client working alone is never held up.
