<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Later

Work with no place in the roadmap yet: each waits for demand, a measurement, or a decision, named with it.

- **Resources changed while playing:** decide what a Scene, sprite, or sound changed during a play session does (Hot Reload's copy
  holds the resources too, so a reload may not bring them), then make it do that.
- **A shared collection of custom Blocks** beyond the user's own My Blocks (`03-reuse-and-traits.md`): bundled with Creator, or
  published by others, once enough users ask; decide first how a shared one's Kotlin body is trusted.
- **More of the sprite editor:** layers per frame (flattened into the sheet when saved), color replacement, and outline and
  shading helpers, once people draw enough in it to ask.
- **A second language:** a game's texts are string resources, so translating one is a matter of files; a view of every
  text beside its translations, and the assistant translating them, once a game with a story asks for it.
- **A map of a type's states** as a diagram beside the rules, if the list of rules turns out not to be enough to see a
  large machine.
- **Sight that looks only ahead** (a guard's cone): a facing number apart from how the Actor is drawn, once a game asks for one
  (Turn towards turns the Actor's body today, `01-gameplay-in-words.md`).
- **States of Manager types, and custom Events limited to a state,** once a game asks for them.
- **Map Properties:** values kept by name (how many of each item), as list Properties keep them by position, once a game asks for
  one; none of the reference projects keeps an inventory. Keys are text and values one Property kind, kept as parallel arrays so
  nothing is boxed per frame.
- **Copying Blocks between Events and types:** the menu of a Block duplicates it, or its section, where it is; pasting it
  elsewhere needs a clipboard format, and a choice of what a Property, a Timer, or a State the other type doesn't have
  becomes there. Decide both with the page of sentences pasted as text (`01-gameplay-in-words.md`), which may cover it.
- **Screenshot rehearsals:** a Scene drawn offscreen and compared with an image kept in the project, once the game test kit can
  draw; decide first whether they can be made stable across the three desktop systems.
- **"Don't ask again"** on confirmations, listed in Creator settings so they can be turned back on, once a confirmation is asked often
  enough to need it.

## When the benchmarks show it

Each waits for the benchmarks (`benchmark/CreatorBenchmarkTest`, and `CreatorBuildBenchmarkTest` for builds) to show it's needed:

- The file watcher telling the store whether a source file changed, instead of the store walking the sources at each batch, if that
  walk shows in `CreatorBenchmarkTest`'s step "Regenerate the code alone after a Block is added to an Actor type", which was never
  run: it needs a machine that isn't busy.
- Regenerating only the types a change affects (a dependency index: type → types that refer to it), if regenerating every type's
  text stays expensive off the main thread.
- Splitting shared generated files (`GeneratedActorTypes`, `KubrikoWiring`) per type or per family, if the build benchmark shows a
  warm compile after one type change growing with the number of types.
- Rehearsing on every change, as a Creator setting, off by default (`06-rehearsals.md`), once runs are fast enough not to compete
  with the Scene editor's builds.
- Fingerprinting per folder in `ProjectWatcher` (a folder's modification time and entry count), if a watcher pass over thousands of
  files costs too much.
