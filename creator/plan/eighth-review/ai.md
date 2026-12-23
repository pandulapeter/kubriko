<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Eighth sweep: `ai` (creator/ai, ui/assistant, ui/mcp)

Reviewed by reading only (no Gradle, no window, no test run). "verified" means traced through the code and, where named, the SDK's or the Claude adapter's source; none was reproduced in a running Creator.
Path prefixes, all under `creator/`:
- `AI/` = `ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/ai/assistant/`
- `MCP/` = `ai/src/main/kotlin/com/pandulapeter/kubrikoCreator/mcp/`
- `UI/` = `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/assistant/`
- `CMD/` = `commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/`

### AI-1 An agent that exits while a conversation is being created or loaded leaves it on "Starting" forever
severity: high · kind: bug · effort: S · verified
where: `AI/AssistantChat.kt:437` `} catch (exception: CancellationException) { throw exception }`; `AI/AcpAgent.kt:176` (`newSession`, nothing caught) and `:209` `if (exception is CancellationException) throw exception`
scenario: `initialize` succeeds, then the process dies during `session/new` or `session/load` (adapter crash, out of memory, killed). The ACP SDK fails pending requests with its own `CancellationException("Protocol closed")`; `AcpAgent.kt:349` already says so and handles it for `initialize` only. In `connect()` it is rethrown, so the launch ends silently and `_state` stays `Starting`. The panel spins with no message. There is no way out in the panel: `retry()` needs `Failed`, `newChat()` selects the same empty chat (`AssistantController.kt:203`), "+" is disabled while the chat is empty (`UI/AssistantHeaderActions.kt:68`), and delete is hidden. Only switching the agent or account, or reopening the project helps.
fix: in `AcpAgent.newConversation`/`resumeConversation`, turn a `CancellationException` received while the caller's own context is active into `AgentStartException`, as `initialize` does; keep a second guard in `connect()` (`if (!currentCoroutineContext().isActive) throw exception`, else `Failed`), as `prompt()` has at :225. Test: a `FakeAgent` option that exits in `createSession`, and one in `loadSession`; the chat becomes `Failed`, and `retry()` makes it `Ready`.

### AI-2 A new, still empty conversation is declared lost when its agent restarts, with no way out in the panel
severity: high · kind: bug · effort: S-M · verified (code and adapter source; not reproduced)
where: `AI/AcpAgent.kt:380-395` (`reload` uses `loadSession` for every conversation, else `markLost()`); `AI/AssistantChat.kt:468`; `AI/AssistantChat.kt:168` `if (_state.value is ChatState.Failed && conversation == null) connect()`; `UI/AssistantPanel.kt:256` `onTryAgain.takeIf { failed.reason != FailureReason.CONVERSATION_LOST }`
scenario: Creator opens an empty conversation with the project, so this state is common. The agent process dies while it is idle. The restart asks for `session/load` of a session never prompted, which has no stored transcript: the Claude adapter's own comment says a live session may never have been prompted and so have nothing to resume, and it answers "session not found". Agents without `loadSession` always end here. The user sees "restarted and couldn't continue this conversation. Start a new one", but there is no Try again, "+" is disabled because the chat is empty, and delete is hidden.
fix: in `reload`, open a never-prompted conversation again with `session/new` under its new id (it has nothing to lose). As a safety net, let a lost chat that `isEmpty` be retried (clear `conversation`), and don't let `newChat()` reuse a lost one. Test: `supportsLoading = false`, crash with a never-prompted chat, then `Ready` again and a prompt is answered.

