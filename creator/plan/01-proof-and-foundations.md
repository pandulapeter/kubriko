<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Proof and foundations

What has to hold before more is built on it. Every new feature is found, in its review, to have missed a rename, a delete, an
undo, or a usage of something older, and the AI's tool list has no room left. Both cost more with every feature added, and
`03-story.md` adds five new kinds of things to name (cast members, conversations, facts, beats, and saves), so both are put
right first.

Nothing here adds a feature to games. No other plan file's item starts before this file is done, except a bug found on
the way.

## The AI's tools

Agents work on the project's files, and a command is a tool only for what files can't do (`../CLAUDE.md` → Principle 5,
the commands package's `CLAUDE.md`). The tool list is nonetheless at its budget (`TokenBudgetTest`), a rename that
follows references is a tool for some kinds and not for others (`rename_state` is, `rename_routine` isn't, for want of
room).

- **One rule for what is a tool,** written into the commands package's `CLAUDE.md` and checked by `CommandRegistryTest`:
  what runs or reads the game (build, play, the game tools), what needs Creator's knowledge (the checks, the Kubriko
  API, usages), what asks the user, what changes files an agent can't edit as text (sprites, sounds), and a change that
  has to follow references across files. Everything else is the files, described where they are defined
  (`@Description`).
- **One tool per verb, for every kind.** With references named once (`ProjectRelations`), `rename`, `delete`, and a usages tool (`find_usages`, new) each
  take the kind and the name, in place of a tool per kind of thing. The commands stay one per kind, since the UI and undo
  name them; the tools are generated from the kinds, so a new kind costs the list nothing. The same for moving into
  folders.
- **What the agent changed in the files is held to the same rules:** `check_project` reports a name that names nothing
  after a turn renamed or deleted in the files, saying which tool would have followed it, and an eval request
  (`EvalSet`) renames something used in five places.
- **Eval requests for what exists:** `EvalSet` gains requests naming an Actor, giving a new Actor's values, acting on the
  other Actor, changing a list, and using states, tried by `EvalSetLiveTest` with the next live run.
- **The budget** is lowered to what the list then takes plus room for the tools the plans still add (the rehearsals' run
  and results, the debugger's game tools, entry points' play), each named in `TokenBudgetTest` with its share, so the
  next one that doesn't fit is noticed when it is planned.

## Order

The AI's tools are all that is left.
