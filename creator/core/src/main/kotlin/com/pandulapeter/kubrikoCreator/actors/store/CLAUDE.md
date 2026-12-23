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

- **Block type files:** `BlockTypesController` writes changes in batches, 100 ms after the last, with one regeneration
  and build file sync per batch. A write that fails stays queued with everything after it, is retried with the next
  change or after 2, 10, then every 30 seconds, and is named in the console once; nothing is regenerated meanwhile. A
  type saved again keeps its first save's place, and a delete followed by a save of the same name becomes a replacing
  save (`isReplacing`, the same files as both) in the delete's place. A rename differing only in capital letters moves
  the type's files before its save (`PendingWrite.RenameCase`) rather than deleting the old name after it, since a disk
  ignoring case takes the two names for one file; a custom Block or custom Event renamed so has its old file deleted
  before the new one is written, and renamed any other way after it, as a type does. A conversion to code and a batch never overlap
  (`writing`), so no batch regenerates the class of a type converted meanwhile.
- Definition files are written through `DefinitionJson`, which keeps each Block on a line of its own, for short git diffs
  and for the AI to read.
- A definition file that can't be read, holds a type named other than the file or a name another file holds too
  (ignoring case), or has a Property whose name can't be one (`PropertyNaming`) is left out and reported by path;
  nothing is regenerated or synced until it is fixed, its name stays taken, and `BlockTypeStore` never writes over or
  deletes it. A write to one reads it again first, since it may be fixed by then; otherwise that subject's queued writes
  are dropped, said in the console, and the files are read again (`UnreadableDefinitionException`).
- A definition file found neither as last read nor as last written before a write or a delete was changed outside within
  the second before the watcher looked: Creator's change wins, and what the file held is kept in
  `.kubriko/local/overwritten` and named in the console (`OverwrittenDefinitions`).
- `BlockTypeStore` writes only files whose code changed, never writes over a generated file changed by hand, and deletes
  the generated files of types that no longer exist unless they were changed by hand, even a type it deletes or renames
  itself; the console names both. The files every project has (`GeneratedNames.ALL`) are kept the same way when changed
  by hand, reported (`supportFilesChangedByHand`), and discarded like a type's (`PendingWrite.Overwrite` of the name).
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