### AI-3 A hung `session/new` or `session/load` blocks every conversation, and can keep the assistant dead until Creator restarts
severity: medium · kind: bug · effort: M · code verified, trigger plausible
where: `AI/AcpAgent.kt:170, 200, 227, 235, 397` (all under `lifecycle.withLock`), `:176`, `:207`, `:388` (no timeout; only `initialize` has one); `AI/AssistantHost.kt:92-98` (`previous?.join()`)
scenario: the agent accepts the request and never answers (a network stall, or an MCP server it waits for). The lock is held, so every other conversation's prompt waits in `sessionOf`, no new one starts, and `close(conversation)` waits for the lock too. A hang in `newConversation`/`resumeConversation` ends when that chat is cancelled, but one in `reload` started by `onExit` runs in the agent's own scope and nothing cancels it. Closing the project then waits in `close`, and since host steps run in sequence, every later step waits as well. Milder and certain: loading one long history blocks the prompts of all other conversations meanwhile.
fix: a timeout around each new/load (a failed one is retryable, see AI-7), sessions created outside the lock with only the registration inside it, and a bounded lock wait in `close`. Test: a `FakeAgent` whose `loadSession` never returns after a restart; another conversation still answers, and closing the project finishes.

### AI-4 Stop does nothing while the agent reconnects, and the prompt is sent anyway
severity: medium · kind: bug · effort: S · verified
where: `AI/AssistantChat.kt:357-370` (`scope.launch { conversation.cancel() }`), `:251` (`conversation.prompt`), `AI/AcpAgent.kt:227-232`
scenario: the agent has died and the user sends a message; `prompt` waits in `sessionOf` while the process starts again and reloads (seconds with npx). The context is already gathered, so Stop only cancels the old, dead session. `isStopRequested` is read before the turn begins and not after `sessionOf`, so once connected the stopped prompt runs and may change the project.
fix: check for a requested stop between `sessionOf` and the SDK's `prompt`, ending the turn as `CANCELLED`; better, cancel the turn's job while it still waits for a session. Test: a slow restart, `send`, `stop`; the fake agent receives no prompt.

### AI-5 Leaving a project, quitting, or switching agents mid-turn does not save that turn
severity: medium · kind: bug · effort: S · verified
where: `AI/AssistantChat.kt:399-407` (`stopTurnOf`, then `scope.coroutineContext.job.cancelAndJoin()`), `:225` `if (!currentCoroutineContext().isActive) throw exception` (skips `saveTurn`); `src/main/kotlin/com/pandulapeter/kubrikoCreator/LeavingGuard.kt:75-78`
scenario: the assistant works on its first turn, the user closes the project and confirms. `stopTurnOf` only waits for the cancel notification to be sent, not for the turn to end; the scope is then cancelled and `saveTurn` never runs. A first-turn conversation is missing from the list next time, although the agent itself kept it; a later turn loses its searchable text and summary. The package's notes say turns are saved when they end, stopped ones included.
fix: in `close()`, after asking to stop, wait for the turn's job within `TURN_STOP_TIMEOUT_IN_MILLISECONDS`, then cancel; if it had to be cancelled, call `saveTurn` under `NonCancellable`. On quit, wait for this (bounded) before closing the host. Test: `setProject(null)` during a first turn; a new controller lists the conversation.

### AI-6 A turn that ends in an error is never saved
severity: medium · kind: bug · effort: S · verified
where: `AI/AssistantChat.kt:231-237` (no `saveTurn`, unlike :223 and :227)
scenario: the agent works for ten minutes on a new conversation, then hits a usage limit or an API error (`PROMPT_FAILED`). The project was changed, but the conversation is not in the saved list after a restart, just when the user would want to go on once the limit resets.
fix: call `saveTurn` in both branches when the turn showed any agent message or tool call (not for a bare sign-in refusal). Test: a `FakeAgent` that streams a message and then throws; the conversation is listed by a new controller.

### AI-7 Any error while continuing a saved conversation is reported as "lost", and removes it from the list
severity: medium · kind: bug · effort: S · verified
where: `AI/AcpAgent.kt:208-211` `throw ConversationLostException()` (cause dropped); `AI/AssistantChats.kt:81-83` (`onResumed` removes it from `saved`)
scenario: the user picks yesterday's conversation while signed out or offline. The adapter answers `session/load` with `authRequired` or a passing error. The panel says it can't be continued and to start a new one, with no sign-in and no Try again, and the entry is gone from the menu until the project is reopened. The conversation is intact.
fix: only "session not found" and a missing `loadSession` capability mean lost. Rethrow the rest with their cause, so `connect()` shows a retryable failure or the sign-in offer, and call `refreshSaved` when a resumed chat fails. Test: `loadSession` failing once with `authRequired`; not `CONVERSATION_LOST`, and `retry()` works.

