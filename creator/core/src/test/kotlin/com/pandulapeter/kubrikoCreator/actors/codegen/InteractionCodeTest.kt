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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InteractionCodeTest {
    private val player = ActorTypeDefinition("Player", interacts = Interactor())
    private val door = ActorTypeDefinition(
        "Door",
        events = listOf(
            EventDefinition(EventType.OFFER_INTERACTION, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), OfferInteraction(TextValue.Fixed("Open")), BlockDefinition.End)),
            EventDefinition(EventType.INTERACTED_WITH, blocks = listOf(BlockDefinition.RemoveSelf)),
        ),
    )

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = listOf(player, door)) = (listOf(definition) + others.filter { it.name != definition.name }).let { types ->
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = types, knownActorTypeNames = types.map { it.name })
    }

    @Test
    fun anActorOfferingAnInteractionIsAnInteractableHandingItsEventsTheActorThatInteracts() {
        val code = generate(door)
        assertContains(code, "class Door private constructor(state: State) : Batched, Editable<Door>, GeneratedStarts.Startable, GeneratedNamedActor, GeneratedInteraction.Interactable {")
        assertContains(
            code,
            """
            |    override fun _offer(interactor: Actor): Boolean {
            |        if (_isIdle) return false
            |        if (_sceneHold?.isHeld(this) == true) return _isOffered
            |        _isOffered = false
            |        val other = interactor as? Player ?: return false
            |        onOfferInteraction(other)
            |        return _isOffered
            |    }
            """.trimMargin(),
        )
        assertContains(
            code,
            """
            |    private fun onOfferInteraction(other: Player) {
            |        if (KubrikoWiring.random.nextFloat() * 100f < 50f) {
            |            _offeredPrompt = "Open"
            |            _offeredReach = 100f
            |            _isOffered = true
            |            return
            |        }
            |    }
            """.trimMargin(),
        )
        assertContains(code, "    override fun _onInReach(interactor: Actor) = Unit")
        assertContains(
            code,
            """
            |    override fun _onInteractedWith(interactor: Actor) {
            |        if (_isIdle) return
            |        val other = interactor as? Player ?: return
            |        onInteractedWith(other)
            |    }
            """.trimMargin(),
        )
    }

    @Test
    fun theActorThatInteractsKeepsWhatItIsOfferedUpToDateAndInteractsByItsKey() {
        val code = generate(player.copy(interacts = Interactor(KeyChoice.SPACE)))
        assertContains(code, "    private val _interaction = GeneratedInteraction()")
        assertContains(code, "        _interaction.update(this, _actorLists.of<GeneratedInteraction.Interactable>(GeneratedInteraction.KEY))\n        body.position +=")
        assertContains(code, "            Key.Spacebar -> _interaction.interact(this)")
        assertContains(code, "            if (value && !wasRemoved) _interaction.end(this)")
        assertContains(code, "    override fun onRemoved() {\n        _hasLeft = true\n        _interaction.end(this)\n")
        assertFalse("Interactable {" in code, "It offers nothing itself.")
    }

    @Test
    fun aGamepadButtonInteractsAsTheKeyDoesWhileTheGameRuns() {
        val code = generate(player.copy(interacts = Interactor(button = GamepadButtonChoice.SOUTH)))
        assertContains(code, ", KeyboardInputAware, GamepadInputAware")
        assertContains(
            code,
            """
            |    override fun onGamepadButtonPressed(gamepad: com.pandulapeter.kubriko.gamepadInput.GamepadState, button: com.pandulapeter.kubriko.gamepadInput.GamepadButton) {
            |        if (_isIdle) return
            |        if (!stateManager.isRunning.value) return
            |        if (button == com.pandulapeter.kubriko.gamepadInput.GamepadButton.SOUTH) _interaction.interact(this)
            |    }
            """.trimMargin(),
        )
        assertFalse("GamepadInputAware" in generate(player), "Without a button, the game needs no gamepad.")
    }

    @Test
    fun aKeyComposeDoesNotKnowInteractsWithNothingWhileTheActorIsStillOffered() {
        val code = generate(player.copy(interacts = Interactor(KeyChoice("Nope"))))
        assertContains(code, "_interaction.update(")
        assertFalse("interact(this)" in code)
        assertFalse("KeyboardInputAware" in code)
    }

    @Test
    fun withoutAnActorTypeThatInteractsTheEventsHaveNoOtherActor() {
        val code = generate(door, listOf(door))
        assertContains(code, "        onOfferInteraction()\n")
        assertContains(code, "    private fun onInteractedWith() {")
        assertFalse("as? " in code)
    }

    @Test
    fun withoutAnActorTypeThatInteractsABlockReachingTheOtherActorIsAComment() {
        val removing = door.copy(events = door.events + EventDefinition(EventType.IN_REACH, blocks = listOf(BlockDefinition.RemoveOther)))
        val code = generate(removing, listOf(removing))
        assertFalse("other." in code)
        assertContains(code, "    private fun onInReach() {\n        //")
    }

    @Test
    fun theActorThatInteractsReadsThePromptItIsOfferedWhichOthersReadAsNothing() {
        val showing = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetText("prompt", TextValue.Offered)))
        val withPrompt = listOf(PropertyDefinition.Text("prompt"))
        assertContains(generate(player.copy(properties = withPrompt, events = listOf(showing))), "        prompt = _interaction.prompt\n")
        assertContains(generate(door.copy(properties = withPrompt, events = listOf(showing))), "        prompt = \"\"\n")
    }

    @Test
    fun anActorWithoutAnOfferIsNeverOfferedSoItIsNoInteractable() {
        val code = generate(door.copy(events = door.events.filter { it.type != EventType.OFFER_INTERACTION }))
        assertFalse("Interactable" in code)
    }

    @Test
    fun aChildsOfferRunningItsParentsEndsWhereTheParentOffered() {
        val gate = ActorTypeDefinition("Gate", parent = "Door", events = listOf(EventDefinition(EventType.OFFER_INTERACTION, blocks = listOf(BlockDefinition.RunParentEvent, OfferInteraction(TextValue.Fixed("Climb"))))))
        val code = generate(gate, listOf(player, door, gate))
        assertContains(code, "        super.onOfferInteraction(other)\n        if (_isOffered) return\n        _offeredPrompt = \"Climb\"")
    }

    @Test
    fun theInteractionFileIsTheResourceInTheGeneratedPackage() {
        val file = InteractionCode.generate("com.example.game")
        assertTrue(file.startsWith("// Generated by Kubriko Creator"))
        assertContains(file, "\npackage com.example.game.generated\n")
        assertContains(file, "class GeneratedInteraction {")
    }
}
