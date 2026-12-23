<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/gameMap

The Game map, shown in the center as a selection of its own (`WorkspaceSelection.GameMap`): the project's digest and
health findings, as the workspace's `GameMapState` holds them. It is the user's overview before it is the AI's, so it
stays with AI features off, and only its hint's last sentence speaks of the AI. The sidebar's Game group opens it, and
the AI panel's menu leads to the same place. It is worked out only while it is composed, which is why the center takes
it as a slot rather than its state. Its findings are the project's, whole: what an editor or the sidebar leaves out is here.
