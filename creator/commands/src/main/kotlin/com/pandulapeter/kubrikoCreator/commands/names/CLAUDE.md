<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# names

One tool per verb for everything with a name: `rename`, `delete`, and `find_usages` take a `NamedSubjectKind` and a name.

- The commands stay one per kind, since undo, the change log, and the UI name them. `rename` and `delete`
  only route to them (`RoutingCommand`) and `find_usages` reads through `delete`'s route, so they validate nothing of
  their own but what finding the command takes.
- **A new kind of thing to name** is an entry of `NamedSubjectKind`, which the compiler then asks both routes about. It adds
  no tool, and only its name to the tool list.
