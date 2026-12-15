<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# gradle

The project's Gradle build, through the Tooling API.

- Every Tooling API operation reports to a `ToolingOutcome`, so a cancelled or interrupted wait returns only once Gradle
  stopped it and the daemon is free for the next, or after 30 seconds: a stuck daemon never confirms it. The connection
  stays open then, since closing it waits for every operation without a limit (`PendingOperations`).
- Common code, where generated code lives, compiles incrementally only through Kotlin's
  `enableUnsafeOptimizationsForMultiplatform` (`IncrementalCompilationPolicy` says when not, and what would replace it). The
  build after a failed one, a Reload, or classes that couldn't be loaded runs with `--rerun-tasks`. Projects' own builds
  keep Kotlin's default.
