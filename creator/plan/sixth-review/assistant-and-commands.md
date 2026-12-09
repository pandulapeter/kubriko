<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sixth review: the assistant, the MCP server, and commands

Findings to turn into plans (`README.md` → Order, step 3). Unverified, as found at `d987efa4c`.

- **A1** HIGH C: agent can run self-written code unprompted: ClaudeAgentOptions.kt:21 allowedTools = whole server "mcp__kubriko-creator" (incl. start_game/build/play), UndoableEdits.kt:30-60 auto-allows Kotlin edits, PermissionHandler allowingCreatorTools allows OTHER/null kinds; project text goes into system prompt (ConversationStart, _meta.systemPrompt.append). Breaks ai/assistant/CLAUDE.md rule. Also add_resource.file / add_page_image.file read any file unprompted. Fix: per-tool allowedTools excluding tools that run/build (ToolDefinition.runsProjectCode flag honoured by allowingCreatorTools), or ask once per turn before a run when Kotlin/build/resource files changed since last approved run. DECISION-ish.
- **A5** MED C: Assistant.kt:97-98 resumed conversation loses digest/last-conversation note (systemPrompt(null)), seenRevision starts at current.
- **A7** MED-LOW C: AcpAgent.kt:253-326 connect, :395-403 close: agent hung in initialize can't be stopped, no timeout.
- **A10** LOW-MED C: outside MCP clients act on whichever project is open (McpToolServer.runTool); compare roots / name open project.
- **A11** LOW ? C: server name clash kubriko-creator between ConversationToolServer and user-scope `claude mcp add` (mcp/clients/AiClient.kt); precedence unverified.
- **A12** LOW-MED C: AssistantTurns.kt:68-79 begin does full checkpoint + projectMistakes under changes mutex; three walks, two health checks per turn.
- **C1** HIGH C: undoing an AI turn reverts/resurrects the user's own multi-file changes made during the turn. AssistantTurns.kt:141-143,:207 filesOthersChanged, TurnFiles.kt:14-33, CommandExecutor.kt:179, ChangeLog.kt:43 (one target per ChangeRecord; CAPACITY=200 drops oldest). Record files each change actually wrote (ownWrites generation snapshot before/after in applyChange/stepHistory), stored on ChangeRecord or per-turn set. Test only TurnUndoTest.whatTheUserChangedMeanwhileStays (single target).
- **C3** MED C: undo history capped by count (CommandExecutor.kt:444,450 HISTORY_SIZE=200) not bytes; sprite PNG per stroke (SpriteImageEdits), ReplaceFiles, ReplaceScenes, ReplaceTypes, SetSceneValues. Byte budget or on-disk content store.
- **C4** MED C (plan 01 "Undo that can't be wrong"): EditProperty.kt:121 rename onto leftover Scene value destroys it (core StateValueRenaming.kt:17); inverse should be ReplaceTypes(previous)+replaced Scene states; same for RenameTimer, RenameActorType.
- **C9** LOW S(first)/C: DiscardChanges.kt:37,:45 empty path list accepted and wipes history; any discard wipes all history. Reject empty (CHANGES_EMPTY); better drop only intersecting entries.
- **C12** LOW C: ReplaceTypes.kt:37 put per definition: O(k n log n), k*4 emissions; BlockTypes.putAll.

Narrowed by what already landed:

- C9: an empty list is refused; left is that any discard clears the whole undo history rather than only the entries
  that touch the discarded files.
- New, from the fix of C14 (`3a5ad25a7`): an assistant turn is forgotten when it is kept, undone, or its conversation
  ends, so a long conversation in which nothing is kept or undone still holds every turn's checkpoints. Belongs with
  A12 and I5 (`generated-code-and-store.md`).
