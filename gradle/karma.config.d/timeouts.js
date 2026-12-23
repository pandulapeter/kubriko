/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// The randomized tests take longer than the default two seconds, and keep the browser from answering meanwhile.
config.set({
    client: { mocha: { timeout: 120000 } },
    browserNoActivityTimeout: 300000,
    browserDisconnectTimeout: 60000,
    pingTimeout: 300000,
});
