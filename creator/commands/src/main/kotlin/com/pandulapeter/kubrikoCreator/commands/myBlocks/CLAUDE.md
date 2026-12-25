<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# commands.myBlocks

What the user keeps in My Blocks (`core`'s `myBlocks`) and what a project copies out of it. A project never depends on the library:
its copy is a project custom Block like any other, which only remembers what it is a copy of (`EventDefinition.origin`).

- **Only the user changes the library** (`AddToMyBlocks`, `UpdateFromMyBlocks`, `RemoveFromMyBlocks`), since it reaches every
  project of theirs; an agent may only copy out of it (`UseMyBlock`, the one tool here), as it can't read the settings folder.
- **The project custom Blocks one calls travel with it**, both ways. Refusing them would make every Block built out of smaller
  ones impossible to share, and copying their Blocks into it would lose what it is made of. So the library always holds
  everything its Blocks call: one that others call can't be removed.
- **Whatever else of the project a Block names is refused** (`whatIsOfProject`), in Kotlin Blocks too, as far as names tell.
- **Nothing is replaced silently:** the user agrees to the versions they were shown, of both what is replaced and what takes its
  place, and the command is refused when the library or the project no longer holds one of them. A copy changed here isn't asked about when only the library is older.
- A Block is called in the library what the one it is a copy of is called there, whatever it is called here, unless the user adds
  it as a new one (`isNew`). Pasting a copy makes a Block that is a copy of none, and no two Blocks ever share one name there.
- One that takes the place of another has to be callable where the others there call it: it takes and gives the same, calls none of
  them in a circle, and takes no time where they can't wait.
- `validate` knows the library as last read, and `apply` reads it again and validates once more under the change lock. The library's own lock
  and expected versions hold off another Kubriko Creator.
- In a step changing both, the library goes first, since it may refuse, which leaves the project untouched.
- A copy gets a free name where its own is taken, and what it calls is called by the names the copies got. What a project calls
  through Kotlin keeps working after an update only if the signature stayed, so anything else is refused.
