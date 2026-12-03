<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :creator:ai

The MCP server (`mcp`) and the in-app assistant (`ai.assistant`), with the ACP SDK in its API, since the assistant's
state carries its model types. What holds for every agent, inside Creator or outside:

- **Keeping the project organized** is every agent's standing job, never a request of its own (the user's priority: no
  technical debt for the user to inherit): `McpToolServer.INSTRUCTIONS`, which outside clients hear too, tells them to
  put everything in folders named for its purpose once a group holds more than a handful, file new things there, split
  folders that grow, and tidy a cluttered group in the same plan. A new kind of thing with folders gets its move tool
  named there.
- **The writers' room** is a conversation with rules of its own (`AssistantSystemPrompt.WRITERS_ROOM`, after the
  project's context, so the other conversations' cached prefix stays the same), started with a prompt
  (`startWritersRoom`), not a wizard: the agent leads, and everything goes through the usual tools, Keep, and Undo.
- **Claude's names and sign-in:** Creator never offers a Claude.ai login of its own, routes requests through a user's
  plan, or touches Claude.ai credentials; Claude Code signs in by itself, through Anthropic's own flow, and runs
  unmodified from the registry's adapter. Creator may say in plain text that it runs Claude Code, but no feature carries
  Claude Code's or Anthropic's names or logos: the panel is "Assistant", and the agent "Claude Agent", as the registry
  names it.
- **Nothing of any agent ships with Creator:** the registry's distribution fetches it on first use. Bundling would mean
  redistributing a proprietary binary and preinstalling Claude Code, which its terms tie to the Commercial Terms.
- An agent a vendor publishes in the registry counts as meant for hosting, so vendors' terms don't gate it; names and
  icons follow each vendor's trademark rules.
- While AI features are off (`CreatorSettingsController.isAiEnabled`), the MCP server stays stopped and the assistant
  starts, fetches, and installs nothing (`AssistantHost` holds its check). Commands, undo, and the game notes stay.
- **Scope and limits:** a request too big or vague for one plan ("make a GTA clone") is scoped with the user's questions
  first, and one needing what Kubriko lacks (3D, networking, video) is said to be so plainly, with the closest thing it
  can do; the system prompt names those limits outright, so the agent never fakes them.
