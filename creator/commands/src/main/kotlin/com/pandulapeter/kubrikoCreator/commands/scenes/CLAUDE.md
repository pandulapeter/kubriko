<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/scenes

Commands on Scenes and their Actors, which are addressed by ID.

- `SetActorValues` and `SetActorsValues` merge only what is typed (`isTyped`) into the same field of the same Actors, so
  that a drag and each choice stay steps of their own.
- What goes last in a Scene is sent without an index (`MoveActorOrder`, `RestoreActors`), since the Scene may have other Actors
  once the change's turn comes.
