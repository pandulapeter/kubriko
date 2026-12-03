<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# :creator:ui-components

The components and theme every Creator screen shares, with their own resources, and the offscreen UI test helpers.

- UI is checked offscreen: `uiTest { showing { … }; saveSnapshot("name") }` (`testing/UiSnapshots.kt` in
  `:creator:ui-components`' test fixtures) renders a composable in the app's theme and interface scale without a window,
  asserts its texts and clicks, and saves a PNG under the module's `build/ui-snapshots`.
