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
- **Starting:** an agent that has worked before (it holds a saved conversation about any project, so not one whose
  conversations were all forgotten) opens a conversation as soon as a project opens, shown or not, so what needs one
  (writing descriptions) works from the start. Any other waits for the panel, since starting it may download it or ask
  to sign in, and so does a configuration chosen in Creator settings (`isPanelShown = false`), which may not be signed
  in.
- **Agents:** Claude Agent is the one fully supported agent (`RegistryAgent.isTested`); every other runs on generic
  fallbacks from its `initialize` answer (`AgentProfile.fallback`), with as little per-agent code as possible, and is
  shown as untested. It hears the system prompt ahead of its first prompt, unless it advertises appending it
  (`AntigravityMeta`).
- **Agents work on the project's files** in its folder, with their own tools. What a turn's Undo puts back needs no
  question (`UndoableEdits`); commands, moves, build files (`BuildFiles`), hidden files, and anything outside the project are the
  user's to allow. Creator's own tools are allowed without asking when their kind edits, deletes, and moves nothing
  (`PermissionHandler.allowingCreatorTools`), recognized however the agent names them (`CreatorToolName`); agents report
  them as kind `other`, and Claude Agent allows them all (`ClaudeAgentOptions`), so running the game is gated by Creator
  itself (`commands/RunApprovals`), whatever the agent's permission mode. What it asks
  at once is asked one request at a time, in order (`PermissionRequests`), and Stop cancels them all. The user is shown
  what the call hands to its tool too (`PermissionRequest.input`): another MCP server's tool says it nowhere else.
- An agent without HTTP MCP reaches them through `mcp-remote`, pinned to one exact version (`McpToolServer.MCP_REMOTE`),
  since it runs with the conversation's token.
- **Each conversation has a tool address and token of its own**, which closing it turns off; they end when the project
  closes or changes, since their tools work on whatever project is open. Ending them, replacing the agent, and listing
  the saved ones run as one sequence, which a conversation opened meanwhile waits for, so it starts on the agent chosen
  last.
- The conversation's server and the one AI connections registers with the user's own clients share a name
  (`McpToolServer.SERVER_NAME`). In Claude Agent the conversation's wins: the adapter hands it to Claude Code through
  `--mcp-config`, which its documentation ranks above managed servers and those above the user's, whole entry by name.
  Which one Codex keeps is unsettled: were it the user's, the calls would carry no `AiStepOrigin`, so the turn's Undo
  would miss them.
- **Waiting:** Claude Code gives up on a tool call after a minute, so Claude Agent starts with `MCP_TOOL_TIMEOUT` set to
  a day, under the variables of the user's own configuration.
- **Work after a turn** is in no turn's Undo, so Claude Agent starts with `CLAUDE_CODE_DISABLE_BACKGROUND_TASKS`. Any
  other agent's tool calls between turns still show, and close the gate on running until each ended, whatever kind it
  says it is (`OpenProjectAccess.noteLateWork`), which it has once the agent's process did, or once a whole turn passed
  without a word of it (`AgentWork.onTurnLeft`): agents forget to end calls, and one that does go on closes the gate
  again with its next word, and has its changes compared when it ends.
- **Signing in never passes through Creator:** the agent signs in by itself, a terminal method runs in its environment
  so it signs in to the same configuration, and the API key lives in the system's secret store, passed to the secret
  tool on standard input (never its arguments) and to the agent only as `ANTHROPIC_API_KEY`. Claude Agent reports a new
  identity only at the next prompt, so after a terminal sign-in `needsSignIn` stays false until it reports something
  new. Signing in again sends a refused prompt again, or, once the turn had done something, asks the agent to go on.
- The system's terminal (`SystemTerminalLauncher`) is offered on every terminal sign-in, first when the output says a
  device was needed. Its script, readable only by the user, deletes itself before anything else, since it holds the
  agent's variables; the sign-in it replaces keeps running until the terminal opened.
- **Sessions:** one conversation's trouble never holds up another, so the lock on the agent's process is never held while
  a conversation is opened (`AgentConversation.sessionOn`); each is opened again by itself after a restart, and a prompt
  waits only for its own. One never prompted is started anew under another ID, since agents keep nothing of it. Only an
  agent that says it doesn't have a conversation, or can't load any, loses it; every other failure (offline, signed out,
  no answer in time) is one the user can try again. The SDK fails a request with a `CancellationException` of its own when
  the process ends, so one is the caller's only while the caller is cancelled (`ensureActive`, `runIgnoringFailure`).
  A load given up on is let end before the conversation is loaded again (`AgentConnection.load`), so that two replays
  never mix.
