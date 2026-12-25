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
 * How a project's Actor types inherit from each other through their `parent`, like GameMaker's parent objects: a child
 * gets its ancestors' Properties and Events, and replaces an Event of theirs with one of its own of the same kind.
 *
 * Built from every Actor type of the project; a `parent` naming no Actor type, or making a cycle, counts as none.
 *
 * @param cast The members of the project's cast, which are of these types.
 */
public class ActorTypeFamily(actorTypes: List<ActorTypeDefinition>, cast: List<CastMemberDefinition> = emptyList()) {
    private val byName = actorTypes.associateBy { it.name }
    private val parents: Map<String, String> = actorTypes.associate { it.name to it.parent }.let { declaredParents ->
        actorTypes.mapNotNull { type ->
            type.parent?.takeIf { it in byName && !isAncestor(type.name, it, declaredParents) }?.let { type.name to it }
        }.toMap()
    }
    private val children: Map<String, List<String>> = parents.entries.groupBy({ it.value }, { it.key }).mapValues { (_, names) -> names.sorted() }
    internal val namesWithChildren: Set<String> = children.keys

    /**
     * The members of the cast the game can have ([CastMembers.playable]), by their names.
     */
    public val cast: Map<String, CastMemberDefinition> by lazy { CastMembers.playable(cast, this) }

    /**
     * The members of the [cast] that are of [actorType] itself, by name.
     */
    internal fun castOf(actorType: String): List<CastMemberDefinition> = cast.values.filter { it.actorType == actorType }.sortedBy { it.name }

    /**
     * [actorTypes] with the names of the members of the [cast] of them: all that names Actors of one of them.
     */
    public fun namesOfActorsOf(actorTypes: Set<String>): Set<String> = actorTypes + cast.values.filter { it.actorType in actorTypes }.map { it.name }

    /**
     * The Actor type the Actors called [name] are of: the type of that name itself, or the one the member of the cast is of, or
     * null for neither.
     */
    public fun actorTypeOf(name: String): String? = if (name in byName) name else cast[name]?.actorType

    /**
     * Every Actor type.
     */
    internal val names: Set<String> get() = byName.keys

    /**
     * The Actor type that interacts ([Interactor]), whose Actors are the other Actor of the interaction Events, or null if
     * none does. A project has one; if a file edited by hand gives several one, the first by name is it.
     */
    public val interactorType: String? = actorTypes.filter { it.interacts != null }.minOfOrNull { it.name }

    /**
     * Whether the Actors of [name] interact: it is the Actor type that does ([interactorType]), or inherits from it.
     */
    public fun interacts(name: String): Boolean = interactorType != null && (name == interactorType || interactorType in ancestorsOf(name))

    public fun parentOf(name: String): String? = parents[name]

    public fun definitionOf(name: String): ActorTypeDefinition? = byName[name]

    /**
     * The ancestors of [name], its parent first.
     */
    public fun ancestorsOf(name: String): List<String> = generateSequence(parents[name]) { parents[it] }.toList()

    public fun childrenOf(name: String): List<String> = children[name].orEmpty()

    /**
     * Every Actor type that inherits from [name], however far down, each child followed by its own descendants.
     */
    public fun descendantsOf(name: String): List<String> = buildList { addDescendantsOf(name) }

    private fun MutableList<String>.addDescendantsOf(name: String) {
        childrenOf(name).forEach { child ->
            add(child)
            addDescendantsOf(child)
        }
    }

    public fun hasChildren(name: String): Boolean = name in namesWithChildren

    /**
     * [name] and every Actor type that inherits from it: what a reference to [name] stands for.
     */
    public fun familyOf(name: String): List<String> = listOf(name) + descendantsOf(name)

    /**
     * The topmost ancestor of [name], or [name] itself.
     */
    public fun rootOf(name: String): String = ancestorsOf(name).lastOrNull() ?: name

    private val customBlocksTakingTime = HashMap<String, LatestTakingTime>()

    /**
     * The custom Blocks of the family of [name] that take time ([customBlocksTakingTime]) where [timeWords] and the shared custom
     * Blocks [sharedTakingTime] do, worked out once per family and what takes time.
     */
    internal fun customBlocksTakingTimeOf(name: String, timeWords: Set<String>, sharedTakingTime: Set<String> = emptySet()): Set<String> = rootOf(name).let { root ->
        synchronized(customBlocksTakingTime) { customBlocksTakingTime.getOrPut(root, ::LatestTakingTime) }
            .of(timeWords, sharedTakingTime) { customBlocksTakingTime(familyOf(root).mapNotNull(byName::get), timeWords, sharedTakingTime) }
    }

    /**
     * The Properties of [name]: its ancestors' (the topmost one's first), with the initial values the nearest one that
     * names them again gives them, then its own new ones.
     */
    public fun propertiesOf(name: String): List<PropertyDefinition> {
        val chain = (ancestorsOf(name).reversed() + name).mapNotNull(byName::get)
        val properties = LinkedHashMap<String, PropertyDefinition>()
        chain.forEach { type ->
            type.properties.forEach { property ->
                val inherited = properties[property.name]
                if (inherited == null || PropertyKind.of(inherited) == PropertyKind.of(property)) properties[property.name] = property
            }
        }
        return properties.values.toList()
    }

