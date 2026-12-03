<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# schema

The annotations the AI's guide to the project's files and its tool schemas are generated from. `@Description` goes on
every part of a definition the guide describes and of a tool's input (a test fails without it), and `@SummarizedSchema` on
a sealed type the guide describes in full, so a tool taking one doesn't repeat it.
