/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

// Compose shows nothing without WebGL 2, which a Chrome without a graphics card has only in software, and only when asked for.
config.set({
    customLaunchers: { ChromeHeadlessWithWebGl: { base: 'ChromeHeadless', flags: ['--enable-unsafe-swiftshader'] } },
    browsers: ['ChromeHeadlessWithWebGl'],
});
