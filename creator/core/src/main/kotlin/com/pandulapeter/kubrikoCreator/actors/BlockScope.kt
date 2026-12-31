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
 * @param routineNames The routines the type's Blocks may start, with those of its ancestors and descendants for an Actor
 *   type ([routineHoldersOf]).
 * @param stateNames The states of an Actor type, its ancestors' first, which its Blocks can switch to and check.
 * @param carriedActors The Actors the states of an Actor type's family carry, by state, of the project's Actor types.
 * @param customBlocks The custom Blocks the type's Blocks call without naming a Manager type ([customBlocksCalledBy]).
 * @param customBlockCalls What the project's custom Blocks call, where calls are validated, or null where they aren't.
 * @param customBlock The custom Block whose Blocks these are ([forEvent]), or null for an Event's.
 * @param customBlockResult What the custom Block whose Blocks these are works out, if it has a result.
 * @param customBlockName The name of the custom Block whose Blocks these are ([forEvent]), or null for an Event's.
 * @param customEvents The project's custom Events, by name, which Send Blocks send and customEvent Events receive.
 * @param otherActor What the Blocks reach as the other Actor, or null where there is none: the Event's ([forEvent]), or the one
 *   the section around them runs for ([scopesOf]).
 * @param customEventGraph What the project's custom Events send, where Send Blocks are validated, or null where they aren't.
 * @param receivedCustomEvent The custom Event the Event whose Blocks these are receives ([forEvent]), if it receives one.
 * @param eventType The kind of Event whose Blocks these are ([forEvent]), or null where they are no one Event's.
 * @param isAnimated Whether the Actor type's sprite is cut into frames (any member's, in a family, whose base class runs
 *   every member's Blocks), so that the animation Blocks have frames to play.
 * @param goesAround Whether the Actor type's class walks solid Actors around the others (any member's, in a family).
 * @param notesDecidingRule Whether the Actor type's rules note which of them decided the state, which a family's can't where
 *   the base class was changed by hand before it had anything to note it in.
 * @param startsOnFrame Whether the Actor type's Actors start on the game's frame, which a family's don't where the base class was
 *   changed by hand before they did.
 * @param family How the project's Actor types inherit from each other, which says what Properties the other Actor has, or
 *   null where nothing reads one.
 * @param kotlinEvents The functions of the type's hand-written parent it can have Events for.
 * @param isRepeated Whether the Blocks are in a section that may run several times each time their Event does ([scopesOf]).
 * @param isAmongActors Whether the Blocks are in a With Actors section, which goes through its Actors in one frame, so no
 *   Block that takes time ([takesTime]) works there.
 * @param timeWords The full names of the project's hand-written functions whose Blocks take time ([KotlinWord.takingTime]).
 * @param sharedCustomBlocks The project's shared custom Blocks ([ProjectCustomBlocks]), where calls are validated.
 * @param sharedTakingTime The names of the shared custom Blocks that take time ([customBlocksTakingTime]) and that an Actor type calls as
 *   its own, its family declaring none of the name.
 * @param conversations The project's conversations ([Conversations.partnersOf]).
 * @param sections The sections of the conversation whose Blocks these are ([forEvent]), in their order.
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
    val routineNames: List<String> = emptyList(),
    val stateNames: List<String> = emptyList(),
    val carriedActors: Map<String, CarriedActor> = emptyMap(),
    val isAnimated: Boolean = false,
    val goesAround: Boolean = false,
    val notesDecidingRule: Boolean = true,
    val startsOnFrame: Boolean = true,
    val customBlocks: List<CustomBlockSignature> = emptyList(),
    val customBlockCalls: CustomBlockCalls? = null,
    val customBlock: CustomBlockCalls.Key? = null,
    val customBlockResult: CustomBlockResult? = null,
    val customBlockName: String? = null,
    val customEvents: Map<String, CustomEventDefinition> = emptyMap(),
    val otherActor: OtherActor? = null,
    val customEventGraph: CustomEventGraph? = null,
    val receivedCustomEvent: String? = null,
    val eventType: EventType? = null,
    val family: ActorTypeFamily? = null,
    val kotlinEvents: List<KotlinWord> = emptyList(),
    val isRepeated: Boolean = false,
    val isAmongActors: Boolean = false,
    val timeWords: Set<String> = emptySet(),
    val sharedCustomBlocks: List<EventDefinition> = emptyList(),
    val sharedTakingTime: Set<String> = emptySet(),
    val conversations: Map<String, String?> = emptyMap(),
    val sections: List<String> = emptyList(),
) {
    /**
     * The custom Event [event] receives, if it is a customEvent Event naming one of the project's or of the type's hand-written parent.
     */
    public fun customEventOf(event: EventDefinition): CustomEventDefinition? = event.trigger.customEvent?.let(customEvents::get) ?: kotlinEventOf(event)?.asCustomEvent

    /**
     * The function of the type's hand-written parent that [event] runs for, if any.
     */
    public fun kotlinEventOf(event: EventDefinition): KotlinWord? = event.trigger.customEvent?.let { name -> kotlinEvents.firstOrNull { it.qualifiedName == name } }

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
        event.type == EventType.CONVERSATION -> copy(properties = event.locals + properties, otherActor = event.otherActorType?.let(::OtherActor), sections = Conversations.sectionsOf(event.blocks).filter { it.isNotEmpty() })
        event.type == EventType.COLLISION -> copy(properties = event.locals + properties, otherActor = OtherActor(event.otherActorType))
        event.type.isCustomEvent -> customEventOf(event).let { received ->
            copy(
                properties = received?.parameters.orEmpty() + event.locals + properties,
                otherActor = kotlinEventOf(event)?.otherActorIn(family) ?: OtherActor().takeIf { received?.hasSender == true },
                receivedCustomEvent = event.customEvent,
            )
        }
        event.type.isAboutInteraction -> copy(properties = event.locals + properties, otherActor = interactorType?.let(::OtherActor))
        !event.type.isCustomBlock -> (if (event.locals.isEmpty()) this else copy(properties = event.locals + properties)).let { scope ->
            carriedBy(event)?.let { scope.copy(otherActor = OtherActor(it.actorType, it.name)) } ?: scope
        }
        else -> copy(
            properties = event.parameters + event.locals + properties,
            otherActor = event.otherActorType?.let(::OtherActor),
            customBlock = event.name?.let { name -> customBlockCalls?.keyOf(typeName, name) },
            customBlockResult = event.result,
            customBlockName = event.name,
        )
    }

    /**
     * The Actor the state [event] is about or limited to carries, which is its other Actor, unless it has one of its own (a
     * collision Event's).
     */
    public fun carriedBy(event: EventDefinition): CarriedActor? =
        if (event.type == EventType.COLLISION || event.type.isCustomEvent || event.type.isAboutInteraction) null else event.trigger.state?.let(carriedActors::get)

    /**
     * The Actor type that interacts ([ActorTypeFamily.interactorType]), the other Actor of the interaction Events, if it is one
     * of the project's.
     */
    public val interactorType: String? get() = family?.interactorType?.takeIf { it in actorTypeNames }

    /**
     * Whether this type's Actors interact ([Interactor]), so its Blocks may read what they are offered ([TextValue.Offered]).
     */
    public val interacts: Boolean get() = kind == BlockTypeKind.ACTOR && family?.interacts(typeName) == true

    /**
     * The members of the project's cast, by their names, which Blocks name where they name an Actor type.
     */
    public val cast: Map<String, CastMemberDefinition> get() = family?.cast.orEmpty()

    /**
     * What Blocks can name to mean its Actors: every Actor type, then every member of the cast.
     */
    public val actorNames: List<String> get() = if (cast.isEmpty()) actorTypeNames else actorTypeNames + cast.keys.sorted()

    /**
     * Whether the Actor type [use] names is there, or the member of the cast where it can name one.
     */
    public fun hasActorsOf(use: NameUse): Boolean = use.name in actorTypeNames || (use.role.takesCastMember && actorTypeOf(use.name) != null)

    /**
     * The Actor type the Actors called [name] are of: the type of that name itself, or the one the member of the cast called it is
     * of, or null if there is neither.
     */
    public fun actorTypeOf(name: String): String? = if (name in actorTypeNames) name else cast[name]?.actorType?.takeIf { it in actorTypeNames }

    /**
     * The scope of the Blocks in the section of [block], which runs for no Actor, so they have no other one, while its type
     * isn't chosen or it can't run where it is.
     */
    internal fun inSectionOf(block: BlockDefinition.WithActors): BlockScope = copy(otherActor = if (runsFor(block)) OtherActor(actorTypeOf(block.actorType)) else null)

    /**
     * Whether [block] runs for Actors here: its type exists, and it doesn't look for the nearest to a Manager type.
     */
    internal fun runsFor(block: BlockDefinition.WithActors) = actorTypeOf(block.actorType) != null && (block.which != WhichActors.NEAREST || kind == BlockTypeKind.ACTOR)

    /**
     * Whether the other Actor here can be one of [actorType] or inheriting from it.
     */
    public fun canOtherBe(actorType: String): Boolean = otherActor != null && actorType in actorTypeNames &&
        (otherActor.actorType == null || isOtherAlways(actorType) || family?.ancestorsOf(actorType)?.contains(otherActor.actorType) == true)

    /**
     * Whether the other Actor here is always one of [actorType] or inheriting from it.
     */
    internal fun isOtherAlways(actorType: String): Boolean = otherActor?.actorType?.let { it == actorType || family?.ancestorsOf(it)?.contains(actorType) == true } == true

    /**
     * Whether the custom Block [called] has the other Actor it needs, if it needs one, when it is called here.
     */
    public fun hasOtherFor(called: CustomBlockSignature): Boolean = called.otherActorType?.let { it in actorTypeNames && isOtherAlways(it) } != false

    /**
     * The Properties the other Actor here has, or may have if it is of one of the types inheriting from its own, each with
     * the Actor type to name for it.
     */
    public val otherProperties: List<Pair<String, PropertyDefinition>> get() {
        val family = family ?: return emptyList()
        val ancestors = otherActor?.actorType?.let(family::ancestorsOf).orEmpty()
        return actorTypeNames.filter { it !in ancestors && canOtherBe(it) }.sortedBy { it != otherActor?.actorType }.flatMap { actorType ->
            val inherited = if (actorType == otherActor?.actorType) emptyList() else family.parentOf(actorType)?.let(family::propertiesOf).orEmpty().map { it.name }
            family.propertiesOf(actorType).filter { it.name !in inherited }.map { actorType to it }
        }
    }

    /**
     * Whether Blocks can add Actors of [actorType], rather than only of the types that inherit from it.
     */
    public fun canAdd(actorType: String): Boolean = actorTypeOf(actorType)?.let { family?.definitionOf(it) }?.isOnlyParent != true

    /**
     * The Properties [block] can give the Actor it adds values for: those of the type it names, its inherited ones too.
     */
    public fun propertiesOfNew(block: BlockDefinition.AddActor): List<PropertyDefinition> =
        block.actorType.fixedName?.let(::actorTypeOf)?.let { family?.propertiesOf(it) }.orEmpty()

    /**
     * Whether Actors of [actorType] may include the one whose Blocks these are, whose class its children's extend.
     */
    internal fun mayBeThis(actorType: String) = (actorTypeOf(actorType) ?: actorType).let { it == typeName || it in ancestorNames || family?.ancestorsOf(it)?.contains(typeName) == true }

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
     * Whether the type has a parent or children, so its Events are hooks its family's classes override.
     */
    internal val isInFamily: Boolean get() = family?.let { it.parentOf(typeName) != null || it.hasChildren(typeName) } == true

    /**
     * The class Actors of [actorType] (or the member of the cast called it) are instances of, its children's too: its base class if
     * it has children.
     */
    internal fun classOf(actorType: String) = (actorTypeOf(actorType) ?: actorType).let { if (it in baseClassNames) it + BlockTypeNaming.BASE_SUFFIX else it }

    /**
     * The Properties of [manager], or of the type itself if it is null (or names the Manager type being generated), or the
     * other Actor's as one of the Actor type [manager]; null if there is no such Manager type, nor such another Actor.
     */
    public fun propertiesOf(manager: String?): List<PropertyDefinition>? = when {
        isOwn(manager) -> properties
        manager != null && canOtherBe(manager) -> family?.propertiesOf(manager)
        else -> managerTypes.firstOrNull { it.name == manager }?.properties
    }

    public fun hasProperty(reference: PropertyReference): Boolean = propertiesOf(reference.manager)?.any { it.name == reference.name && reference.fits(it) } == true

    /**
     * The field the generated code looks [manager] up in: `scoreManager` for `Score`. No Property can end with `Manager`
     * ([PropertyNaming]), and no Manager type is named after a lookup every type may have (`ViewportManager`), so it
     * clashes with nothing.
     */
    internal fun managerField(manager: String) = managerFieldOf(manager)

    /**
     * The custom Block [call] runs, if it exists and gives what the call reads of it: its result of that kind, if it
     * reads one, which a hand-written property only ever gives.
     */
    public fun customBlockCalledBy(call: CallsCustomBlock): CustomBlockSignature? =
        customBlockOf(call.block, call.manager)?.takeIf { if (call.readsResult == null) it.word?.isProperty != true else it.result == call.readsResult }

    /**
     * The other Manager types whose Properties [references] read, of those that exist, which the generated class looks up.
     */
    internal fun managersReading(references: List<PropertyReference>) = references.mapNotNullTo(HashSet()) { reference ->
        reference.takeIf { hasProperty(it) }?.manager?.let(::managerReached)
    }

    /**
     * [owner] if it is another Manager type, whose Properties and custom Blocks the generated class looks up.
     */
    internal fun managerReached(owner: String?) = owner?.takeUnless { isOwn(it) || it in actorTypeNames }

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
    public fun isOwn(manager: String?): Boolean = manager == null || (kind == BlockTypeKind.MANAGER && manager == typeName)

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
         * The states [definition]'s Blocks can switch to and check: those of its family line ([ActorTypeFamily.statesOf]),
         * named as a state can be.
         */
        internal fun stateNamesOf(definition: ActorTypeDefinition, family: ActorTypeFamily) =
            family.statesOf(definition.name).ifEmpty { definition.states.distinct() }.filter(StateNaming::isValid)

        /**
         * The Actors the states of [definition]'s family carry ([ActorTypeFamily.carriedActorsOf]), those of [actorTypeNames].
         */
        internal fun carriedActorsOf(definition: ActorTypeDefinition, family: ActorTypeFamily, actorTypeNames: Collection<String>) =
            family.carriedActorsOf(definition.name).filterValues { it.actorType in actorTypeNames }

        /**
         * The scope of [definition] in a project with [types], [sceneNames], and [audioFiles], whose Actor types make up
         * [family] (passed in when many scopes of one project are made, since building it costs more than the scope, as are
         * [customBlockCalls] and [customEventGraph], which are of the types with the stand-in of [projectBlocks]), offering an
         * Actor type the project custom Blocks of [projectBlocks] it doesn't declare or inherit one of the name of, and every
         * type the project's [conversations], its [customEvents], and those of its [words] that fit it.
         */
        public fun of(
            definition: BlockTypeDefinition,
            types: List<BlockTypeDefinition>,
            sceneNames: List<String>? = null,
            audioFiles: AudioFiles? = null,
            family: ActorTypeFamily = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>()),
            projectBlocks: List<EventDefinition> = emptyList(),
            conversations: List<EventDefinition> = emptyList(),
            customEvents: List<CustomEventDefinition> = emptyList(),
            words: List<KotlinWord> = emptyList(),
            customBlockCalls: CustomBlockCalls = CustomBlockCalls(types + ProjectCustomBlocks.standIn(projectBlocks), family),
            customEventGraph: CustomEventGraph = CustomEventGraph(types + ProjectCustomBlocks.standIn(projectBlocks), customBlockCalls),
        ): BlockScope {
            val actorTypes = types.filterIsInstance<ActorTypeDefinition>()
            val timeWords = KotlinWord.takingTime(words)
            val sharers = if (definition is ActorTypeDefinition) timerSharersOf(definition.name, types, family).toSet().let { names -> actorTypes.filter { it.name in names } } else listOf(definition)
            return scopeOf(definition, NameList(actorTypes.map { it.name }), types.filterIsInstance<ManagerTypeDefinition>(), sceneNames, audioFiles, family, sharers)
                .copy(
                    customBlocks = customBlocksCalledBy(definition, family).let { declared ->
                        if (definition is ActorTypeDefinition && !definition.isStandIn) declared + ProjectCustomBlocks.signaturesCalledBy(declared, projectBlocks) else declared
                    } + KotlinWord.signaturesCalledBy(definition, family, words),
                    customBlockCalls = customBlockCalls,
                    customEventGraph = customEventGraph,
                    customEvents = customEvents.associateBy { it.name },
                    kotlinEvents = KotlinWord.eventsReceivedBy(definition, family, words),
                    timeWords = timeWords,
                    sharedCustomBlocks = projectBlocks,
                    sharedTakingTime = if (definition is ActorTypeDefinition) ProjectCustomBlocks.takingTimeFor(definition, family, projectBlocks, timeWords) else emptySet(),
                    conversations = Conversations.partnersOf(conversations),
                )
        }

        /**
         * The scope of each of [members], every Actor type of one family of [family], by its name: what [of] makes for each,
         * with what they share worked out once rather than per member.
         */
        public fun ofFamily(
            members: List<ActorTypeDefinition>,
            types: List<BlockTypeDefinition>,
            family: ActorTypeFamily,
            customEvents: List<CustomEventDefinition> = emptyList(),
            words: List<KotlinWord> = emptyList(),
            conversations: Map<String, String?> = emptyMap(),
        ): Map<String, BlockScope> {
            val customEventsByName = customEvents.associateBy { it.name }
            val actorTypeNames = NameList(types.filterIsInstance<ActorTypeDefinition>().map { it.name })
            val managerTypes = types.filterIsInstance<ManagerTypeDefinition>()
            val timeWords = KotlinWord.takingTime(words)
            return members.associate {
                it.name to scopeOf(it, actorTypeNames, managerTypes, sceneNames = null, audioFiles = null, family, members).copy(
                    customBlocks = customBlocksCalledBy(it, family) + KotlinWord.signaturesCalledBy(it, family, words),
                    customEvents = customEventsByName,
                    kotlinEvents = KotlinWord.eventsReceivedBy(it, family, words),
                    timeWords = timeWords,
                    conversations = conversations,
                )
            }
        }

        /**
         * The scope of [definition], whose Timers are those of [sharers], the types sharing them with it, and whose routines
         * are those of the ones holding them for it.
         */
        private fun scopeOf(
            definition: BlockTypeDefinition,
            actorTypeNames: List<String>,
            managerTypes: List<ManagerTypeDefinition>,
            sceneNames: List<String>?,
            audioFiles: AudioFiles?,
            family: ActorTypeFamily,
            sharers: List<BlockTypeDefinition>,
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
            timerNames = sharers.flatMap { it.timerNames }.distinct().sorted(),
            routineNames = family.routineHoldersOf(definition.name).let { holders -> sharers.filter { it.name in holders || it == definition } }.flatMap { it.routineNames }.distinct().sorted(),
            stateNames = if (definition is ActorTypeDefinition) stateNamesOf(definition, family) else emptyList(),
            carriedActors = if (definition is ActorTypeDefinition) carriedActorsOf(definition, family, actorTypeNames) else emptyMap(),
            family = family,
        )
    }
}
