<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# git

Version control through JGit, so nothing has to be installed, kept out of this module's API.

- Every `GitRepository` call blocks, so `GitController` runs them off the main thread, one at a time.
- The file watcher leaves `.git` out, so git is read again whenever the window gets the focus back, as well as after
  every change; nothing needs a refresh button.
- A `FakeGitRepository` and the real one run the same `GitRepositoryContract`.
