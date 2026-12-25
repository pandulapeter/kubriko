<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/cast

- **A member of the cast is one Actor**: its name is taken from the names of the Actor types, so a Block names it like one,
  and a Scene has it at most once. Placing, restoring, or adding a second one is refused, never quietly made another Actor.
- A member's own value of a Property wins wherever its Actor is made, so a command setting that Property on its Actor in a
  Scene is refused with where to change it, rather than keeping a value nothing reads.
- Renaming a member renames its title too where that is exactly the old name, which is the name written again rather than
  words chosen for the player.
- A change of its Actor type changes its Actors in the Scenes in the same step, and drops the values the new type has no
  Property for.
