<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# context

What the AI and the editor know about the project: notations, the digest, what refers to what (`ProjectReferences`),
health checks, searches, and the evals' fixtures.

## Renames and deletes

- **Renames follow everywhere:** Blocks, collision Events, placeholders, texts, Actor type, sound, and music Properties
  (their starting values and those Scenes keep, which a deleted type's or file's stop naming), the Actors of every
  Scene, a Property's saved values, the screenplay's mentions and images, and Kotlin Blocks and Kotlin UI
  (`KotlinIdentifiers`, which knows no grammar, so a local variable of the same name is renamed too; leading import
  lines are left alone). Each kind follows its own rename code, and `RenamingFollowsReferencesTest` holds them to what
  `ProjectReferences` finds (every `RelationKind`), so a rename can't miss what a delete sees.
- **Deletes clean up what refers to them** (`deleteWithUsages`), as one undo step that brings it all back byte for byte
  (`ReplaceTypes`, `ReplaceScenes`): a type's Actors leave every Scene, and the Blocks and Events that only mean
  something with it go (an if Block with its section, unless its condition is an or that still means something without
  it, which drops only that part). A value reading a deleted Property becomes its starting value (`VALUE_TO_FIXED`), a
  deleted sprite's types are drawn as their shapes, a deleted music leaves the Scenes playing it, each page showing a
  deleted sprite gets a copy next to it (`KeepPageImages`), and placeholders and the pages' mentions become text
  (`UnlinkMentions`). Kotlin is left alone and listed instead.
- A Timer exists only while its Events and Blocks name it, so that cleanup alone deletes it, across every type sharing
  it (`timerSharersOf`, one subject whichever of them it is asked through).
- `check_change`, the AI's result (`Applied.details`), and the confirmation every delete from the UI waits for
  (`WorkspaceUiState.dispatch`) all read `ProjectReferences` too, so none sees less than the delete does.
- What still dangles after a change outside Creator (a file deleted in a terminal, a git checkout) shows where it is: on
  the Block's card (`isMissingChoice`), in the health checks (`MissingReferenceChecks`), and once in the console
  (`MissingReferencesReport`, only for what starts dangling within seconds of a change outside Creator, so neither the
  types loading at opening nor a placeholder typed halfway is reported as deleted). Undoing a creation deletes only the
  thing (`keepsUsages`), leaving what referred to it before as it was.

## What the AI reads

- **Context:** every conversation starts with the fixed system prompt, then the project digest and the game's notes, so
  the cached prefix stays the same. A conversation's reads remember what they returned (`ConversationReads`, forgotten
  with the conversation and when a turn is cancelled) and answer again with what changed (`ResultDelta`; `full: true`
  for the whole); outside clients always get it whole. Every delta tells the agent to read again with `full: true` when
  it no longer has the earlier result, since a subagent (Claude Agent's game explorer) reads through the same address
  and compaction drops old results. Before each prompt the conversation hears what anyone else changed since its last
  one (`ChangesSummary`).
- **Tools are only for what files can't do** (`CommandRegistry`'s `offered`), and the system prompt only says how to work:
  both are paid for by every conversation.
- **The guide** (`FileGuide`) describes the files in `.kubriko/` from the same `@Description`s as the tools' schemas, so
  those name no tool.
- **Guards:** `EvalSetTest` replays the calls a real agent made for realistic requests (recorded by `EvalSetLiveTest`,
  never written by hand, since what models really call is what breaks), each request checked by what the project became,
  so a tool change that would break them fails without tokens, and `TokenBudgetTest` keeps the tool list, the tools
  loaded from the start, the digest, and the big reads under budgets set just above what they cost.

## Health checks

- The unreached-Scene check leaves out the Scene the game starts with when its settings name one that exists, and says
  so; without one, the editors leave the check's findings to the map, since one of those Scenes is the first.
- The project's Markdown is read once per change to a page or document (`screenplayTexts`, keyed by their revisions,
  which every write Creator makes among the pages raises, images included), while what the pages link to is looked at
  afresh every time.
