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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.OtherActor

/**
 * Interacting, through `GeneratedInteraction` (`codegen/GeneratedInteraction.kt` among the resources, which Creator's own
 * tests compile and run). An Actor whose type offers interactions ([EventType.OFFER_INTERACTION]) is one of its
 * `Interactable`s, whose Offer Blocks set what it offers and end its Event, as a rule ends Decide the state's. The Actor that
 * interacts keeps one `GeneratedInteraction`, brought up to date at the end of its update, after its routines, from every
 * `Interactable` of the Scene (one list in `GeneratedActorLists`), and interacts with the one offered when its key is pressed.
 * Its text names nothing of the project's: the classes cast the Actor that interacts to its type themselves.
 */
internal object InteractionCode {
    const val NAME = GeneratedNames.INTERACTION
    private const val INTERFACE = "$NAME.Interactable"
    private const val PROMPT_FIELD = "_offeredPrompt"
    private const val REACH_FIELD = "_offeredReach"
    private const val OFFERED_FIELD = "_isOffered"
    private const val INTERACTOR_PARAMETER = "interactor"

    /**
     * The field of the Actor that interacts holding what it is offered.
     */
    const val FIELD = "_interaction"

    /**
     * The functions of the interaction Events.
     */
    const val OFFER_FUNCTION = "onOfferInteraction"
    const val IN_REACH_FUNCTION = "onInReach"
    const val OUT_OF_REACH_FUNCTION = "onOutOfReach"
    const val INTERACTED_WITH_FUNCTION = "onInteractedWith"

    /**
     * What a Run the parent's Event Block in an Offer an interaction Event adds after the parent's call: the parent's
     * offer ends the Event as the Actor's own would.
     */
    const val OFFERED_PROMPT = "_interaction.prompt"
    const val RETURN_IF_OFFERED = "if ($OFFERED_FIELD) return"

    /**
     * The function of an interaction Event of [type], taking the Actor that interacts as `other` where the project has one.
     */
    fun functionOf(type: EventType, scope: BlockScope): EventFunctions.Function {
        val name = when (type) {
            EventType.OFFER_INTERACTION -> OFFER_FUNCTION
            EventType.IN_REACH -> IN_REACH_FUNCTION
            EventType.OUT_OF_REACH -> OUT_OF_REACH_FUNCTION
            EventType.INTERACTED_WITH -> INTERACTED_WITH_FUNCTION
            else -> throw IllegalArgumentException("A $type Event isn't about interacting.")
        }
        val interactor = scope.interactorType ?: return EventFunctions.Function("$name()", "$name()")
        return EventFunctions.Function("$name(${OtherActor.NAME}: ${scope.classOf(interactor)})", "$name(${OtherActor.NAME})")
    }

    /**
     * An Offer Block: what the Actor offers, then the end of the Event.
     */
    fun offerOf(block: OfferInteraction, scope: BlockScope) = BlockCode(
        listOf(
            "$PROMPT_FIELD = ${TextAndToggleValueCode.text(block.prompt, scope)}",
            "$REACH_FIELD = ${NumberValueCode.float(block.reach, scope)}",
            "$OFFERED_FIELD = true",
            "return",
        ),
    )

