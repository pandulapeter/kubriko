<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ai/assistant

Hosts Agent Client Protocol agents through the official Kotlin SDK. Tests run `FakeAgent` over in-process pipes.

- **State:** `AssistantController` is the panel's façade, and the panel reads only an `AssistantPanelModel`. What an
  agent offers (an API key, its tool's configurations) comes from the agent, not from the UI. Settings are saved off the
  main thread (`AssistantSettingsState`).
- **Accounts** (`AgentConfigurations`) are remembered per agent by the alias's name, never its variables, which may hold
  a secret. The variables given for signing in are kept per account (`accountOf`), so switching accounts never carries
  one's key into another.
- **Starting:** an agent that has worked before (it holds a saved conversation about any project) opens a conversation
  as soon as a project opens, shown or not, so what needs one (writing descriptions) works from the start. Any other
  waits for the panel, since starting it may download it or ask to sign in, and so does a configuration chosen in
  Creator settings (`isPanelShown = false`), which may not be signed in.
- **Agents:** Claude Agent is the one fully supported agent (`RegistryAgent.isTested`); every other runs on generic
  fallbacks from its `initialize` answer (`AgentProfile.fallback`), with as little per-agent code as possible, and is
  shown as untested. It hears the system prompt ahead of its first prompt, unless it advertises appending it
  (`AntigravityMeta`).
- **Creator's tools make every change:** the agent gets neither file system nor terminal access. Claude Agent has
  `Bash`, `Write`, `Edit`, and `NotebookEdit` disallowed, Google Antigravity its `edit_file`, `create_file`, and
  `run_command` (names checked in a real session: the ones its tool calls' titles show, not its model's), and every
  other agent is switched to its read-only mode where it offers one (`ReadOnlyMode`), again whenever a conversation is
  loaded; never to a plan mode, since Claude Code's refuses Creator's tools too.
- What an agent still asks to change itself goes to the user, with its diffs and a warning that Undo can't revert it
  (`PermissionRequest.isOutsideCreator`). One seen changing files without asking (`UnaskedChanges`) is remembered by its
  `AgentChoice.identity`, marked in the menu, and its conversations suggest version control.
- Each agent works in a folder of its own per project (`agents/workspaces`), since an agent may write files where it
  starts without asking. Creator's own tools are allowed without asking when their kind edits, deletes, moves, and runs
  nothing (`PermissionHandler.allowingCreatorTools`), recognized however the agent names them (`CreatorToolName`).
- An agent without HTTP MCP reaches them through `mcp-remote`, pinned to one exact version (`McpToolServer.MCP_REMOTE`),
  since it runs with the conversation's token.
- **Each conversation has a tool address and token of its own**, which closing it turns off; they end when the project
  closes or changes, since their tools work on whatever project is open. Ending them, replacing the agent, and listing
  the saved ones run as one sequence, which a conversation opened meanwhile waits for, so it starts on the agent chosen
  last.
- **Waiting:** Claude Code gives up on a tool call after a minute, so Claude Agent starts with `MCP_TOOL_TIMEOUT` set to
  a day, under the variables of the user's own configuration.
- **Signing in never passes through Creator:** the agent signs in by itself, a terminal method runs in its environment
  so it signs in to the same configuration, and the API key lives in the system's secret store, passed to the secret
  tool on standard input (never its arguments) and to the agent only as `ANTHROPIC_API_KEY`. Claude Agent reports a new
  identity only at the next prompt, so after a terminal sign-in `needsSignIn` stays false until it reports something
  new.
- The system's terminal (`SystemTerminalLauncher`) is offered on every terminal sign-in, first when the output says a
  device was needed. Its script, readable only by the user, deletes itself before anything else, since it holds the
  agent's variables; the sign-in it replaces keeps running until the terminal opened.
- **Processes:** one that ends unasked is started again with its conversations; one that exits soon after starting
  several times in a row is `Failed` until used again. Ending them all restarts an agent that can't close conversations,
  so their IDs can be loaded later.
- A deleted conversation is removed from the saved ones only once it ended, since a turn ending meanwhile would save it
  again.
- **Searching** covers every agent's conversations, since a project's belong to it, through the text kept at each turn's
  end (`ConversationTextStore`). A match is found again by its kept text (`KeptMessage.isKeptAs`) and how many later
  messages were kept alike, counted from the end, since kept messages leave out a long conversation's oldest.
- An agent announces its slash commands before anything collects `updates`, so `AgentConversation.availableCommands`
  keeps the first announcement.
- Downloads are checked against the published SHA-256 where there is one, and refuse archive entries outside their
  folder.
- Undo after a turn (`TurnReview`) puts the files it changed back, however the agent changed them (`AssistantTurns`),
  except those changed since or by someone else meanwhile.
- **Plans** come from Creator's own `set_plan`, since Claude Code run through the SDK has no todo tool. One the last
  turn laid out and started none of is approved from its checklist, as the user's next message; the system prompt asks
  the agent to end its turn on a plan rather than ask with `ask_user`.
- A smaller model (`SmallerModel`) is offered there only by family words whose order is certain (Haiku, Sonnet, Opus;
  Flash, Pro), switching the conversation to it before the turn.
- **Last time:** a new conversation hears what the previous one noted with `remember_for_next_time`, or else the start
  of its last answer. The note is written during the turn, since the next conversation starts as soon as the project
  opens, and saved when a turn ends, stopped ones too. Turns that note nothing keep it, marked as earlier
  (`isSummaryEarlier`), so the last answer is heard after it.
