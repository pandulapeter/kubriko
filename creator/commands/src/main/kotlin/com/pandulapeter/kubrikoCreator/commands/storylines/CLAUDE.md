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
