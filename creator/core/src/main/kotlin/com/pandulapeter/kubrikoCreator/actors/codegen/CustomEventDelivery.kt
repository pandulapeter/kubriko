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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventCode.TO_EVERYONE
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventCode.TO_ONE

/**
 * What `GeneratedScenes` declares to deliver the project's custom Events ([CustomEventCode]): for each, a function sending
 * it at once, which calls the function receiving it of every Manager type receiving it, in the order they are created,
 * then of every Actor receiving it, in the order they were added (or of the Actors of one type, or of one Actor). What Actors send as
 * they start goes through another function, which has it wait until all those starting with them have, since one that hasn't hears nothing
 * ([StartsCode]). Every custom Event has one, as classes changed by hand and hand-written ones may call it. Nothing here allocates but that.
 *
 * @param events The custom Events whose code is generated.
 * @param managerReceivers The Manager types receiving each custom Event, by its name, in the order they are created.
 * @param gameOnlyManagers The Manager types the Scene editor doesn't have.
 * @param actorReceivers The classes whose Actors receive each custom Event, by its name: the topmost type's of each
 *   family with a member receiving it, which declares the function every member overrides.
 * @param targetedTypes The Actor types and members of the cast Send Blocks send to the Actors of, with the list of those Actors.
 */
