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

- The commands stay one per kind, since undo, the change log, and the UI name them. The tools only route to them
  (`RoutingCommand`), so they validate nothing of their own but that the type or group a kind needs is given.
- **A new kind of thing to name** is an entry of `NamedSubjectKind`, which the compiler then asks both routes about. It adds
  no tool, and only its name to the tool list.
