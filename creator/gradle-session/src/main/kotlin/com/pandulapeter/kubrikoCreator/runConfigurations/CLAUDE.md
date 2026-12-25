<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# runConfigurations

IntelliJ's run configurations, read for what they tell about the project's entry points.

- Only read, never written: IntelliJ rewrites `.idea/workspace.xml` whenever it likes. Any project's files may be anyone's, so
  the parser loads nothing they name.
- A configuration names an entry point only when it starts it as Kubriko Creator does. One with Gradle properties of its own is
  an entry point beside it (`EntryPoint.setup`), and one asking for anything Creator can't pass on is left out, since its name
  would promise what Play doesn't do. What it passes on reaches the build, so these files count as build files (`BuildFiles`).
- Tests read files as IntelliJ wrote them, never ones made up from the documentation.
