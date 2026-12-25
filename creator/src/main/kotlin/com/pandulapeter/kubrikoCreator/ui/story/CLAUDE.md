<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/story

The Story overview (`WorkspaceSelection.Story`): every storyline with its beats in order, and the map of how they lead to each
other.

- A storyline is a Manager type with beats, so nothing is kept here: a beat's Blocks and texts are edited in the type's own
  editor, which the overview leads to and which leads back (`StorylineLink`). Never a second Block editor.
- A new storyline is named in the sidebar, among the Manager types, whoever asks for it (`LocalStorylineCreation`): it is one
  command, the type with its first beat, so undoing it takes one step.
- The ways between the beats come from `StorylineWays`, and `storyMapLayoutOf` lays them out as a pure function: the map only
  draws the result. A line that would cross a row of beats gets a place of its own in it.
- The map is for looking and pointing. The keys work in the outline, one Tab stop whose place is the row selected
  (`StoryOutlineState`, as the type editor's Events), and whose rows offer everything the map leads to, so the map's beats are
  no Tab stops. In a narrow window it goes under the outline rather than away, and what is above it never takes more than half
  its height.
- Where the user is stays in `StoryOverviewState`, the workspace's, since every beat leads away and back. A storyline whose last
  beat is deleted stays listed until Story is left (`ListedStorylines`), or there would be nowhere to add another beat.
- A beat never reached is faded and dashed and says so in words, as the mark on its row does; nothing is told by color alone.
