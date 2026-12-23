<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# rules

What has to hold of a project's content, as one list (`ProjectRules`), so that what a command refuses and what
`check_project` reports can't drift apart.

- **A rule about what a file can hold is called from here as well as from the command that checks it**, through the same
  validator, which stays beside its command. A command's own `validate` calls the validators of what it changes alone, so
  an edit costs no walk through the project, and isn't refused over a mistake somewhere else.
- A new type is held to the whole list (`ProjectRules.brokenBy`), except for what its family breaks without it. Nothing that
  runs while something is typed may ask for the list, and putting back what an undo or a redo does never does.
- **Every command that changes what a family has to agree on calls `validateFamilyWith`** (Events, states, carried Actors,
  a parent), which asks `FamilyRules` before and after the change. Only what the change brings is refused, so a mistake
  already there stops no other edit: a mistake is the same by its path, place, and reason, never by the names it is told
  with, which another type can change. A new rule a family has to keep goes into `FamilyRules`, and every one of them has it.
- An undo isn't held to it, since it puts back what was there.
- **What only a command's input can hold stays out:** a name to look up, an index, an operation that failed.
  `EveryContentRuleReachesTheAiTest` asks of each new `CommandProblem` which of the two it is, and doesn't compile until
  it is told.
- Rules read `RuleProject`, never the project's parts from the context, so that they also hold of a project a change would
  leave, and of one moment while they run on another thread: a validator they call takes the `ProjectModel`, or what it
  needs of it. The project custom Blocks' stand-in is among its types, and has Events alone.
- What isn't in the model (Scene names, audio, sprites, fonts, unreadable files) comes from `ProjectSurroundings`, all of it
  taken on the main thread before the rules go to another, since the project changes there meanwhile. Only what the Scenes
  hold is read as the rules run, since that reads files.
- What a family has to agree on is said once for each family, at the type that breaks it, not once for each of its types.
