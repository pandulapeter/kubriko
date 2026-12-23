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

Version control through JGit, so nothing has to be installed, kept out of this module's API. Only a commit that git is set
to sign is made by the `git` program (`SystemGit`), as JGit runs none of the user's signing setup; it is never made
without its signature instead. `git` says whether commits are signed, and JGit only where `git` can't be started; one that
runs but can't tell refuses the commit.

- A commit to be signed is staged first (`GitResult.Signing`) and finished without the commands' change lock, since the
  signing program may wait for a passphrase or a key; `GitState.Ready.isSigning` shows it, and `cancelSigning` ends it.
  Nothing may ask on a terminal.
- The module's tests run in a home folder of their own, so no git configuration of the developer's reaches them.
- Every `GitRepository` call blocks, so `GitController` runs them off the main thread, one at a time.
- The file watcher leaves `.git` out, so git is read again whenever the window gets the focus back, as well as after
  every change; nothing needs a refresh button.
- A `FakeGitRepository` and the real one run the same `GitRepositoryContract`.
- JGit compares paths exactly, even on a disk ignoring capital letters, so a file renamed only in them (a type's) is
  committed as the old path removed and the new one added, without the old case lingering in the index as it can with
  the git command line.
