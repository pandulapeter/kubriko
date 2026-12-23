<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/theme

Colors (`CreatorColors`, never pure white or black text), motion, typography, and the interface scale. `CreatorTheme`
turns off Material's 48dp touch targets, so a control takes only the room it draws.

Every text is held to 4.5:1 and every icon, focus ring, and hovered or focused field border to 3:1 on the surfaces they
are drawn on, in both themes (`ContrastTest`): a new color, accent, or surface goes into it. A field's border at rest is
the one exception, about 2:1 (`fieldBorder`), the subtlest line that still shows where a field is in a panel full of them.
What is muted takes `onSurfaceVariant` rather than an alpha, which takes text below the limit.
