<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# actors/store

Reads and writes the types' definitions in `.kubriko/`, and keeps their generated code in step.

- **What may disagree, and who brings it back together:**
  - The hashes and file maps (`KnownState`) describe what memory was built from, never merely what was read: they change
    when a read is taken (`onReadTaken`) or a file is written, and stay when a read is dropped.
  - Memory is ahead of the files by the queued writes, which the next batch writes.
  - The files are ahead of memory after a change made outside: a reload takes it, or a write keeps it in
    `.kubriko/local/overwritten` first. Reloads and batches never overlap (`writing`), and none takes an outside change
    in the middle of a command or a step of the history (`holdingReloads`), which would then write over it without keeping
    it. Undoing an assistant's turn holds none: it changes the files, not memory, and reads them all at its end.
  - After a refused write, memory is ahead for good: what was dropped is kept there too, and a reload takes the files.
  - A file that can't be opened says nothing: the read takes everything else, while memory and the hash go by what the
    store last knew of that file (never by memory, which a refused write may have left ahead); it is reported
    (`Unopened`) and read again after a while (`ReadRetries`).
- Whatever changes a part of `BlockTypes.model` does it within `BlockTypesController.changing`: the model follows once, when
  the whole change is made (a rename changes the types, the shared custom Blocks, and the custom Events), and no batch
  begins before that.
- **Block type files:** `BlockTypesController` writes changes in batches, 100 ms after the last, with one regeneration
  and build file sync per batch. A write that fails stays queued with everything after it, is retried with the next
  change or after 2, 10, then every 30 seconds, and is named in the console once; nothing is regenerated meanwhile. A
  type saved again keeps its first save's place, and a delete followed by a save of the same name becomes a replacing
  save (`isReplacing`, the same files as both) in the delete's place. A rename differing only in capital letters moves
  the type's files before its save (`PendingWrite.RenameCase`) rather than deleting the old name after it, since a disk
  ignoring case takes the two names for one file, and so does a custom Block's or custom Event's; any other rename
  deletes the old file after the new one is written, as a move to another folder does. One cut short between the two gets its
  name back, or loses the file it was moved from, when the project opens (`InterruptedCaseRenames`, `InterruptedMoves`). A conversion to code and a batch never overlap
  (`writing`), so no batch regenerates the class of a type converted meanwhile.
- Definition files are written through `DefinitionJson`, which keeps each Block on a line of its own, for short git diffs
  and for the AI to read.
- A definition file that can't be read, holds a type named other than the file or a name another file holds too
  (ignoring case), or has a Property whose name can't be one (`PropertyNaming`) is left out and reported by path;
  nothing is regenerated or synced until it is fixed, its name stays taken, and `BlockTypeStore` never writes over or
  deletes it. A write to one reads it again first, since it may be fixed by then; otherwise that subject's queued writes
  are dropped with those that belong to them, such as the types naming a renamed one (`LeftOutWrites`), their definitions
  kept and named in the console, and the files are read again (`UnreadableDefinitionException`).
- A definition file found neither as last read nor as last written before a write or a delete was changed outside within
  the second before the watcher looked: Creator's change wins, and what the file held is kept in
  `.kubriko/local/overwritten` and named in the console (`OverwrittenDefinitions`).
- `BlockTypeStore` writes only files whose code changed, never writes over a generated file changed by hand, and deletes
  the generated files of types that no longer exist unless they were changed by hand, even a type it deletes or renames
  itself; the console names both. The files every project has (`GeneratedNames.ALL`) are kept the same way when changed
  by hand, reported (`supportFilesChangedByHand`), and discarded like a type's (`PendingWrite.Overwrite` of the name).
- The watcher leaves generated code out, so a build first looks whether it is as the last regeneration left it
  (`regenerateIfReplaced`), since one file put back outside (`git checkout -- <file>`) changes no definition. What a
  regeneration leaves there on purpose (`GeneratedCodeFiles.keep`) counts as left, or every build would regenerate.
- A converted type (`.kubriko/converted`) keeps its definition as it was converted, since the generated code still
  counts it in what it gives the game (its sprites, sounds, plugins' Managers, collidable types, and counts) without
  generating a class for it; without it the class, now the user's, would silently lose them at the next regeneration.
  Deleting the file ends that. Its name stays taken, other types' Blocks can't name it, and one that can't be read stops
  regeneration.
- It is among the types only for `PluginManagers` and `GeneratedFamilies`.
- The store reads the sprite sheets at every regeneration (each file again only once it changed, `SpriteSheetFiles`) and
  counts them in what it compares.
- A type's code is generated again only when its definition or the project's shape (`ProjectShape`) changed
  (`GeneratedTypeCode`, under the store's lock), except a family member's, whose code reads the family's Blocks, and an
  overwritten one's. The support files read everything, so they are generated at every regeneration.
- `.kubriko/saves.json` (`SavedNames`) holds only what was renamed or deleted in a game that saves. What renames something a saved game keeps
  notes it before anything else changes (`followedBySavedGames` in `commands`), so that the code generated next reads it, and a delete notes it with what it deletes
  (`DeleteInSavedGames`), so that nothing new of the same name starts with it, and what still names it starts as new.
