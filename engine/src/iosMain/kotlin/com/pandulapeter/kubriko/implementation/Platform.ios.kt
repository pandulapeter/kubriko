/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import com.pandulapeter.kubriko.manager.MetadataManager
import kotlinx.coroutines.yield
import platform.UIKit.UIDevice
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.identityHashCode

internal actual fun getDefaultFocusDebounce() = 0L

internal actual fun getPlatform(): MetadataManager.Platform = MetadataManager.Platform.IOS(
    iOSVersion = UIDevice.currentDevice.systemVersion,
)

@OptIn(ExperimentalNativeApi::class)
internal actual fun identityHashOf(any: Any) = any.identityHashCode()

internal actual suspend fun yieldToPlatform() = yield()
