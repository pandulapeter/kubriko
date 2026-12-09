<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Version control

Kept to what a beginner needs, while the project stays an ordinary repository other tools can use at the same time.

- **Change markers** in the sidebar for new and changed Actor types, Scenes, and files.
- **Restore** an Actor type or Scene from any commit in the history; show what a commit changed.
- **Branches:** create and switch from a menu, and merge one into the current one: a fast-forward, or a merge commit when
  histories diverged, stopping before any change when files clash (Conflicts below).
- **Checkpoints:** offer to commit before risky operations (Convert to code, deleting an Actor type, and upgrading Kubriko); an
  AI turn has its own Undo.
- **Remotes:** publish to a new GitHub repository, push, and pull (fast-forward only, explaining when histories diverged), credentials in the OS
  keychain. A generated GitHub Actions workflow building every platform comes with exporting (`13-export.md`).
- **Conflicts:** never write conflict markers into Creator's JSON; stop before changing anything and explain which files clash. Since every
  Scene Actor has a stable ID, a Scene conflict is then shown, and resolved, Actor by Actor.
- **Projects inside a larger repository** (not at its root: a monorepo, a game beside its website, a folder of several games). Today such
  a project shows "no repository", and Start version control (or a new project with git on) creates a repository nested inside the
  other one. Support every layout: find the repository by looking up the parent folders (JGit's `findGitDir`), and work on the
  project's folder within it (status, change grouping, commits, history, discarding, and restoring limited to the project's path,
  paths shown relative to the project); Start version control and new projects offer to use the enclosing repository, and only
  create a nested one when asked. Git worktrees and submodules (a `.git` file rather than a folder) open the same way, and a project
  whose repository root is above it says so in the version control panel.

- **Tested** against real temporary repositories (`GitRepositoryContract`), nested, worktree, and submodule layouts among them.

## Cloning

- **Clone** on the project list: a URL (HTTPS or SSH), a folder, and a progress bar, through JGit, so no git installation is needed;
  GitHub sign-in and private repositories use the remotes' keychain credentials (above).
- After cloning, the project opens like any other: a Kubriko project that isn't opted in is offered the opt-in
  (`05-project-upkeep.md` → Existing projects, which shows what it can until then), and one that isn't a Kubriko project at all is
  explained rather than opened half-way.
- Submodules and Git LFS: reported when the repository uses them, and opened like any other repository, their contents left as they
  are.

## Order

Change markers, Restore, and Checkpoints first, then projects inside a larger repository, Branches, Remotes, Cloning, and Conflicts.
