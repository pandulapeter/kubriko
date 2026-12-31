/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.window.ComposeViewport
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.browser.document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.w3c.dom.Element
import org.w3c.dom.events.EventTarget
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Sends a page's pointer events to a game and lets go of the button outside it. A browser captures no pointer for an event a script
 * made, so the canvas notes what it is asked to capture, and the test sends the events after it where the browser would.
 */
@OptIn(ExperimentalComposeUiApi::class)
class MouseCaptureTest {

    @Test
    fun aMouseButtonReleasedOutsideTheGameIsReleasedInIt() = testInGame { canvas ->
        press(canvas, "mouse")

        sendPointerEvent(if (capturesOf(canvas) > 0) canvas else document.body!!, "pointerup", "mouse", buttons = 0, x = 900, y = 900)

        awaitUntil("The button is still held.") { pressedPointerPositions.value.isEmpty() }
    }

    @Test
    fun aTouchIsLeftToCompose() = testInGame { canvas ->
        press(canvas, "touch")

        assertEquals(1, capturesOf(canvas))
        sendPointerEvent(canvas, "pointerup", "touch", buttons = 0, x = 50, y = 50)
    }

    @Test
    fun aRefusedCaptureDoesNotLoseThePress() = testInGame { canvas ->
        refuseCaptures(canvas)

        press(canvas, "mouse")

        assertEquals(1, capturesOf(canvas))
    }

    /** Presses again until the game, which takes none before its first ticks, takes it. */
    private suspend fun PointerInputManager.press(canvas: Element, pointerType: String) = awaitUntil("The press never arrived.") {
        val isPressed = pressedPointerPositions.value.isNotEmpty()
        if (!isPressed) {
            sendPointerEvent(canvas, "pointerup", pointerType, buttons = 0, x = 50, y = 50)
            resetCaptures(canvas)
            sendPointerEvent(canvas, "pointerdown", pointerType, buttons = 1, x = 50, y = 50)
        }
        isPressed
    }

    private fun testInGame(test: suspend PointerInputManager.(Element) -> Unit) = runTest {
        claimFocus()
        for (isActiveAboveViewport in listOf(false, true)) {
            val pointerInputManager = PointerInputManager.newInstance(isActiveAboveViewport = isActiveAboveViewport)
            val kubriko = Kubriko.newInstance(pointerInputManager, ActorManager.newInstance(initialActors = listOf(Dot())))
            val container = document.createElement("div").apply { setAttribute("style", "position: fixed; left: 0; top: 0; width: 200px; height: 200px") }
            document.body!!.appendChild(container)
            try {
                ComposeViewport(container) { KubrikoViewport(modifier = Modifier.fillMaxSize(), kubriko = kubriko) }
                awaitUntil("Compose made no canvas.") { canvasIn(container) != null }
                val canvas = checkNotNull(canvasIn(container))
                countCaptures(canvas)
                pointerInputManager.test(canvas)
            } finally {
                container.remove()
                kubriko.dispose()
            }
        }
    }

    private suspend fun awaitUntil(message: String, condition: () -> Boolean) = withContext(Dispatchers.Default) {
        var attemptsLeft = 100
        while (!condition()) {
            assertTrue(attemptsLeft-- > 0, message)
            delay(100)
        }
    }

    /** Visible, so that the viewport has a layer, which its pointer handlers are as large as. */
    private class Dot : Visible {
        override val body = BoxBody(initialSize = SceneSize(10f.sceneUnit, 10f.sceneUnit))

        override fun DrawScope.draw() = Unit
    }
}

private fun canvasIn(root: Element): Element? = js(
    """(() => {
    const find = node => {
        for (const element of node.querySelectorAll('*')) {
            if (element.tagName === 'CANVAS') return element;
            const canvas = element.shadowRoot && find(element.shadowRoot);
            if (canvas) return canvas;
        }
        return null;
    };
    return (root.shadowRoot && find(root.shadowRoot)) || find(root);
})()""",
)

/** The frame Karma runs the tests in has no focus, without which a game takes no input. */
private fun claimFocus() {
    js("document.hasFocus = () => true")
}

private fun countCaptures(canvas: Element) {
    js("canvas.captures = 0; canvas.setPointerCapture = () => { canvas.captures++; }")
}

private fun refuseCaptures(canvas: Element) {
    js("canvas.setPointerCapture = () => { canvas.captures++; throw new DOMException('', 'NotFoundError'); }")
}

private fun resetCaptures(canvas: Element) {
    js("canvas.captures = 0")
}

private fun capturesOf(canvas: Element): Int = js("canvas.captures")

private fun sendPointerEvent(target: EventTarget, type: String, pointerType: String, buttons: Int, x: Int, y: Int) {
    js(
        """target.dispatchEvent(new PointerEvent(type, {
        pointerId: 1, pointerType: pointerType, isPrimary: true, button: 0, buttons: buttons, clientX: x, clientY: y,
        bubbles: true, composed: true, cancelable: true
    }))""",
    )
}
