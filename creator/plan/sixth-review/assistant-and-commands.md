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

Plans verified against `main` after `6cf9e992e`. Paths are under `creator/`; `commands/…` means
`commands/src/main/kotlin/com/pandulapeter/kubrikoCreator/commands/…`, and the same for the other modules. A16
is what is left.

## A16: A message streaming in costs what it adds, not the whole conversation, for every chunk

**Challenged:** amended — narrowed to the copies in `AssistantTranscript.kt`: the UI reads a throttled transcript, so
its passes run once per period, not per chunk, and `AssistantTranscript` is a public data class whose
`copy(items = …)` would let a structure carried beside `items` disagree with them.
**Kind:** performance  ·  **Severity:** low
**Files:** `ai/…/ai/assistant/AssistantTranscript.kt`, `ai/src/test/…/ai/assistant/AssistantTranscriptTest.kt`

### Problem
Every chunk an agent streams makes a new `AssistantTranscript` in `AssistantChat`'s `_transcript.update`:

```kotlin
private fun List<TranscriptItem>.appending(text: String, textOf: (TranscriptItem) -> String?, create: (String) -> TranscriptItem): List<TranscriptItem> {
    val previous = lastOrNull()?.let(textOf) ?: return this + create(text)
    return dropLast(1) + create(previous + text)
}
```

`dropLast(1) + …` copies the item list twice and `previous + text` the whole message so far, so a long answer in a
long conversation costs the conversation's length for each of its hundreds of chunks. A tool call's progress does the
same through `withToolCall` (`items.map { … }`), after `toolCall(id)` has scanned the list for it (twice for a
`ToolCallUpdate`: once in `withUpdate`, once in `withToolCall`).

The UI's own passes over the list (`TranscriptStructure.kt`: `transcriptKeysOf`, `toolCallsOf`, and `shownItemsOf`)
are not part of this: the panel reads a throttled transcript (`throttled(TRANSCRIPT_PERIOD)` in `AssistantPanel`), so
they run once per period, however many chunks arrived.

Not measured: no profile shows this on a real conversation, and the copies are of references.

### Fix
The local part only, in `AssistantTranscript.kt`: `appending` copies the list once (`ArrayList(this)` with its last
item replaced), and `withToolCall` takes the previous call its caller already looked up, so a `ToolCallUpdate` scans
the list once. The growing text stays a `String` per item (a rope would reach every reader of `text`).

Carrying the structure in the transcript (its tool calls, an index of them, and a revision that a growing text keeps)
waits for a benchmark (`src/test/…/benchmark`) that shows a long conversation's chunks costing a frame.
`AssistantTranscript` is a public data class built from `items` alone in tests and changed through
`copy(items = …)` in many places, any of which would let such fields disagree with `items`, so that design would first
make it a plain class; and the transcript's list derives from the items it shows, not from `items`, so a revision of
`items` would be keyed together with whether the turns' reviews are shown.

### Tests
`AssistantTranscriptTest` passes unchanged: `streamedChunksJoinUntilSomethingElseComesBetween` covers `appending`, and
`toolCallUpdatesChangeOnlyWhatTheyName` a call that keeps its title and kind.

## Dropped after verification

None. Narrowed: `RenameTimer` and `RenameActorType` are left to the roadmap's matrix test.
