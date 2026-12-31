<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# scenes

The Scene files, read and written by `SceneStore`, without the project's classes.

- They are written with one Actor per line, so they diff and merge. Each entry's `id` is ignored by Kubriko's
  serialization (`ignoreUnknownKeys`), so games load the files unchanged; an Actor without an ID, or with an earlier
  one's, gets one from its index, the same every time, so a Scene changes only when a command writes it. Undoing a
  removal brings back the same ID.
- A block-built Actor type's Actor is placed with a state known without loading classes; one written by hand is placed
  as its metadata creates it, from the classes the Scene editor loaded last (`HandWrittenActorTypes`, which the
  workspace hands the commands from `SceneEditingController.actorTypes`), so `place_actor` takes either; until classes are loaded, only block-built types can be placed.
- A Scene's settings (bounds, background, camera start, music, and whether the game's view fits the bounds) are an Actor
  (`SceneSettings`, `Unique` and `Editable`), not a file of their own, so they are placed, edited, and undone like any
  other; a Scene without one keeps the screen's edges.
- `SceneStore` knows the Scenes' names and folders from its last `refresh` (each resource scan) and its own writes, and parses each
  Scene the refresh reads and each it writes, so validating on the main thread reads and parses nothing; what writes
  acts on the folder as it is (`scanNames`), so `create_scene` and `rename_scene` don't overwrite a Scene made outside
  Creator since, and type renames reach it.
- **What a Scene gives Manager types** (`set_scene_values`) is an entry of the Scene whose type ID is the Manager type's
  name, first in the Scene (Kubriko adds a Scene's Actors in order, so the values are given before any Actor's added
  Events run), holding only the Properties it sets, in the Manager type's order, so renames, deletes, and the digest
  treat it as they treat an Actor type's Actors without a model of their own; it goes once it sets nothing. The game
  reads it through a class nested by that name in `GeneratedActorTypes` (`ManagerSceneValuesCode`), which applies the
  values as the Scene starts, after the Managers' game-started Events, and which the Scene editor neither draws, hits,
  nor frames. A Kubriko without that class skips the entry, so an older Creator shows it as an Actor it can't create and
  loses nothing.
- `.kubriko/scenes.json` (Scene descriptions) is read again whenever it is used and whenever the Scenes are refreshed,
  which a change to it outside Creator does, and a file that can't be read holds none but is never written over
  (`JsonFileStore`). A read and a change each hold one lock until they publish (`SceneDescriptions.current`), so a scan
  begun before a change never shows what the file held before it. `SceneStore` changes a Scene's description before it creates, moves, or deletes the Scene's
  file, and puts it back when the file then fails, so descriptions that can't be changed leave the Scene as it was.
