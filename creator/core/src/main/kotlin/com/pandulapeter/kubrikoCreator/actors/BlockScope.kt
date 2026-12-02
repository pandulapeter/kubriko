/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * What the Blocks of the block-built type [typeName] can refer to when they are generated: its own Properties, and the
 * other types of the project. References to anything else become comments, so that the generated code always compiles.
 *
 * @param actorTypeNames Every Actor type of the project.
 * @param managerTypes Every Manager type of the project.
 * @param sceneNames Every Scene of the project, or null where they aren't known (the generated code loads Scenes by
 *   name, and reports a missing one while the game runs).
 * @param audioFiles The sounds and music of the project, or null where they aren't known.
 * @param baseClassNames The Actor types with children, whose Actors (and their children's) are instances of a base class.
 * @param ancestorNames The Actor type's ancestors, its parent first.
 * @param parentEventCall How the code of the Event being generated runs its parent's Event, or null where there is none.
 * @param timerNames The Timers the type uses, with those of its whole family for an Actor type, since they share them.
 * @param customBlocks The custom Blocks the type's Blocks call without naming a Manager type ([customBlocksCalledBy]).
 * @param customBlockCalls What the project's custom Blocks call, where calls are validated, or null where they aren't.
 * @param customBlock The custom Block whose Blocks these are ([forEvent]), or null for an Event's.
 * @param customBlockResult What the custom Block whose Blocks these are works out, if it has a result.
 * @param customEvents The project's custom Events, by name, which Send Blocks send and customEvent Events receive.
 * @param otherActor What the Blocks reach as the other Actor ([OtherActor]), or null in an Event that knows none ([forEvent]).
 * @param customEventGraph What the project's custom Events send, where Send Blocks are validated, or null where they aren't.
 * @param receivedCustomEvent The custom Event the Event whose Blocks these are receives ([forEvent]), if it receives one.
 * @param eventType The kind of Event whose Blocks these are ([forEvent]), or null where they are no one Event's.
 * @param isAnimated Whether the Actor type's sprite is cut into frames (any member's, in a family, whose base class runs
 *   every member's Blocks), so that the animation Blocks have frames to play.
 */
public data class BlockScope(
    val typeName: String,
    val kind: BlockTypeKind = BlockTypeKind.ACTOR,
    val properties: List<PropertyDefinition> = emptyList(),
    val actorTypeNames: List<String> = listOf(typeName),
    val managerTypes: List<ManagerTypeDefinition> = emptyList(),
    val sceneNames: List<String>? = null,
    val audioFiles: AudioFiles? = null,
    val baseClassNames: Set<String> = emptySet(),
    val ancestorNames: List<String> = emptyList(),
    val parentEventCall: String? = null,
    val timerNames: List<String> = emptyList(),
    val isAnimated: Boolean = false,
    val customBlocks: List<CustomBlockSignature> = emptyList(),
    val customBlockCalls: CustomBlockCalls? = null,
    val customBlock: CustomBlockCalls.Key? = null,
    val customBlockResult: CustomBlockResult? = null,
    val customEvents: Map<String, CustomEventDefinition> = emptyMap(),
    val otherActor: OtherActor? = null,
    val customEventGraph: CustomEventGraph? = null,
    val receivedCustomEvent: String? = null,
    val eventType: EventType? = null,
) {
    /**
     * The other Actor an Event's Blocks reach as `other`: the one collided with, whose class is known, or the sender of a
     * custom Event, which may be any Actor.
     */
    public enum class OtherActor {
        COLLIDED,
        SENDER,
    }

    /**
     * The custom Event [event] receives, if it is a customEvent Event naming one of the project's.
     */
    public fun customEventOf(event: EventDefinition): CustomEventDefinition? = event.trigger.customEvent?.let(customEvents::get)

    /**
     * The custom Block a call names: one of [manager]'s, or of the type itself (its own, or one it inherits) if it is null
     * or names the Manager type being generated; null if there is no such custom Block.
     */
    public fun customBlockOf(name: String, manager: String?): CustomBlockSignature? = if (isOwn(manager)) {
        customBlocks.firstOrNull { it.name == name }
    } else {
        managerTypes.firstOrNull { it.name == manager }?.let(::signaturesOf)?.firstOrNull { it.name == name }
    }

    /**
     * The scope the Blocks of [event] run in, knowing its [eventType]: a custom Block's parameters and every Event's local
     * values are values they read and change as they read the type's Properties, and come first, as a Kotlin parameter or
     * local hides a property of the same name.
     */
    public fun forEvent(event: EventDefinition): BlockScope = withEventsValues(event).let { scope -> if (scope.eventType == event.type) scope else scope.copy(eventType = event.type) }

    private fun withEventsValues(event: EventDefinition): BlockScope = when {
        event.type == EventType.COLLISION -> copy(properties = event.locals + properties, otherActor = OtherActor.COLLIDED)
        event.type.isCustomEvent -> customEventOf(event).let { received ->
            copy(
                properties = received?.parameters.orEmpty() + event.locals + properties,
                otherActor = OtherActor.SENDER.takeIf { received?.hasSender == true },
                receivedCustomEvent = event.customEvent,
            )
        }
        !event.type.isCustomBlock -> if (event.locals.isEmpty()) this else copy(properties = event.locals + properties)
        else -> copy(
            properties = event.parameters + event.locals + properties,
            customBlock = event.name?.let { name -> customBlockCalls?.keyOf(typeName, name) },
            customBlockResult = event.result,
        )
    }

    /**
     * Whether sending [sent] at once from these Blocks would make a custom Event they run for lead back to itself
     * ([CustomEventGraph.wouldLoop]): the one their Event receives, or each one whose receivers run their custom Block.
     */
    public fun wouldLoop(sent: Collection<String>): Boolean {
        val graph = customEventGraph ?: return false
        val running = receivedCustomEvent?.let(::setOf) ?: customBlock?.let(graph::receivedRunning) ?: return false
        return running.isNotEmpty() && graph.wouldLoop(running, sent)
    }

    /**
     * Whether calling [called] from these Blocks would run the custom Block they belong to again from inside itself.
     */
    public fun wouldRecurse(called: CustomBlockCalls.Key): Boolean = customBlock != null && customBlockCalls?.reaches(called, customBlock) == true

    /**
     * The class Actors of [actorType] are instances of, its children's too: its base class if it has children.
     */
    internal fun classOf(actorType: String) = if (actorType in baseClassNames) actorType + BlockTypeNaming.BASE_SUFFIX else actorType

    /**
     * The Properties of [manager], or of the type itself if it is null (or names the Manager type being generated), or
     * null if there is no such Manager type.
     */
    public fun propertiesOf(manager: String?): List<PropertyDefinition>? = if (isOwn(manager)) properties else managerTypes.firstOrNull { it.name == manager }?.properties

    public fun hasProperty(reference: PropertyReference): Boolean = propertiesOf(reference.manager)?.any { it.name == reference.name && PropertyKind.of(it) == reference.kind } == true

    /**
     * How the generated code reaches the Properties of [manager]: `this` for the type's own, otherwise the field it looks
     * the Manager up in ([managerField]).
     */
    internal fun ownerOf(manager: String?) = if (isOwn(manager)) "this" else managerField(checkNotNull(manager))

    /**
     * The field the generated code looks [manager] up in: `scoreManager` for `Score`. No Property can end with `Manager`
     * ([PropertyNaming]), and no Manager type is named after a lookup every type may have (`ViewportManager`), so it
     * clashes with nothing.
     */
    internal fun managerField(manager: String) = managerFieldOf(manager)

    /**
     * The custom Block [call] runs, if it exists and gives what the call reads of it: its result of that kind, if it
     * reads one.
     */
    public fun customBlockCalledBy(call: CallsCustomBlock): CustomBlockSignature? =
        customBlockOf(call.block, call.manager)?.takeIf { call.readsResult == null || it.result == call.readsResult }

    /**
     * The other Manager types whose Properties [references] read, of those that exist, which the generated class looks up.
     */
    internal fun managersReading(references: List<PropertyReference>) = references.mapNotNullTo(HashSet()) { reference ->
        reference.takeIf { hasProperty(it) }?.manager?.takeUnless(::isOwn)
    }

    /**
     * The other Manager types that [kotlinUi] names by their field, which the generated class has to look up.
     */
    internal fun managersNamedIn(kotlinUi: KotlinUi?) = kotlinUi?.let { ui -> managerTypes.map { it.name }.filter { !isOwn(it) && ui.names(managerField(it)) } }.orEmpty()

    /**
     * Whether the placeholder names a Property that exists, of any kind.
     */
    public fun hasProperty(placeholder: PropertyPlaceholders.Placeholder): Boolean = propertyOf(placeholder) != null

    internal fun propertyOf(placeholder: PropertyPlaceholders.Placeholder) = propertiesOf(placeholder.manager)?.firstOrNull { it.name == placeholder.name }

    /**
     * Whether the Properties of [manager] are the type's own: it is null, or names the Manager type being generated.
     */
    internal fun isOwn(manager: String?) = manager == null || (kind == BlockTypeKind.MANAGER && manager == typeName)

    public companion object {

        /**
         * The field generated code, and so a Kotlin Block, reaches the Manager type [manager] through ([managerField]).
         */
        public fun managerFieldOf(manager: String): String = manager.replaceFirstChar { it.lowercase() } + MANAGER_FIELD_SUFFIX

        /**
         * What the field a type looks another Manager type up in ends with, after the Manager type's name.
         */
        internal const val MANAGER_FIELD_SUFFIX = "Manager"

        /**
         * The scope of [definition] in a project with [types], [sceneNames], and [audioFiles], whose Actor types make up
         * [family] (passed in when many scopes of one project are made, since building it costs more than the scope), offering an
         * Actor type the project custom Blocks of [projectBlocks] it doesn't declare or inherit one of the name of, and every
         * type the project's [customEvents].
         */
        public fun of(
            definition: BlockTypeDefinition,
            types: List<BlockTypeDefinition>,
            sceneNames: List<String>? = null,
            audioFiles: AudioFiles? = null,
            family: ActorTypeFamily = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>()),
            projectBlocks: List<EventDefinition> = emptyList(),
            customEvents: List<CustomEventDefinition> = emptyList(),
        ): BlockScope {
            val actorTypes = types.filterIsInstance<ActorTypeDefinition>()
            val timerNames = if (definition is ActorTypeDefinition) {
                val sharers = timerSharersOf(definition.name, types, family).toSet()
                actorTypes.filter { it.name in sharers }.flatMap { it.timerNames }
            } else {
                definition.timerNames
            }
            return scopeOf(definition, actorTypes.map { it.name }, types.filterIsInstance<ManagerTypeDefinition>(), sceneNames, audioFiles, family, timerNames)
                .copy(
                    customBlocks = customBlocksCalledBy(definition, family).let { declared ->
                        if (definition is ActorTypeDefinition && definition.name != ProjectCustomBlocks.TYPE_NAME) declared + ProjectCustomBlocks.signaturesCalledBy(declared, projectBlocks) else declared
                    },
                    customBlockCalls = CustomBlockCalls(types + ProjectCustomBlocks.standIn(projectBlocks), family),
                    customEvents = customEvents.associateBy { it.name },
                ).let { scope ->
                    scope.copy(customEventGraph = CustomEventGraph(types + ProjectCustomBlocks.standIn(projectBlocks), checkNotNull(scope.customBlockCalls)))
                }
        }

        /**
         * The scope of each of [members], every Actor type of one family of [family], by its name: what [of] makes for each,
         * with what they share worked out once rather than per member.
         */
        internal fun ofFamily(
            members: List<ActorTypeDefinition>,
            types: List<BlockTypeDefinition>,
            family: ActorTypeFamily,
            customEvents: List<CustomEventDefinition> = emptyList(),
        ): Map<String, BlockScope> {
            val customEventsByName = customEvents.associateBy { it.name }
            val actorTypeNames = types.filterIsInstance<ActorTypeDefinition>().map { it.name }
            val managerTypes = types.filterIsInstance<ManagerTypeDefinition>()
            val timerNames = members.flatMap { it.timerNames }
            return members.associate { it.name to scopeOf(it, actorTypeNames, managerTypes, sceneNames = null, audioFiles = null, family, timerNames).copy(customBlocks = customBlocksCalledBy(it, family), customEvents = customEventsByName) }
        }

        private fun scopeOf(
            definition: BlockTypeDefinition,
            actorTypeNames: List<String>,
            managerTypes: List<ManagerTypeDefinition>,
            sceneNames: List<String>?,
            audioFiles: AudioFiles?,
            family: ActorTypeFamily,
            timerNames: List<String>,
        ) = BlockScope(
            typeName = definition.name,
            kind = definition.kind,
            properties = if (definition is ActorTypeDefinition) family.propertiesOf(definition.name).ifEmpty { definition.properties } else definition.properties,
            actorTypeNames = actorTypeNames,
            managerTypes = managerTypes,
            sceneNames = sceneNames,
            audioFiles = audioFiles,
            baseClassNames = family.namesWithChildren,
            ancestorNames = family.ancestorsOf(definition.name),
            timerNames = timerNames.distinct().sorted(),
        )
    }
}
