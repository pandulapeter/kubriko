<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->

# commands.storylines

A storyline is a Manager type with beats (`Storylines`), so its beats are added, moved, and changed by the commands of any
Event, and only what a beat has of its own is here. Beats are named once in the whole project: a rename follows the name through every
type and conversation, and `takenEventNames` keeps a new one's name free.

A beat keeps the facts the game starts with when it is played from it (`SetBeatFacts`) only where the user said so, and only
those that differ from the storyline's Properties: the others follow from the beats before it (`StoryFacts`), so they stay right
as the story changes. The Scene the game starts in then is kept beside them, named like any other (`NameRole.PLAYED_IN`), and none
means the game's first one, whichever that is.

The page a beat is described on (`SetBeatPage`) is named like any other name of the model (`NamedKind.PAGE`), so a page's or its
folder's move is followed (`withBeatPagesFollowed`) and its deletion leaves the beat without one.
