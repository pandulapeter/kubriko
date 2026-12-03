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

The annotations the AI's tool schemas are generated from. `@Description` goes on every part of a command's input (a test
fails without it), and `@SummarizedSchema` on a sealed type or enum a read tool describes in full, so it isn't repeated
in every schema.
