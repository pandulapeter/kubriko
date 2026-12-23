<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/assistant

The assistant's panel. It reads an `AssistantPanelModel`, never the controller.

- The agent, account, configuration, and options are in the setup `Popover` of the header's chip. The chip
  names the agent and the choices, so the user knows who answers before asking, cut short with the rest in its tooltip;
  the popover grows to its widest row and wraps a label it still can't fit, since an account's email or a model's name is
  never cut off there.
- A question shows as a card under the call that asked it in its conversation (`questionsOf`; an outside client's at the
  top of the AI panel).
- An answer reaches only the request its card showed, never whichever is asked by then, and right after one, a click on
  another card is ignored (`AnswerGuard`): the next card appears under the pointer, and a double click would allow it
  unread.
- **Leaving a conversation:** once it holds something and its agent isn't working, the panel offers a new one above the
  composer (`NewConversationOffer`), stopping a turn that waits for an answer and answering its questions for the user
  (`UserQuestions.LEFT_UNANSWERED`, since an agent may not cancel the call that asked), as a follow-up question
  shouldn't hold the user in a conversation they are done with; the system prompt tells the agent to stop once a request
  is done rather than offer more. While the agent waits, the composer answers its newest question (`waitingQuestions`),
  and every other card keeps a field of its own, so there is always one field to type each answer in.
- **The first prompts** (`StarterPrompts`) only fill the composer, so nothing is sent by a click, and leave once the draft
  holds the user's own words, which a click would replace.
- **Undoing a turn** is offered in one place only: on the card of its changes, or on the review card after the answer while
  the settings show it. The turn's review is in the transcript either way, so both read its state, and both keep offering
  what a later change of the same files left undone.
- The panel lists open and saved conversations together, the one talked in last first (`AssistantChat.lastMessageAt`).
- The links agents write are paths from the project's root, absolute ones, or `file:` addresses, with either system's
  separators, and often a line after them (`agentFilesOf`), and are followed like a page's (`rememberTranscriptLinks`).
- A streamed message reaches the panel many times a second, so nothing there is derived from the whole transcript per
  chunk: the list's keys and what tool calls place (steps, questions) hand back their previous result while it holds
  (`TranscriptStructure.kt`).
