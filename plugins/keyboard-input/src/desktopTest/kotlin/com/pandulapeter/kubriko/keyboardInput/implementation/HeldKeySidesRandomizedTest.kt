/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput.implementation

import androidx.compose.ui.input.key.Key
import java.awt.AWTEvent
import java.awt.Component
import java.awt.event.InputEvent
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Both sides of every modifier and one other key, pressed and released at random on a keyboard whose system tells of it in its own
 * way, loses the focus, and at times a release. Kubriko must report a modifier as long as one of its sides is held, and no longer
 * than an event says so.
 */
class HeldKeySidesRandomizedTest {

    @Test
    fun awtOnLinux() = play(Platform.X11) { AwtSubject(isEveryReleaseTold = true) }

    @Test
    fun awtOnWindows() = play(Platform.WINDOWS) { AwtSubject(isEveryReleaseTold = false) }

    @Test
    fun awtOnMacOS() = play(Platform.MACOS) { AwtSubject(isEveryReleaseTold = false) }

    @Test
    fun aBrowserOnLinux() = play(Platform.CHROME_ON_LINUX) { BrowserSubject(isEveryReleaseTold = true, areKeyUpsMissingUnderMeta = false) }

    @Test
    fun aBrowserOnLinuxWithAltGr() =
        play(Platform.CHROME_ON_LINUX_WITH_ALT_GR) { BrowserSubject(isEveryReleaseTold = true, areKeyUpsMissingUnderMeta = false) }

    @Test
    fun aBrowserOnWindows() = play(Platform.WINDOWS) { BrowserSubject(isEveryReleaseTold = false, areKeyUpsMissingUnderMeta = false) }

    @Test
    fun chromeOnMacOS() = play(Platform.CHROME_ON_MACOS) { BrowserSubject(isEveryReleaseTold = false, areKeyUpsMissingUnderMeta = true) }

    @Test
    fun safari() = play(Platform.SAFARI) { BrowserSubject(isEveryReleaseTold = false, areKeyUpsMissingUnderMeta = true) }

    private fun play(platform: Platform, newSubject: () -> Subject) = repeat(200) { seed ->
        val game = Game(platform, newSubject(), Random(seed))
        repeat(300) { step -> game.advance("$platform, seed $seed, step $step") }
    }

    private class Game(private val platform: Platform, private val subject: Subject, private val random: Random) {
        private val held = mutableSetOf<KeySide>()

        /** The modifiers a release of which went missing since they were last let go of. */
        private val withLostRelease = mutableSetOf<Key>()

        /** The modifiers that stayed held after an event told a release of theirs. */
        private val outlivedARelease = mutableSetOf<Key>()

        fun advance(step: String) {
            if (random.nextInt(40) == 0) {
                subject.loseFocus()
                assertEquals(emptySet(), subject.heldKeys, step)
                listOf(held, withLostRelease, outlivedARelease).forEach { it.clear() }
                return
            }
            val side = if (random.nextInt(4) == 0) KeySide(Key.A, 0) else KeySide(MODIFIERS.random(random), random.nextInt(2))
            val before = held.keys()
            val isPress = held.add(side)
            if (!isPress) held.remove(side)
            val isLost = !isPress && side.key in MODIFIERS && random.nextInt(8) == 0
            val event = platform.tell(isPress, side, before, held.keys())?.let { event ->
                if (platform.hasAltGr) event.copy(altNames = held.filter { it.key == Key.AltLeft }.map { ALT_NAMES[it.side] }) else event
            }
            if (isLost) withLostRelease += side.key else event?.let(subject::send)
            verify("$step, ${if (isLost) "lost" else "told"} $event", event.takeUnless { isLost })
            MODIFIERS.filter { it !in subject.heldKeys }.forEach { withLostRelease -= it; outlivedARelease -= it }
        }

        private fun verify(step: String, event: Event?) {
            val reported = subject.heldKeys
            MODIFIERS.forEach { modifier ->
                if (modifier in held.keys()) assertTrue(modifier in reported, "Released while held: $step")
                if (modifier !in held.keys() && modifier !in withLostRelease) assertTrue(modifier !in reported, "Held after its last release: $step")
            }
            if (event != null) {
                if (!event.isPress && event.side.key in reported) outlivedARelease += event.side.key
                MODIFIERS.filter { it !in event.down }.forEach { modifier ->
                    val isBelieved = if (event.side.key == modifier) !event.isPress && !platform.isEveryReleaseTold else modifier in outlivedARelease
                    if (isBelieved) assertTrue(modifier !in reported, "Held though the event says it is up: $step")
                }
                if (event.isPress) assertTrue(event.side.key in reported, "Not pressed: $step")
            }
            when {
                Key.A in held.keys() -> if (!platform.areReleasesMissingUnderMeta) assertTrue(Key.A in reported, "Released while held: $step")
                Key.MetaLeft !in reported || !platform.areReleasesMissingUnderMeta -> assertTrue(Key.A !in reported, "Held after its release: $step")
            }
        }

        private fun Set<KeySide>.keys() = mapTo(mutableSetOf()) { it.key }
    }

    private data class KeySide(val key: Key, val side: Int)

    /**
     * @param down The modifiers the event says are down.
     * @param altNames What a browser calls Alt while it is [down].
     */
    private data class Event(val isPress: Boolean, val side: KeySide, val down: Set<Key>, val altNames: List<String> = ALT_NAMES.take(1))