### AI-8 Deleting a continued conversation that hasn't finished loading doesn't delete it
severity: medium · kind: bug · effort: S · verified
where: `AI/AssistantChats.kt:73` `val id = chat.conversationId.value ?: return@launch`; `AI/AssistantChat.kt:461` (the id is only set after a successful start)
scenario: the user continues a saved conversation, it is still loading or failed, and they delete it. The dialog says "It can't be continued afterwards", but `store.remove` never runs, and it is back at the next project open.
fix: give `AssistantChat` the saved id when it is created by `resume`. That also lets opening it twice find the chat already loading. Test: delete a resumed chat whose load failed; the store no longer has it.

### AI-9 A startup file that leaves a background process running hangs every command lookup
severity: medium · kind: bug · effort: S · verified (pipe behavior reproduced outside Creator)
where: `MCP/clients/ShellProcessRunner.kt:65-67` `if (process.waitFor(timeoutInSeconds, TimeUnit.SECONDS)) { reader.join()`
scenario: commands run through `shell -l -i -c`. If `.zshrc` starts something in the background that keeps stdout (`some-agent &`), the shell exits but the pipe stays open, so `reader.join()` waits for as long as that process lives. I checked this with `/bin/sh -c "sleep 4 & echo /usr/bin/npx"`: the shell exited after 0.01 s and end of file came after 4 s. `locate("npx")`, `exists`, and `aliases()` all go through here, so the assistant stays starting and AI connections stay checking. The reader thread isn't a daemon either. Separately, a timed-out `locate` looks the same as a missing Node, so a slow shell is told to install Node.
fix: do as `SystemSecretStore.run` does: a daemon reader, a timed join, then use what was read; on timeout also end the descendants; tell "timed out" from "not found". Test in `ShellProcessRunnerTest`: `sleep 60 & echo x` returns `x` within a few seconds.

### AI-10 A long command in a permission request can push Allow and Reject out of the panel
severity: medium · kind: ux · effort: S · verified by reading (layout not rendered)
where: `UI/PermissionCard.kt:46-50` (the title in an unbounded `Text`); only the diffs are bounded (`:79` `heightIn(max = 240.dp).verticalScroll`). The card sits outside the scrolling transcript
scenario: the Claude adapter deliberately sends a Bash command as the title in full (`permissions/presentation.js`: "length limits can hide the command"). A 60-line heredoc in a side panel fills its height; the buttons and the composer are cut off and the card doesn't scroll, so the user can't answer or read the end of what they are asked to allow. A command inside a sentence, in proportional type, is also hard to judge.
fix: show a short sentence naming the kind of request, then the command in a monospace, selectable block with a bounded height and its own scroll; buttons always below it. Test in `PermissionCardTest`: a 200-line title in a 300 x 500 dp panel, and every answer is displayed and clickable.

### AI-11 An agent can change a project's build plugins unasked and then run them with `build`
severity: medium · kind: bug (security) · effort: S-M · verified
where: `AI/UndoableEdits.kt:53-59` `val buildFolders = setOf("gradle", "buildsrc")`; `CMD/project/Build.kt:20` (`runsProjectCode` not overridden, so false; `StartGame` is the only command that sets it)
scenario: a project keeps its convention plugins in an included build elsewhere, commonly `build-logic/` at the root. `build-logic/src/main/kotlin/X.kt` matches neither the folders nor the suffixes, so the edit is allowed without a question. The agent then calls `build`, which needs no approval, and Gradle compiles and runs that plugin with the user's rights. Build scripts are asked about precisely to prevent this.
fix: treat every included build's folder as a build file: read them from `settings.gradle(.kts)` and `includeBuild`, or more simply treat any folder below the root that holds its own settings file as one. As defense in depth, make `build` ask when a build file changed since the last approval. Test in `UndoableEditsTest`: an edit under an included `build-logic` is not covered.

