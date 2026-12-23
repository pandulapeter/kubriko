<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Eighth review

A review of Kubriko Creator started at commit `2c10b836c` on 2026-12-23, under the `codebase-review` skill, from new
angles: scale (500 Actor types, Scenes of 5,000 Actors), concurrency and failure, what features do to each other, the
rendered screens, and the architecture against the roadmap. The findings are in the other files here, by area. Each is
deleted with this folder once all have landed or were dropped; `git log 2c10b836c..HEAD -- creator` shows what did.

## Lanes

Each lane works in a detached worktree beside the checkout, is cherry-picked onto `main` when done, and builds under one
shared lock, one Gradle at a time.

| Lane | Findings, in order |
|---|---|
| a | `core-store.md`, all |
| b | `workspace.md`, all but WS-5 (done with `core-store.md`'s 9) |
| c | `ai.md`, all |
| d | `commands.md`, all, then `architecture.md` ARCH-7 and 5 |
| e | `ui-editors.md` 1, 3, 4, 5, 7, 8, 11, 12; `ux.md` UX-1, 10, and the Scene's and sprites' part of 9 |
| f | `ui-editors.md` 2, 6, 9, 10; `ux.md` UX-2, 7, 8 (b and c), 12, 13, 17, and the sprite choice of 9 |
| g | `core-codegen.md`, all; `architecture.md` ARCH-8, 3 |
| h | `ui-shell.md`, all |
| after them, in this order | `ux.md` UX-3, 4, 5, 6, 8 (a), 11, 14, 15, 16, 18, 19, and the sidebar's part of 9; `architecture.md` ARCH-6, 2, 1, 4; a regression read of the whole range by fresh reviewers |

## Decisions

- Desktop Hot Reload waits for the user before it runs code an agent changed, as the Scene editor and the web game do.
- Where git is set to sign commits, Creator commits through the system's `git`, never unsigned without saying so.
- Field borders keep the calm look: about 2:1 at rest, 3:1 or more once hovered or focused; text and icons meet WCAG AA.
- What `architecture.md` lists as tempting and not worth it isn't done.