- **Processes:** one that ends unasked is started again with its conversations; one that exits soon after starting
  several times in a row is `Failed` until used again. One that doesn't answer `initialize` for minutes is stopped
  and `Failed`: the wait is that long since `npx` and `uvx` download agents before they can answer. Ending them all
  restarts an agent that can't close conversations, so their IDs can be loaded later.
- **A Stop is repeated until the turn ends** (`AgentConversation.cancel`), since an agent drops one that overtakes its prompt.
- **A turn is kept however it ends** (`onTurnEnded`), so its conversation can be continued: stopped, failed once the agent
  had worked, or cut short by leaving the project or quitting, both of which wait a moment for the turn to stop. One of
  which the agent holds nothing isn't kept.
- A deleted conversation is removed from the saved ones only once it ended, since a turn ending meanwhile would save it
  again.
- **Saved conversations** belong to the project's canonical folder (`SavedConversationStore.folderOf`), which agents get
  as their working directory too, since they may keep sessions by it. A project's are forgotten by when it was used,
  never because its folder is missing: its drive may be unplugged.
- **Searching** covers every agent's conversations, since a project's belong to it, through the text kept at each turn's
  end (`ConversationTextStore`). A match is found again by its kept text (`KeptMessage.isKeptAs`) and how many later
  messages were kept alike, counted from the end, since kept messages leave out a long conversation's oldest.
- An agent announces its slash commands before anything collects `updates`, so `AgentConversation.availableCommands`
  keeps the first announcement.
- Downloads are checked against the published SHA-256 where there is one, and refuse archive entries outside their
  folder.
- **The project's folder rules** (`context/FolderRules`): Claude Agent reads each `CLAUDE.md` on its way by itself, and no other agent
  any. An agent hears where those it doesn't read are when its conversation starts, and once a turn changed a file, which of that
  file's no tool call of its read, together with the turn's mistakes. They are named rather than sent, since a project's can be longer than the change.
- When a turn ends as the agent meant it to, the mistakes it left in the project's files go back to the agent once, as
  part of the turn, so one Undo covers the fixes too.
- Undo after a turn (`TurnReview`) puts the files it changed back, however the agent changed them (`AssistantTurns`),
  except those changed since or by someone else meanwhile. An older turn can be undone after newer ones: what they
  changed too is left, and offered again for once they are undone, the agent hears only of what was put back, and their
  own undo steps stay (`endRevision`). None is undone while the conversation's next turn runs, since its agent may be
  writing the same files. Conversations may work at once, so each turn notes the files its agent says it edits. A turn's
  checkpoints are forgotten once it is kept or wholly undone, or its conversation ends (once its undo is over, if one
  runs: `isBeingUndone`), and only a conversation's newest turns stay undoable (`AssistantTurns.UNDOABLE_TURNS`), so a
  long one in which nothing is kept or undone holds no more checkpoints than that.
  Who changed a file through Creator is known from who wrote it (`OwnWrites.writer`), so everything a user's change
  wrote stays however many files it touched; a file changed outside Creator during the turn (another editor) can't be
  told from the agent's own edit, so Undo puts it back too.
- **Plans** come from Creator's own `set_plan`, since Claude Code run through the SDK has no todo tool. One the last
  turn laid out and started none of is approved from its checklist, as the user's next message; the system prompt asks
  the agent to end its turn on a plan rather than ask with `ask_user`.
- A smaller model (`SmallerModel`) is offered there only by family words whose order is certain (Haiku, Sonnet, Opus;
  Flash, Pro), switching the conversation to it before the turn.
- A conversation's history doesn't hold the system prompt, which the agent's process gets again when it is continued, so
  continuing one hands over the project's digest as it is now.
- **Last time:** a new conversation hears what the previous one noted with `remember_for_next_time`, or else the start
  of its last answer. The note is written during the turn, since the next conversation starts as soon as the project
  opens, and saved when a turn ends, stopped ones too. Turns that note nothing keep it, marked as earlier
  (`isSummaryEarlier`), so the last answer is heard after it.