### AI-12 Allowing a run also allows what changed while the question was open
severity: low · kind: bug (security) · effort: S-M · verified
where: `CMD/RunApprovals.kt:92` (`val now = checkpoint()` before asking), `:104` (waits), `:111-112` (returns true without looking again); `CMD/CommandExecutor.kt:387`
scenario: "3 files changed, run?" is on screen while a second conversation keeps editing. The user presses Run minutes later and the game is built from the files as they are then, including changes the card never counted. Later runs do ask again, since the approved baseline is the earlier checkpoint.
fix: after the answer, compare the files with `now`; if agents changed more, ask again with the new count. Test: change a file as an agent while `approve` is suspended, answer yes, and expect a second request.

### AI-13 The conversation menu recomposes on every streamed chunk
severity: low · kind: performance · effort: S · verified
where: `UI/ConversationMenu.kt:126` `private fun AssistantChat.title() = transcript.collectAsState().value.title`
scenario: this value-returning Composable collects the whole transcript of every open chat, so each streamed update (up to once a frame, while any conversation answers) recomposes the menu and rebuilds and sorts its choices, for a title that is set once. The panel itself limits transcript updates to one per 50 ms. The cost per frame is small but grows with open conversations.
fix: `title: StateFlow<String?>` on `AssistantChat`, or `transcript.map { it.title }.distinctUntilChanged()` remembered per chat. Test: count compositions of the menu while a fake chat streams 100 chunks.

### AI-14 A stalled agent or Node download can't be cancelled, and holds up closing the project
severity: low · kind: bug · effort: S · plausible
where: `AI/BinaryAgentInstaller.kt:165-170` (`HttpDownloads.get`, then a blocking `input.read`)
scenario: Wi-Fi drops mid-download and the read never returns. Cancelling a coroutine doesn't interrupt a blocking read under `withContext(ioDispatcher)`, `chat.close()` joins it, and the host's queued steps wait. The panel has no Cancel for it. I did not check what the JDK client does on every kind of lost connection, hence plausible.
fix: `runInterruptible`, a stall timeout that fails with a retryable error, and a Cancel button in `AssistantStarting`. Test: a local server that sends half a file and stops; cancelling returns promptly, and the partial file is removed.

### AI-15 A question of a conversation that is gone may keep the AI toggle asking for attention
severity: low · kind: bug · effort: S · plausible
where: `CMD/UserQuestions.kt:63-76` (removed only when answered or when the caller is cancelled); `src/main/kotlin/com/pandulapeter/kubrikoCreator/ui/AssistantAttention.kt:62` `pending.isNotEmpty()`; `AI/OpenProjectAccess.kt:121` (`forgetConversation` leaves questions and run requests alone)
scenario: the agent dies, or its conversation is deleted, while `ask_user` waits. The MCP SDK cancels the handler when the client sends `notifications/cancelled`; from its source I found no cancellation for an SSE-mode POST whose client just disappears. The question then stays pending with no conversation to show it in, and the toggle says an answer is needed.
fix: end a conversation's pending questions and run requests in `forgetConversation`, and when its agent process exits. Test: `forgetConversation` during `ask` leaves `pending` empty.

## Checked and found solid
- MCP server: bound to 127.0.0.1, constant-time token check, a 256-bit token per conversation, the SDK's Host (DNS rebinding) and Origin checks on, 4 MiB request limit, restarts serialized in `McpController`.
- Files: `mcp.json`, conversation texts, and client configurations are private and written atomically; `JsonFileStore` sets a broken file aside rather than overwriting it; settings saves are serialized.
- Streaming: the transcript shown is throttled to 50 ms, Markdown is parsed incrementally, list keys and content types are stable, and kept text is bounded per message and per conversation. Nothing found that breaks at 2,000 messages.
- Agent process: restart limit, `initialize` timeout, exit during start, close during start, bounded error log; `stop()` on a dead connection doesn't crash.
- Permissions: order and cancellation of requests, matching of Creator's own tools, links that lead out of the project, hidden files, read-only projects.
- Scene editor and web player reloads do respect `RunGate`, so agent changes aren't loaded there unasked.
- Installer: zip-slip check, checksum, marker file; secrets passed through stdin.
- Turn checkpoints are bounded (20) and released.
- Deliberate and documented, so not reported: 20 conversations kept per project.
