/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The key released, key held, and removed from the Scene Events.
 */
class KeyAndRemovedEventsCodeTest {
    private val log = listOf(BlockDefinition.Log("Hello"))

    private fun actor(vararg events: EventDefinition) = ActorTypeCodeGenerator.generateActorType(ActorTypeDefinition(name = "Ship", events = events.toList()), "com.example.game", listOf("Ship"))

    private fun manager(vararg events: EventDefinition) = ManagerTypeDefinition(name = "Game", events = events.toList()).let { game ->
        ManagerTypeCodeGenerator.generateManagerType(game, "com.example.game", listOf("Ship"), listOf(game))
    }

    @Test
    fun anActorHearsAboutAKeyLetGoOfEvenWhilePausedOnlyAfterHearingItPressedWhileTheGameRan() {
        val code = actor(EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = log))
        assertContains(code, "KeyboardInputAware")
        assertContains(code, "    private var _wasPressedSpacebar = false\n")
        assertContains(code, "    override fun onKeyPressed(key: Key) {\n        if (_isIdle) return\n        if (!stateManager.isRunning.value) return\n        when (key) {\n            Key.Spacebar -> _wasPressedSpacebar = true\n")
        assertContains(
            code,
            "    override fun onKeyReleased(key: Key) {\n        if (_isIdle) return\n        when (key) {\n            Key.Spacebar -> if (_wasPressedSpacebar) {\n                _wasPressedSpacebar = false\n                onKeyReleasedSpacebar()\n            }\n",
        )
    }

    @Test
    fun aHeldKeyIsAskedAboutEveryFrameWithoutTheTrait() {
        val code = actor(EventDefinition(EventType.KEY_HELD, key = KeyChoice.A, blocks = log), EventDefinition(EventType.KEY_HELD, key = KeyChoice.SPACE, blocks = log))
        assertFalse("KeyboardInputAware" in code)
        assertContains(code, "        if (!_isIdle && keyboardInputManager.isKeyPressed(Key.Spacebar)) whileKeyHeldSpacebar(deltaTimeInMilliseconds)\n        if (!_isIdle && keyboardInputManager.isKeyPressed(Key.A)) whileKeyHeldA(deltaTimeInMilliseconds)\n")
        assertContains(code, "lateinit var keyboardInputManager: KeyboardInputManager")
    }

    @Test
    fun aFamilyWhoseHeldKeyHasNoBlocksStillLooksUpTheKeyboardItsHookAsksAbout() {
        val ship = ActorTypeDefinition(name = "Ship", events = listOf(EventDefinition(EventType.KEY_HELD, key = KeyChoice.A), EventDefinition(EventType.EVERY_FRAME, blocks = log)))
        val fighter = ActorTypeDefinition(name = "Fighter", parent = "Ship")
        val code = ActorTypeCodeGenerator.generateActorType(ship, "com.example.game", listOf("Ship", "Fighter"), actorTypes = listOf(ship, fighter))
        assertContains(code, "if (!_isIdle && keyboardInputManager.isKeyPressed(Key.A)) whileKeyHeldA(deltaTimeInMilliseconds)")
        assertContains(code, "lateinit var keyboardInputManager: KeyboardInputManager")
    }

    @Test
    fun aHeldKeysKotlinBlockHasTheFrameTimeAsEveryFrameDoes() {
        val code = actor(EventDefinition(EventType.KEY_HELD, key = KeyChoice.A, blocks = listOf(BlockDefinition.Kotlin("velocity = velocity * (deltaTimeInMilliseconds / 16f)"))))
        assertContains(code, "    private fun whileKeyHeldA(deltaTimeInMilliseconds: Int) {\n")
    }

    @Test
    fun aKeyWithBothEventsRecordsItsPressAndRunsItsPressedEvent() {
        val code = actor(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = log), EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = log))
        assertContains(code, "            Key.Spacebar -> {\n                _wasPressedSpacebar = true\n                onKeyPressedSpacebar()\n            }\n")
    }

    @Test
    fun anActorABlockRemovedHearsNoKeys() {
        val code = actor(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = log))
        assertContains(code, "    override fun onKeyPressed(key: Key) {\n        if (_isIdle) return\n        if (!stateManager.isRunning.value) return\n")
    }

    @Test
    fun anActorAnEventRemovedRunsNoneOfItsNextEvents() {
        val code = actor(
            EventDefinition(EventType.COLLISION, otherActorType = "Ship", blocks = log),
            EventDefinition(EventType.TIMER_FINISHED, timer = "leave", blocks = log),
            EventDefinition(EventType.EVERY_FRAME, blocks = log),
            EventDefinition(EventType.EDGE_TOUCHED, blocks = log),
        )
        assertContains(code, "        for (index in collidables.indices) {\n            if (_isIdle) return\n")
        assertContains(code, "            onLeaveFinished(deltaTimeInMilliseconds)\n            if (_isIdle) return\n")
        assertContains(code, "        onEveryFrame(deltaTimeInMilliseconds)\n        if (_isIdle) return\n")
    }

    @Test
    fun anActorAnEventRemovedRunsNoneOfItsEventsOfTheSameKind() {
        val log = BlockDefinition.Log("again")
        val code = actor(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RemoveSelf)), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(log)))
        assertContains(code, "        actorManager.remove(this)\n        if (_isIdle) return\n")
        val removed = actor(EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(log)), EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(log)))
        assertFalse("if (_isIdle) return" in removed.substringAfter("fun onRemovedFromScene()"))
    }

    @Test
    fun aHeldKeyWithoutBlocksImportsNothing() {
        val code = actor(EventDefinition(EventType.KEY_HELD, key = KeyChoice.A), EventDefinition(EventType.EVERY_FRAME, blocks = log))
        assertFalse("import androidx.compose.ui.input.key.Key\n" in code)
        assertFalse("whileKeyHeldA" in code)
    }

    @Test
    fun theRemovedEventRunsOnceWhenABlockFirstMarksTheActorRemoved() {
        val code = actor(EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = log))
        assertContains(code, "    var isRemoved = false\n        get() = field || _hasLeft\n        set(value) {\n            val wasRemoved = field\n            field = value\n            if (value && !wasRemoved) {\n                if (!_isWaiting) onRemovedFromScene()\n            }\n        }\n")
        assertFalse("set(value)" in actor(EventDefinition(EventType.REMOVED_FROM_SCENE)))
    }

    @Test
    fun aManagerHearsAboutKeysLetGoOfEvenWhilePausedAndAsksAboutHeldOnesOnlyWhileRunning() {
        val code = manager(EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE, blocks = log), EventDefinition(EventType.KEY_HELD, key = KeyChoice.A, blocks = log))
        assertContains(code, "    override fun onKeyReleased(key: Key) {\n        when (key) {\n            Key.Spacebar -> onKeyReleasedSpacebar()\n")
        assertContains(code, "        actorManager.add(this)\n")
        assertContains(code, "        if (isInSceneEditor || !stateManager.isRunning.value) return\n        if (keyboardInputManager.isKeyPressed(Key.A)) whileKeyHeldA(deltaTimeInMilliseconds)\n")
        assertFalse("onRemovedFromScene" in manager(EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = log)))
    }

    @Test
    fun everyKeyEventUsesTheKeyboard() {
        val game = ManagerTypeDefinition(name = "Game", events = listOf(EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE), EventDefinition(EventType.KEY_HELD, key = KeyChoice.A)))
        assertEquals(
            listOf(PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.KEY_EVENT, "Game", "Spacebar"), PluginUse(KubrikoArtifact.KEYBOARD_INPUT, PluginReason.KEY_EVENT, "Game", "A")),
            PluginUse.of(listOf(game)),
        )
    }
}
