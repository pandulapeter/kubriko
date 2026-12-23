/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoShowcase

import android.animation.Animator
import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.animation.AccelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

class KubrikoShowcaseActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        handleSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) intent.getStringExtra(EXTRA_DEEPLINK)?.let(::openInShowcase)
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        isInFullscreenMode.onEach { isInFullscreenMode ->
            if (isInFullscreenMode) {
                windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
                windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
                @SuppressLint("WrongConstant")
                windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            }
        }.launchIn(lifecycleScope)
        setContent {
            KubrikoShowcase(
                isInFullscreenMode = isInFullscreenMode.collectAsState().value,
                getIsInFullscreenMode = { isInFullscreenMode.value },
                onFullscreenModeToggled = { isInFullscreenMode.update { currentValue -> !currentValue } },
                // The smoke test reads this to know what it is looking at.
                onDestinationChanged = { Log.i(LOG_TAG, "Showing ${it ?: "the menu"}") },
            )
        }
    }

    private fun handleSplashScreen() = installSplashScreen().setOnExitAnimationListener { splashScreen ->
        splashScreen.view.animate()
            .scaleX(2f)
            .scaleY(2f)
            .alpha(0f)
            .setInterpolator(AccelerateInterpolator())
            .setListener(
                object : Animator.AnimatorListener {
                    override fun onAnimationStart(animator: Animator) = Unit
                    override fun onAnimationEnd(animator: Animator) = splashScreen.remove()
                    override fun onAnimationCancel(animator: Animator) = Unit
                    override fun onAnimationRepeat(animator: Animator) = Unit
                },
            )
            .start()
    }
}

private val isInFullscreenMode = MutableStateFlow(false)

/** The entry to start with, which `.github/scripts/android_smoke.sh` opens each of them by. */
private const val EXTRA_DEEPLINK = "deeplink"
private const val LOG_TAG = "KubrikoShowcase"