    private enum class Platform(
        val isEveryReleaseTold: Boolean = false,
        val areReleasesMissingUnderMeta: Boolean = false,
        val hasAltGr: Boolean = false,
    ) {
        /** Says of a modifier's own event the opposite of what was down before it. */
        X11(isEveryReleaseTold = true) {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) =
                Event(isPress, side, if (side.key in before) after - side.key else after + side.key)
        },

        /** Doesn't tell of a Shift's release while the other is held. */
        WINDOWS {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) =
                Event(isPress, side, after).takeIf { isPress || side.key != Key.ShiftLeft || side.key !in after }
        },

        /** Tells only of a modifier's first press and last release. */
        MACOS {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) =
                Event(isPress, side, after).takeIf { side.key !in MODIFIERS || side.key !in before || side.key !in after }
        },

        /** Says of every release that the modifier is up. */
        CHROME_ON_LINUX(isEveryReleaseTold = true) {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) = Event(isPress, side, if (isPress) after else after - side.key)
        },

        /** The right Alt is AltGr, which has a name of its own. */
        CHROME_ON_LINUX_WITH_ALT_GR(isEveryReleaseTold = true, hasAltGr = true) {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) = CHROME_ON_LINUX.tell(isPress, side, before, after)
        },
        CHROME_ON_MACOS(areReleasesMissingUnderMeta = true) {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) =
                Event(isPress, side, after).takeIf { isPress || side.key in MODIFIERS || Key.MetaLeft !in after }
        },

        /** Tells of a modifier's release while its other side is held as of a press. */
        SAFARI(areReleasesMissingUnderMeta = true) {
            override fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>) =
                Event(isPress || side.key in after, side, after).takeIf { isPress || side.key in MODIFIERS || Key.MetaLeft !in after }
        },
        ;

        abstract fun tell(isPress: Boolean, side: KeySide, before: Set<Key>, after: Set<Key>): Event?
    }

    private interface Subject {
        val heldKeys: Set<Key>

        fun send(event: Event)

        fun loseFocus()
    }

    private class AwtSubject(isEveryReleaseTold: Boolean) : Subject {
        override val heldKeys = mutableSetOf<Key>()
        private val component = object : Component() {}
        private val handler = AwtKeyboardEventHandler(heldKeys::add, heldKeys::remove, isEveryReleaseTold)

        override fun send(event: Event) = handler.eventDispatched(
            KeyEvent(
                component,
                if (event.isPress) KeyEvent.KEY_PRESSED else KeyEvent.KEY_RELEASED,
                0L,
                event.down.sumOf { MASKS[it] ?: 0 },
                KEY_CODES.getValue(event.side.key),
                KeyEvent.CHAR_UNDEFINED,
                KeyEvent.KEY_LOCATION_LEFT + event.side.side,
            ),
        )

        /** The Manager lets go of every key by itself. */
        override fun loseFocus() {
            handler.eventDispatched(object : AWTEvent(component, WindowEvent.WINDOW_LOST_FOCUS) {})
            heldKeys.clear()
        }
    }

    private class BrowserSubject(isEveryReleaseTold: Boolean, areKeyUpsMissingUnderMeta: Boolean) : Subject {
        override val heldKeys = mutableSetOf<Key>()
        private val handler = BrowserHeldKeys(
            areKeyUpsMissingUnderMeta = areKeyUpsMissingUnderMeta,
            isEveryReleaseTold = isEveryReleaseTold,
            keyOf = { code -> KEYS[code.first().digitToInt()] },
            onKeyPressed = heldKeys::add,
            onKeyReleased = heldKeys::remove,
        )

        override fun send(event: Event) {
            val code = "${KEYS.indexOf(event.side.key)}${event.side.side}"
            val names = event.down.flatMap { if (it == Key.AltLeft) event.altNames else listOfNotNull(MODIFIER_NAMES[it]) }
            val isDown = { key: Key -> isModifierDown(key, names::contains) }
            if (event.isPress) handler.onKeyDown(code, isDown) else handler.onKeyUp(code, isDown)
        }

        override fun loseFocus() = handler.releaseAll()
    }

    private companion object {
        val MASKS = mapOf(
            Key.ShiftLeft to InputEvent.SHIFT_DOWN_MASK,
            Key.CtrlLeft to InputEvent.CTRL_DOWN_MASK,
            Key.AltLeft to InputEvent.ALT_DOWN_MASK,
            Key.MetaLeft to InputEvent.META_DOWN_MASK,
        )
        val MODIFIERS = MASKS.keys
        val MODIFIER_NAMES = mapOf(Key.ShiftLeft to "Shift", Key.CtrlLeft to "Control", Key.MetaLeft to "Meta")

        /** Those of the left Alt and of AltGr. */
        val ALT_NAMES = listOf("Alt", "AltGraph")
        val KEY_CODES = mapOf(
            Key.ShiftLeft to KeyEvent.VK_SHIFT,
            Key.CtrlLeft to KeyEvent.VK_CONTROL,
            Key.AltLeft to KeyEvent.VK_ALT,
            Key.MetaLeft to KeyEvent.VK_META,
            Key.A to KeyEvent.VK_A,
        )
        val KEYS = KEY_CODES.keys.toList()
    }
}
