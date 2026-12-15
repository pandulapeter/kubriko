/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneClasses
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

/**
 * The classes of an open Scene whose entry point is one of the test's own, which closing leaves alone: held once, as by
 * the controller of the Scene.
 */
internal fun testSceneClasses() = SceneClasses(CoroutineScope(Dispatchers.Default), Dispatchers.Default, close = {})
