<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# settings

**Creator settings** (`settings/`) are this user's on this computer; an unreadable file means the defaults,
while one value this version doesn't know (a later version's theme) or can't read as its setting (a text where a
number goes) resets only itself, as does one panel's size among the others.

- A save applies only what this process changed to what the file holds, so two Kubriko Creators keep each other's
  settings (the other's changes are read only at start); a missing or broken file gets this process's settings.
- Panel sizes are kept by an ID that never changes, saved once per drag, and clamped to the window when drawn, so the
  panels of a row never take more than half of it and the console never more than most of the column.