internal class CustomEventDelivery(
    private val events: List<CustomEventDefinition>,
    private val managerReceivers: Map<String, List<String>>,
    private val gameOnlyManagers: Set<String>,
    private val actorReceivers: Map<String, List<String>>,
    private val targetedTypes: Map<String, String>,
) {
    val isEmpty: Boolean get() = events.isEmpty()
    private val usesActorLists get() = targetedTypes.values.any { it.startsWith(ActorListsCode.FIELD) }

    /**
     * The imports the members need for the parameters' types.
     */
    val imports: Set<String> get() = CustomEventCode.importsOf(events.flatMap { it.parameters })

    private val receivingManagers = managerReceivers.values.flatten().distinct().sorted()

    /**
     * Appends the members.
     */
    fun StringBuilder.appendMembers() {
        if (events.isEmpty()) return
        appendLine()
        receivingManagers.forEach { manager ->
            appendLine(if (manager in gameOnlyManagers) "    private lateinit var ${receivingField(manager)}: $manager" else "    private val ${receivingField(manager)} by manager<$manager>()")
        }
        if (usesActorLists) appendLine("    private lateinit var ${ActorListsCode.FIELD}: ${ActorListsCode.NAME}")
        events.forEach { event ->
            appendSend(event)
            appendQueue(event)
            appendDeliver(event)
        }
    }

    /**
     * The lines of `onInitialize` that look up the receivers the Scene editor doesn't have, and the lists of
     * Actors the sends to a type's Actors go through, each after a line break.
     */
    val lookups: String
        get() = receivingManagers.filter { it in gameOnlyManagers }.joinToString("") { "\n        if (!isInSceneEditor) ${receivingField(it)} = kubriko.get($it::class)" } +
            if (!usesActorLists) "" else "\n        ${ActorListsCode.FIELD} = ${ActorListsCode.lookup("kubriko")}"

    /**
     * The constants the receivers are named by.
     */
    fun constants() = listOf("        const val $TO_EVERYONE = 0", "        const val $TO_ONE = 1") +
        targetedTypes.keys.sorted().mapIndexed { index, type -> "        const val ${CustomEventCode.toActorsOf(type)} = ${index + 2}" }

    private fun StringBuilder.appendSend(event: CustomEventDefinition) {
        val arguments = argumentsOf(event)
        appendLine()
        appendLine("    /**")
        appendLine("     * Sends ${event.name} to [_receivers]: [$TO_EVERYONE], [$TO_ONE] (to [_actor]), or the Actors of a type.")
        appendLine("     */")
        appendLine("    fun ${CustomEventCode.sendFunction(event.name)}(${parametersOf(event)}) {")
        appendLine("        if (isInSceneEditor) return")
        appendLine("        if ($STARTS.isStarting) return ${CustomEventCode.queueFunction(event.name)}($SCENE_CHANGES, $RECEIVERS, $ACTOR$arguments)")
        appendLine("        if (_receivers == $TO_ONE) {")
        appendLine("            if (_actor != null) ${deliverFunction(event.name)}(_actor$arguments)")
        appendLine("            return")
        appendLine("        }")
        managerReceivers[event.name].orEmpty().takeIf { it.isNotEmpty() }?.let { managers ->
            appendLine("        if (_receivers == $TO_EVERYONE) {")
            managers.forEach { appendLine("            ${receivingField(it)}.${CustomEventCode.handlerName(event.name)}(${arguments.removePrefix(", ")})") }
            appendLine("        }")
        }
        if (actorReceivers[event.name].isNullOrEmpty()) {
            appendLine("    }")
            return
        }
        if (targetedTypes.isEmpty()) {
            appendLine("        if (_receivers != $TO_EVERYONE) return")
            appendLine("        val _actors = actorManager.allActors.value")
        } else {
            appendLine("        val _actors = when (_receivers) {")
            appendLine("            $TO_EVERYONE -> actorManager.allActors.value")
            targetedTypes.keys.sorted().forEach { type ->
                appendLine("            ${CustomEventCode.toActorsOf(type)} -> ${targetedTypes.getValue(type)}")
            }
            appendLine("            else -> emptyList()")
            appendLine("        }")
        }
        appendLine("        for (_index in _actors.indices) {")
        appendLine("            ${deliverFunction(event.name)}(_actors[_index]$arguments)")
        appendLine("        }")
        appendLine("    }")
    }

    private fun StringBuilder.appendQueue(event: CustomEventDefinition) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Sends ${event.name} as [${CustomEventCode.sendFunction(event.name)}] does, once the Actors being added have started and the game runs, if [$SCENE], the Scene")
        appendLine("     * its sender was added in, is still the one shown ([$SCENE_CHANGES]).")
        appendLine("     */")
        appendLine("    fun ${CustomEventCode.queueFunction(event.name)}($SCENE: Int, ${parametersOf(event)}) {")
        appendLine("        if (isInSceneEditor) return")
        appendLine("        $STARTS.afterStarts { if ($SCENE == $SCENE_CHANGES) ${CustomEventCode.sendFunction(event.name)}($RECEIVERS, $ACTOR${argumentsOf(event)}) }")
        appendLine("    }")
    }

    private fun StringBuilder.appendDeliver(event: CustomEventDefinition) {
        val arguments = argumentsOf(event)
        val classes = actorReceivers[event.name].orEmpty()
        appendLine()
        appendLine("    private fun ${deliverFunction(event.name)}(_receiver: Actor${typedParametersOf(event)}) {")
        if (classes.isNotEmpty()) {
            appendLine("        when (_receiver) {")
            classes.forEach { appendLine("            is $it -> if (!(${StartsCode.isIdle("_receiver")})) _receiver.${CustomEventCode.handlerName(event.name)}(${arguments.removePrefix(", ")})") }
            appendLine("        }")
        }
        appendLine("    }")
    }

    private fun parametersOf(event: CustomEventDefinition) = "$RECEIVERS: Int, $ACTOR: Actor?" + typedParametersOf(event)

    private fun typedParametersOf(event: CustomEventDefinition) =
        (listOfNotNull("$SENDER: Actor".takeIf { event.hasSender }) + event.parameters.map { "${it.name}: ${PropertyKind.of(it).kotlinType}" }).joinToString("") { ", $it" }

    private fun argumentsOf(event: CustomEventDefinition) = (listOfNotNull(SENDER.takeIf { event.hasSender }) + event.parameters.map { it.name }).joinToString("") { ", $it" }

    companion object {

        /**
         * The delivery of a project without custom Events.
         */
        val NONE = CustomEventDelivery(emptyList(), emptyMap(), emptySet(), emptyMap(), emptyMap())

        /**
         * What [types] (the project's, with what [CustomEventCode.withReceivable] leaves of their receiving Events) need
         * `GeneratedScenes` to declare to deliver [customEvents], of which only those whose code is generated count.
         */
        fun of(types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, family: ActorTypeFamily): CustomEventDelivery {
            val events = customEvents.filter(GeneratedCode::isCustomEventGenerated).sortedBy { it.name }
            val names = events.mapTo(HashSet()) { it.name }
            fun receivedBy(type: BlockTypeDefinition) = type.events.filter { it.type.isCustomEvent && it.type.isAvailableIn(type.kind) }.mapNotNull { it.customEvent }.filter { it in names }
            val managers = types.filterIsInstance<ManagerTypeDefinition>()
            val actorTypes = types.filterIsInstance<ActorTypeDefinition>()
            val classOf = { name: String -> if (family.hasChildren(name)) ActorFamilyCodeGenerator.baseNameOf(name) else name }
            val managerReceivers = events.associate { event -> event.name to managers.filter { event.name in receivedBy(it) }.map { it.name } }
            val actorReceivers = events.associate { event ->
                event.name to actorTypes.filter { event.name in receivedBy(it) }.map { classOf(family.rootOf(it.name)) }.distinct().sorted()
            }
            val sends = types.flatMap { type -> type.events.flatMap { event -> event.blocks.filterIsInstance<BlockDefinition.SendEvent>().map { Triple(type, event, it) } } }
                .filter { (_, _, send) -> send.event in names }
            val targetedTypes = sends.mapNotNull { (_, _, send) -> send.actorType?.takeIf { send.to == EventReceivers.ACTORS_OF_TYPE && family.actorTypeOf(it) != null } }
                .distinct().associateWith { name -> classOf(checkNotNull(family.actorTypeOf(name))).let { if (name in family.cast) CastCode.actorsOf(name, it) else ActorListsCode.of(it) } }
            return CustomEventDelivery(events, managerReceivers, managers.filter { it.kotlinParent != null }.mapTo(HashSet()) { it.name }, actorReceivers, targetedTypes)
        }

        /**
         * The field `GeneratedScenes` looks a Manager type receiving a custom Event up in: `receivingScore` for `Score`.
         */
        private fun receivingField(manager: String) = "receiving$manager"
        private fun deliverFunction(event: String) = "_deliver$event"

        /**
         * The names of what every send function takes before the parameters, which start with an underscore, as no
         * Property name does, so a parameter never clashes with them (or with the locals named so).
         */
        private const val RECEIVERS = "_receivers"
        private const val ACTOR = "_actor"
        private const val SENDER = "_sender"

        /**
         * What a queued send is stamped with: the sender's `sceneChangesWhenAdded`.
         */
        private const val SCENE = "_scene"
        private const val SCENE_CHANGES = ScenesCodeGenerator.SCENE_CHANGES_FIELD

        /**
         * The field `GeneratedScenes` keeps what starts the Actors in.
         */
        const val STARTS = "_starts"
    }
}
