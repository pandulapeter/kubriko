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
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventCode.TO_EVERYONE
import com.pandulapeter.kubrikoCreator.actors.codegen.CustomEventCode.TO_ONE

/**
 * What `GeneratedScenes` declares to deliver the project's custom Events ([CustomEventCode]): for each, a function sending
 * it at once, which calls the function receiving it of every Manager type receiving it, in the order they are created,
 * then of every Actor receiving it, in the order they were added (or of the Actors of one type, or of one Actor); and, if
 * an Actor's added Event sends it, a queue the next frame sends it from while the game runs, dropping what was sent in a
 * Scene no longer shown.
 * Nothing here allocates, but a queue that has to grow.
 *
 * @param events The custom Events whose code is generated.
 * @param managerReceivers The Manager types receiving each custom Event, by its name, in the order they are created.
 * @param gameOnlyManagers The Manager types the Scene editor doesn't have.
 * @param actorReceivers The classes whose Actors receive each custom Event, by its name: the topmost type's of each
 *   family with a member receiving it, which declares the function every member overrides.
 * @param targetedTypes The Actor types and members of the cast Send Blocks send to the Actors of, with the list of those Actors.
 * @param queuedEvents The custom Events an Actor's added Event sends.
 */
internal class CustomEventDelivery(
    private val events: List<CustomEventDefinition>,
    private val managerReceivers: Map<String, List<String>>,
    private val gameOnlyManagers: Set<String>,
    private val actorReceivers: Map<String, List<String>>,
    private val targetedTypes: Map<String, String>,
    private val queuedEvents: Set<String>,
) {
    val isEmpty: Boolean get() = events.isEmpty()
    private val usesActorLists get() = targetedTypes.values.any { it.startsWith(ActorListsCode.FIELD) }

    /**
     * The imports the members need for the parameters' types.
     */
    val imports: Set<String> get() = CustomEventCode.importsOf(events.flatMap { it.parameters })

    private val receivingManagers = managerReceivers.values.flatten().distinct().sorted()

    /**
     * Appends the members, the queues' lock first if any custom Event is queued.
     */
    fun StringBuilder.appendMembers() {
        if (events.isEmpty()) return
        appendLine()
        receivingManagers.forEach { manager ->
            appendLine(if (manager in gameOnlyManagers) "    private lateinit var ${receivingField(manager)}: $manager" else "    private val ${receivingField(manager)} by manager<$manager>()")
        }
        if (usesActorLists) appendLine("    private lateinit var ${ActorListsCode.FIELD}: ${ActorListsCode.NAME}")
        if (queuedEvents.isNotEmpty()) appendQueueLock()
        events.forEach { event ->
            appendSend(event)
            appendDeliver(event)
            if (event.name in queuedEvents) appendQueue(event)
        }
    }

    /**
     * The lines of `onInitialize` that look up the receivers the Scene editor doesn't have, and the lists of Actors the sends
     * to a type's Actors go through, each after a line break.
     */
    val lookups: String
        get() = receivingManagers.filter { it in gameOnlyManagers }.joinToString("") { "\n        if (!isInSceneEditor) ${receivingField(it)} = kubriko.get($it::class)" } +
            if (!usesActorLists) "" else "\n        ${ActorListsCode.FIELD} = ${ActorListsCode.lookup("kubriko")}"

    /**
     * The lines of `onUpdate` that send what was queued since the last frame, once the game runs.
     */
    fun StringBuilder.appendSendingQueued() {
        events.filter { it.name in queuedEvents }.forEach { appendLine("        if (stateManager.isRunning.value) ${sendQueuedFunction(it.name)}()") }
    }

    /**
     * The lines of a Scene change dropping what the last Scene's Actors queued, each after a line break.
     */
    val clearingQueued: String
        get() = events.filter { it.name in queuedEvents }.joinToString("") { "\n                    ${clearQueuedFunction(it.name)}()" }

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

    private fun StringBuilder.appendDeliver(event: CustomEventDefinition) {
        val arguments = argumentsOf(event)
        val classes = actorReceivers[event.name].orEmpty()
        appendLine()
        appendLine("    private fun ${deliverFunction(event.name)}(_receiver: Actor${typedParametersOf(event)}) {")
        if (classes.isNotEmpty()) {
            appendLine("        when (_receiver) {")
            classes.forEach { appendLine("            is $it -> if (!_receiver.${BlockCodeGenerator.REMOVED_FIELD}) _receiver.${CustomEventCode.handlerName(event.name)}(${arguments.removePrefix(", ")})") }
            appendLine("        }")
        }
        appendLine("    }")
    }

    private fun StringBuilder.appendQueueLock() {
        appendLine()
        appendLine("    private val _queueLock = ${AtomicsCode.PACKAGE}.AtomicInt(0)")
        appendLine()
        appendLine("    /**")
        appendLine("     * Held only for a few array writes, none of which waits, so spinning costs less than a lock.")
        appendLine("     */")
        appendLine("    private inline fun <T> _withQueueLock(action: () -> T): T {")
        appendLine("        while (!_queueLock.compareAndSet(0, 1)) Unit")
        appendLine("        try {")
        appendLine("            return action()")
        appendLine("        } finally {")
        appendLine("            _queueLock.store(0)")
        appendLine("        }")
        appendLine("    }")
    }

    /**
     * A queue of sends of [event], whose columns grow together: the Scene it was sent in, what is sent where, by whom, and
     * each parameter.
     * Delivering it reads from where it got to, so a receiver that throws leaves the sends before it delivered and the
     * rest for the next frame.
     */
    private fun StringBuilder.appendQueue(event: CustomEventDefinition) {
        val queue = queueField(event.name)
        val columns = columnsOf(event)
        appendLine()
        appendLine("    private class ${queueClass(event.name)} {")
        appendLine("        var _count = 0")
        appendLine("        var _read = 0")
        columns.forEach { (name, column) -> appendLine("        var $name = ${column.create}($INITIAL_CAPACITY)") }
        appendLine("    }")
        appendLine()
        appendLine("    private val $queue = ${queueClass(event.name)}()")
        appendLine()
        appendLine("    /**")
        appendLine("     * Sends ${event.name} as [${CustomEventCode.sendFunction(event.name)}] does, at the start of the next frame, if [$SCENE], the Scene")
        appendLine("     * its sender was added in, is still the one shown ([$SCENE_CHANGES]).")
        appendLine("     */")
        appendLine("    fun ${CustomEventCode.queueFunction(event.name)}($SCENE: Int, ${parametersOf(event)}) {")
        appendLine("        if (isInSceneEditor) return")
        appendLine("        _withQueueLock {")
        appendLine("            val _index = $queue._count")
        appendLine("            if (_index == $queue.$SCENE.size) {")
        columns.forEach { (name, _) -> appendLine("                $queue.$name = $queue.$name.copyOf(_index * 2)") }
        appendLine("            }")
        columns.forEach { (name, column) -> appendLine("            $queue.$name[_index] = ${column.store(name)}") }
        appendLine("            $queue._count = _index + 1")
        appendLine("        }")
        appendLine("    }")
        appendLine()
        appendLine("    private fun ${clearQueuedFunction(event.name)}() = _withQueueLock {")
        columns.filter { (_, column) -> column.isReference }.forEach { (name, _) -> appendLine("        $queue.$name.fill(null)") }
        appendLine("        $queue._count = 0")
        appendLine("        $queue._read = 0")
        appendLine("    }")
        appendLine()
        appendLine("    private fun ${sendQueuedFunction(event.name)}() {")
        appendLine("        while (true) {")
        columns.forEach { (name, column) -> appendLine("            var $name: ${column.type} = ${column.empty}") }
        appendLine("            val _isQueued = _withQueueLock {")
        appendLine("                val _index = $queue._read")
        appendLine("                if (_index < $queue._count) {")
        columns.forEach { (name, column) ->
            appendLine("                    $name = ${column.load("$queue.$name[_index]")}")
            if (column.isReference) appendLine("                    $queue.$name[_index] = null")
        }
        appendLine("                    $queue._read = _index + 1")
        appendLine("                    true")
        appendLine("                } else {")
        appendLine("                    $queue._count = 0")
        appendLine("                    $queue._read = 0")
        appendLine("                    false")
        appendLine("                }")
        appendLine("            }")
        appendLine("            if (!_isQueued) return")
        appendLine("            if ($SCENE != $SCENE_CHANGES) continue")
        val values = columns.filter { (name, _) -> name != SCENE }.map { (name, column) -> if (column.isReference && name != ACTOR) "$name!!" else name }
        appendLine("            this.${CustomEventCode.sendFunction(event.name)}(${values.joinToString()})")
        appendLine("        }")
        appendLine("    }")
    }

    /**
     * How a queue keeps one value of a send.
     */
    private class Column(val type: String, val create: String, val empty: String, val isReference: Boolean, val store: (String) -> String = { it }, val load: (String) -> String = { it })

    /**
     * The columns of the queue of [event], named after the send function's parameters.
     */
    private fun columnsOf(event: CustomEventDefinition) = listOf(
        SCENE to Column("Int", "IntArray", "0", isReference = false),
        RECEIVERS to Column("Int", "IntArray", "0", isReference = false),
        ACTOR to Column("Actor?", "arrayOfNulls<Actor>", "null", isReference = true),
    ) + listOfNotNull((SENDER to Column("Actor?", "arrayOfNulls<Actor>", "null", isReference = true)).takeIf { event.hasSender }) +
        event.parameters.map { it.name to columnOf(it) }

    private fun columnOf(parameter: PropertyDefinition) = when (PropertyKind.of(parameter)) {
        PropertyKind.NUMBER -> Column("Float", "FloatArray", "0f", isReference = false)
        PropertyKind.TOGGLE -> Column("Boolean", "BooleanArray", "false", isReference = false)
        PropertyKind.COLOR -> Column("Color", "LongArray", "Color.Unspecified", isReference = false, store = { "$it.value.toLong()" }, load = { "Color($it.toULong())" })
        PropertyKind.KEY -> Column("Key", "LongArray", "Key.Unknown", isReference = false, store = { "$it.keyCode" }, load = { "Key($it)" })
        PropertyKind.TEXT, PropertyKind.ACTOR_TYPE, PropertyKind.SOUND, PropertyKind.MUSIC, PropertyKind.SCENE -> Column("String?", "arrayOfNulls<String>", "null", isReference = true)
        PropertyKind.NUMBER_LIST, PropertyKind.TEXT_LIST, PropertyKind.ACTOR, PropertyKind.PLACE -> throw IllegalArgumentException("${parameter.name} is of a kind no custom Event's parameter can be.")
    }

    private fun parametersOf(event: CustomEventDefinition) = "$RECEIVERS: Int, $ACTOR: Actor?" + typedParametersOf(event)

    private fun typedParametersOf(event: CustomEventDefinition) =
        (listOfNotNull("$SENDER: Actor".takeIf { event.hasSender }) + event.parameters.map { "${it.name}: ${PropertyKind.of(it).kotlinType}" }).joinToString("") { ", $it" }

    private fun argumentsOf(event: CustomEventDefinition) = (listOfNotNull(SENDER.takeIf { event.hasSender }) + event.parameters.map { it.name }).joinToString("") { ", $it" }

    companion object {

        /**
         * The delivery of a project without custom Events.
         */
        val NONE = CustomEventDelivery(emptyList(), emptyMap(), emptySet(), emptyMap(), emptyMap(), emptySet())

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
            val queuedEvents = sends.filter { (type, event, _) -> CustomEvents.isSentNextFrame(event.type, type.kind) }.mapTo(HashSet()) { (_, _, send) -> send.event }
            return CustomEventDelivery(events, managerReceivers, managers.filter { it.kotlinParent != null }.mapTo(HashSet()) { it.name }, actorReceivers, targetedTypes, queuedEvents)
        }

        /**
         * The field `GeneratedScenes` looks a Manager type receiving a custom Event up in: `receivingScore` for `Score`.
         */
        private fun receivingField(manager: String) = "receiving$manager"
        private fun deliverFunction(event: String) = "_deliver$event"
        private fun sendQueuedFunction(event: String) = "_sendQueued$event"
        private fun clearQueuedFunction(event: String) = "_clearQueued$event"
        private fun queueClass(event: String) = "_Queued$event"
        private fun queueField(event: String) = "_queued$event"

        /**
         * The names of what every send function takes before the parameters, which start with an underscore, as no
         * Property name does, so a parameter never clashes with them (or with the locals named so).
         */
        private const val RECEIVERS = "_receivers"
        private const val ACTOR = "_actor"
        private const val SENDER = "_sender"

        /**
         * What a queued send was stamped with: the sender's `sceneChangesWhenAdded`, without which it is dropped.
         */
        private const val SCENE = "_scene"
        private const val SCENE_CHANGES = ScenesCodeGenerator.SCENE_CHANGES_FIELD
        private const val INITIAL_CAPACITY = 4
    }
}
