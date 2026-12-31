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
  lines are left alone). `RenamingFollowsReferencesTest` holds them to what `ProjectReferences` finds (every
  `RelationKind`), so a rename can't miss what a delete sees.
- **Usages, deletes, and the missing-name check read one list of names** (`ProjectRelations.names`, from core's
  traversal), so a new place that names something reaches them all: `RelationOfName.kt` says what each role means, and
  whether deleting drops or empties it, and `KotlinUsages.kt` is the one place finding names in Kotlin Blocks and UI.
- **Deletes clean up what refers to them** (`deleteWithUsages`), as one undo step that brings it all back byte for byte
  (`ReplaceTypes`, `ReplaceScenes`): a type's Actors leave every Scene, and the Blocks and Events that only mean
  something with it go (an if Block with its section, unless its condition is an or that still means something without
  it, which drops only that part). A value reading a deleted Property becomes its starting value (`VALUE_TO_FIXED`), a
  deleted sprite's types are drawn as their shapes, a deleted music leaves the Scenes playing it, each page showing a
  deleted sprite gets a copy next to it (`KeepPageImages`), and placeholders and the pages' mentions become text
  (`UnlinkMentions`). Kotlin is left alone and listed instead.
- A Timer exists only while its Events and Blocks name it, so that cleanup alone deletes it, across every type sharing
  it (`timerSharersOf`, one subject whichever of them it is asked through).
- The AI's result (`Applied.details`) and the confirmation every delete from the UI waits for
  (`WorkspaceUiState.dispatch`) both read `ProjectReferences` too, so neither sees less than the delete does.
- What still dangles after a change outside Creator (a file deleted in a terminal, a git checkout) shows where it is: on
  the Block's card (`isMissingChoice`), in the health checks (`MissingReferenceChecks`), and once in the console
  (`MissingReferencesReport`, only for what starts dangling within seconds of a change outside Creator, so neither the
  types loading at opening nor a placeholder typed halfway is reported as deleted). Undoing a creation deletes only the
  thing (`keepsUsages`), leaving what referred to it before as it was.

## What the AI reads

- **Context:** every conversation starts with the fixed system prompt, then the project digest and the game's notes, so
  the cached prefix stays the same. Before each prompt the conversation hears what anyone else changed since its last
  one (`ChangesSummary`).
- **Tools are only for what files can't do** (`commands/CLAUDE.md`), and the system prompt only says how to work: both are
  paid for by every conversation.
- **The guide** (`FileGuide`) describes the files in `.kubriko/` from the same `@Description`s as the tools' schemas, so
  those name no tool.
- **Guards:** `TokenBudgetTest` keeps the tool list, the tools loaded from the start, the digest, and the page index under
  budgets set just above what they cost.

## Reading the project

- What works something out from the project takes a `ProjectModel`, read once from `CommandContext.model` before the first
  suspension, so a change made while the Scenes or files are read can't mix two moments (`ProjectInPiecesTest` lists who may
  still take its parts, and refuses a read of their flows here and in the validators the rules call). What a change would leave is a model too (`InheritanceAfterDeleting.projectAfter`).

## Health checks

- The unreached-Scene check leaves out the Scene the game starts with when its settings name one that exists, and says
  so; without one, the editors leave the check's findings to the map, since one of those Scenes is the first.
- Where the beats of a storyline lead is worked out in one place, `StorylineWays`, which the check of unreached beats and the
  Story overview's map both read.
- The project's Markdown is read once per change to a page or document (`screenplayTexts`, keyed by their revisions,
  which every write Creator makes among the pages raises, images included), while what the pages link to is looked at
  afresh every time.
- What a platform doesn't play of a sound or music (`SoundChecks`) is read from the files on disk, since `add_resource` tells it only of what
  it adds itself.