    /**
     * The states [name]'s Actors can be in: its ancestors' (the topmost one's first), then its own new ones. Its Actors
     * start in the first.
     */
    public fun statesOf(name: String): List<String> = (ancestorsOf(name).reversed() + name).flatMap { byName[it]?.states.orEmpty() }.distinct()

    /**
     * The states of every type of [name]'s family, from its topmost type down: what the family's base class declares.
     */
    public fun familyStatesOf(name: String): List<String> = familyOf(rootOf(name)).flatMap(::statesOf).distinct()

    /**
     * The Actors the states of [name]'s family carry, by state: one family has one state of a name, so the first type
     * from its topmost one down that says what a state carries says it for every type.
     */
    public fun carriedActorsOf(name: String): Map<String, CarriedActor> {
        val states = familyStatesOf(name).toSet()
        return familyOf(rootOf(name)).flatMap { byName[it]?.carriedActors.orEmpty() }.filter { it.state in states }.distinctBy { it.state }.associateBy { it.state }
    }

    /**
     * The groups of rules of [name]'s Decide the state Events ([EventDefinition.group]), in the order its Actors read them:
     * its ancestors', the topmost one's first, then each type's new ones in the order of its Events.
     */
    public fun ruleGroupsOf(name: String): List<String?> = (ancestorsOf(name).reversed() + name).fold(emptyList()) { groups, type ->
        groups + byName[type]?.events.orEmpty().filter { it.type == EventType.DECIDE_STATE }.map { it.trigger.group }.distinct().filter { it !in groups }
    }

    /**
     * How the Actors of [name] look: each part as the nearest type of its family line that sets it says, going by
     * [definitionOf], for a family kept while only what its types look like changes.
     */
    public fun appearanceOf(name: String, definitionOf: (String) -> ActorTypeDefinition? = byName::get): ActorAppearance =
        (ancestorsOf(name).reversed() + name).mapNotNull(definitionOf).fold(ActorAppearance(), ActorAppearance::with)

    /**
     * Whether the Actors of [name] are solid ([ActorTypeDefinition.isSolid]), as the nearest type of its family line that
     * says so has it.
     */
    public fun isSolid(name: String): Boolean = (listOf(name) + ancestorsOf(name)).firstNotNullOfOrNull { byName[it]?.isSolid } == true

    /**
     * Whether the Actors of [name] sleep far off screen ([ActorTypeDefinition.sleepsFarAway]), as the nearest type of its
     * family line that says so has it.
     */
    public fun sleepsFarAway(name: String): Boolean = (listOf(name) + ancestorsOf(name)).firstNotNullOfOrNull { byName[it]?.sleepsFarAway } == true

    /**
     * Whether the Actors of [name] stay when the Scene changes ([ActorTypeDefinition.staysBetweenScenes]), as the nearest type of its
     * family line that says so has it.
     */
    public fun staysBetweenScenes(name: String): Boolean = (listOf(name) + ancestorsOf(name)).firstNotNullOfOrNull { byName[it]?.staysBetweenScenes } == true

    /**
     * The type of [name]'s family line that declares its Property [property]: the topmost one naming it with its kind.
     */
    public fun declarerOf(name: String, property: String): String? {
        val kind = propertiesOf(name).firstOrNull { it.name == property }?.let(PropertyKind::of) ?: return null
        return (ancestorsOf(name).reversed() + name).firstOrNull { type -> byName[type]?.properties?.any { it.name == property && PropertyKind.of(it) == kind } == true }
    }

    /**
     * The Events [name]'s Actors react to: its own, and each of its ancestors' that none nearer to it replaces.
     */
    public fun eventsOf(name: String): List<EventDefinition> = eventsOf(name, byName::get)

    /**
     * The Events [name]'s Actors react to ([eventsOf]), with each type's own Events as [definitionOf] gives them rather
     * than as this family was built with, for a family kept while only Events and Blocks change.
     */
    public fun eventsOf(name: String, definitionOf: (String) -> ActorTypeDefinition?): List<EventDefinition> {
        val own = definitionOf(name)?.events.orEmpty()
        val inherited = parents[name]?.let { eventsOf(it, definitionOf) }.orEmpty().filter { event -> own.none { it.replaces(event) } }
        return inherited + own
    }

    public companion object {

        /**
         * Whether [ancestor] is [name] or one of its ancestors, going by [parents] (each type's parent, if any).
         */
        public fun isAncestor(ancestor: String, name: String, parents: Map<String, String?>): Boolean {
            val visited = mutableSetOf<String>()
            var current: String? = name
            while (current != null && visited.add(current)) {
                if (current == ancestor) return true
                current = parents[current]
            }
            return false
        }

        /**
         * Whether [this] Event takes the place of [other], an ancestor's: the same [EventDefinition.trigger].
         */
        public fun EventDefinition.replaces(other: EventDefinition): Boolean = trigger == other.trigger
    }
}
