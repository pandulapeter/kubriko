<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# window

The app's window, its title bar, and its failures.

- A folder on Windows and Linux is picked in Swing's chooser, since AWT's system dialog can't ask for one there. The
  system's look and feel is on only while that chooser is, as Compose's windows and the title bar live in Swing too.
- What the window's UI throws is reported and its content is built again (`CreatorWindowExceptionHandler`), unless it
  repeats (more than three within 10 seconds), when Compose's dialog shows it and closes the window through the orderly
  quit.
