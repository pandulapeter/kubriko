<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands.conversations (conversations)

- A conversation is an Event of the stand-in `conversations` (`StandIn`), so the commands for Events and Blocks edit it as
  they do a type's: only what a type has no counterpart for (its name, its description, deleting it with what starts it) is
  here.
- **Deleting whoever speaks never loses written lines**: a speaker or an Actor type that goes leaves the lines with nobody chosen,
  and what is deleted with a conversation is only the Blocks starting it. Lines under an if Block go with it, as anywhere, once
  what its condition checks is deleted, so the confirmation says how many Blocks do.
- **A section's new name is followed by the Blocks going to it** in the same step (`EditBlock`, `withSectionFollowed`), since a
  section is named nowhere else. One left without a name leaves them on the old one, which the health checks report.
