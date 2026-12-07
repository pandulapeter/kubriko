<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Tools
This folder contains all the tooling submodules that can be added to games to enhance their development.

## Modules
- [creator-api](https://github.com/pandulapeter/kubriko/tree/main/tools/creator-api) - The opt-in contract through which a game works with Kubriko Creator.
- [creator-session](https://github.com/pandulapeter/kubriko/tree/main/tools/creator-session) - Runs a game's Scenes and the game itself for Kubriko Creator. Added by Kubriko Creator, never declared by games.
- [debug-menu](https://github.com/pandulapeter/kubriko/tree/main/tools/debug-menu) - Displays a customizable menu with logs and other important information.
- [debug-menu-api](https://github.com/pandulapeter/kubriko/tree/main/tools/debug-menu-api) - Defines the public API of the Debug Menu.
- [debug-menu-noop](https://github.com/pandulapeter/kubriko/tree/main/tools/debug-menu-noop) - Blank implementation of the Debug Menu public API.
- [game-testing](https://github.com/pandulapeter/kubriko/tree/main/tools/game-testing) - Plays a game without a window in unit tests, with time and input coming from the test.
- [logger](https://github.com/pandulapeter/kubriko/tree/main/tools/logger) - Used to achieve platform-independent logging. Part of the engine API by default.
- [scene-editor](https://github.com/pandulapeter/kubriko/tree/main/tools/scene-editor) - A desktop-only editor that can be used to arrange and customize Actors within a scene.
- [scene-editor-api](https://github.com/pandulapeter/kubriko/tree/main/tools/scene-editor-api) - Defines the public API of the Scene Editor.
- [scene-editor-noop](https://github.com/pandulapeter/kubriko/tree/main/tools/scene-editor-noop) - Blank implementation of the Scene Editor public API .
- [test-fixtures](https://github.com/pandulapeter/kubriko/tree/main/tools/test-fixtures) - Shared helpers for this repository's own unit tests. Not published.
- [ui-components](https://github.com/pandulapeter/kubriko/tree/main/tools/ui-components) - Composables that define the Kubriko look, shared by the editor and the Showcase app.