    /**
     * The members making the class an `Interactable` ([interfaceName]), for [events] (its family's, in a family's base class),
     * whose functions [callOf] calls, with [overrides] for the interface's members and [visibility] for its own. One
     * that [asksWhetherAwake] offers nothing while it is asleep ([SleepingCode]).
     */
    fun StringBuilder.appendInteractableMembers(events: List<EventDefinition>, scope: BlockScope, callOf: (List<EventDefinition>) -> String?, overrides: String, visibility: String, imports: MutableSet<String>, asksWhetherAwake: Boolean) {
        imports += ACTOR_IMPORT
        val interactor = scope.interactorType?.let(scope::classOf)
        fun callLinesOf(type: EventType, guard: String?): List<String> {
            val call = callOf(events.filter { it.type == type }) ?: return emptyList()
            val cast = if (interactor == null) emptyList() else listOf("val ${OtherActor.NAME} = $INTERACTOR_PARAMETER as? $interactor ?: return${if (type == EventType.OFFER_INTERACTION) " false" else ""}")
            return listOfNotNull(guard) + cast + call
        }
        appendLine()
        appendLine("    /**")
        appendLine("     * What the Actor offers the Actor that interacts on this frame, which its Offer Blocks set.")
        appendLine("     */")
        appendLine("    ${overrides}var $PROMPT_FIELD = \"\"")
        appendLine("    ${overrides}var $REACH_FIELD = 0f")
        appendLine("    $visibility var $OFFERED_FIELD = false")
        appendLine()
        appendLine("    ${overrides}fun _offer($INTERACTOR_PARAMETER: Actor): Boolean {")
        appendLine("        if (${StartsCode.IDLE_FIELD}) return false")
        if (asksWhetherAwake) appendLine("${SleepingCode.GUARD} false")
        // What it offered before stays, so that nobody leaves reach and comes back if that Scene can't be read.
        appendLine("        if (${SceneHoldCode.IS_HELD}) return $OFFERED_FIELD")
        appendLine("        $OFFERED_FIELD = false")
        callLinesOf(EventType.OFFER_INTERACTION, guard = null).forEach { appendLine("        $it") }
        appendLine("        return $OFFERED_FIELD")
        appendLine("    }")
        listOf(
            "_onInReach" to callLinesOf(EventType.IN_REACH, "if (${StartsCode.IDLE_FIELD}) return"),
            // Told even once the Actor was removed, which is one way of leaving reach.
            "_onOutOfReach" to callLinesOf(EventType.OUT_OF_REACH, guard = null),
            "_onInteractedWith" to callLinesOf(EventType.INTERACTED_WITH, "if (${StartsCode.IDLE_FIELD}) return"),
        ).forEach { (function, lines) ->
            appendLine()
            if (lines.isEmpty()) {
                appendLine("    ${overrides}fun $function($INTERACTOR_PARAMETER: Actor) = Unit")
            } else {
                appendLine("    ${overrides}fun $function($INTERACTOR_PARAMETER: Actor) {")
                lines.forEach { appendLine("        $it") }
                appendLine("    }")
            }
        }
    }

    /**
     * The trait making the class an `Interactable`.
     */
    const val TRAIT = INTERFACE

    /**
     * The field of the Actor that interacts.
     */
    fun StringBuilder.appendInteractorField(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * What the Actor is offered to interact with.")
        appendLine("     */")
        appendLine("    $visibility val $FIELD = $NAME()")
    }

    /**
     * The line of the update bringing what the Actor is offered up to date, only for an Actor of [interactorClass] where
     * the class is a family's base class that isn't it ([guard]).
     */
    fun updateLineOf(guard: String?) = "${guardOf(guard)}$FIELD.update(this, ${ActorListsCode.FIELD}.of<$INTERFACE>($NAME.KEY))"

    /**
     * The line interacting with what the Actor is offered.
     */
    fun interactLineOf(guard: String?) = "${guardOf(guard)}$FIELD.interact(this)"

    const val GAMEPAD_PRESSED = "onGamepadButtonPressed"

    /**
     * Interacts when [button] is pressed, after [guards]; the gamepad's types are written in full, since a type of the
     * project may share their names.
     */
    fun StringBuilder.appendButtonDispatch(button: GamepadButtonChoice, guard: String?, guards: List<String>) {
        appendLine()
        appendLine("    override fun $GAMEPAD_PRESSED(gamepad: $GAMEPAD_PACKAGE.GamepadState, button: $GAMEPAD_PACKAGE.GamepadButton) {")
        guards.forEach(::appendLine)
        appendLine("        if (button == $GAMEPAD_PACKAGE.GamepadButton.${button.name}${guard?.let { " && this is $it" }.orEmpty()}) $FIELD.interact(this)")
        appendLine("    }")
    }

    private const val GAMEPAD_PACKAGE = "com.pandulapeter.kubriko.gamepadInput"

    /**
     * The line telling what the Actor is offered that it is going.
     */
    fun endLineOf(guard: String?) = "${guardOf(guard)}$FIELD.end(this)"

    private fun guardOf(guard: String?) = guard?.let { "if (this is $it) " }.orEmpty()

    /**
     * The object's file, in the generated package of [packageName].
     */
    fun generate(packageName: String) = GeneratedFile.fromResource(NAME, packageName)

    private const val ACTOR_IMPORT = "com.pandulapeter.kubriko.actor.Actor"
}
