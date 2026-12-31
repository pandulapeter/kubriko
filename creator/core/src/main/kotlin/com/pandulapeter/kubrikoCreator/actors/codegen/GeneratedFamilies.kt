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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.sprites.sheetOf

/**
 * What [ActorFamilyCodeGenerator] generates the members of each family of a project from, built once per family the first
 * time one of its members is generated, so that generating every type of a project costs as much as its families' sizes
 * add up to, rather than their squares. Made for one regeneration on one thread, so it isn't safe to share between threads.
 *
 * @param actorTypes Every Actor type of the project.
 * @param managerTypes Every Manager type of the project, whose Properties the Blocks may use.
 * @param collidableActorTypeNames The Actor types that get a collision mask ([PluginManagers.collidableActorTypeNames]).
 * @param navigatingActorTypeNames The Actor types whose Blocks walk solid Actors around the others ([PluginManagers.navigatingActorTypeNames]).
 * @param family The families of [actorTypes].
 * @param spriteSheets How the project's sprites are cut into frames, by their names.
 * @param customEvents The project's custom Events, which the Blocks may send and the Actor types may receive.
 * @param words The project's hand-written functions its Blocks may call.
 * @param kotlinParents The project's hand-written classes its Actor types may extend.
 * @param conversations The project's conversations, whose Blocks reach the Actor types as a Manager type's do.
 * @param olderRoots The topmost types whose class, changed by hand, lacks something.
 */
internal class GeneratedFamilies(
    actorTypes: List<ActorTypeDefinition>,
    managerTypes: List<ManagerTypeDefinition>,
    private val collidableActorTypeNames: Set<String>,
    val family: ActorTypeFamily,
    val spriteSheets: Map<String, SpriteSheet> = emptyMap(),
    val hasResizableMasks: Boolean = true,
    val customEvents: List<CustomEventDefinition> = emptyList(),
    val words: List<KotlinWord> = emptyList(),
    private val kotlinParents: List<KotlinParent> = emptyList(),
    val navigatingActorTypeNames: Set<String> = emptySet(),
    private val olderRoots: OlderRoots = OlderRoots(),
    conversations: List<EventDefinition> = emptyList(),
) {
    private val byName by lazy(LazyThreadSafetyMode.NONE) { actorTypes.associateBy { it.name } }
    private val types by lazy(LazyThreadSafetyMode.NONE) { actorTypes + managerTypes + Conversations.standIn(conversations) }

    /**
     * What Blocks starting a conversation go by ([BlockScope.conversations]).
     */
    val conversations = Conversations.partnersOf(conversations)

    /**
     * The types the Blocks may name: those converted to code have no generated class, and aren't in [family].
     */
    private val nameableTypes by lazy(LazyThreadSafetyMode.NONE) { (actorTypes + managerTypes).filter { it !is ActorTypeDefinition || family.definitionOf(it.name) != null } }
    private val generated = HashMap<String, GeneratedFamily>()

    /**
     * Every Manager type's actorAdded and actorRemoved Events, which every Actor type's features read.
     */
    val watches by lazy(LazyThreadSafetyMode.NONE) { managerTypes.flatMap { ActorWatch.of(it, actorTypeNames) } }

    /**
     * The Actor types the actorCount conditions count, which `GeneratedScenes` keeps the counts of.
     */
    val countedTypes by lazy(LazyThreadSafetyMode.NONE) { ActorCountCode.countedTypesOf(types, actorTypeNames, family) }

    /**
     * The topmost types of the families whose time in their state a Block reads ([TimeInStateCode]).
     */
    val timedFamilies by lazy(LazyThreadSafetyMode.NONE) { TimeInStateCode.timedFamiliesOf(types, family) }

    /**
     * What the project's Blocks do to the other Actors of each type.
     */
    val actedOn by lazy(LazyThreadSafetyMode.NONE) { ActedOnTypes(types, family, customEvents, words) }
    private val actorTypeNames by lazy(LazyThreadSafetyMode.NONE) { actorTypes.map { it.name } }

    /**
     * The hand-written class the generated class of [name] extends, if any.
     */
    fun kotlinParentOf(name: String): KotlinParent? = family.definitionOf(name)?.parent?.let { parent -> kotlinParents.firstOrNull { it.qualifiedName == parent } }

    /**
     * The family [name] belongs to.
     */
    fun of(name: String): GeneratedFamily {
        val root = family.rootOf(name)
        return generated.getOrPut(root) { build(root) }
    }

    private fun build(root: String): GeneratedFamily {
        val members = family.familyOf(root).mapNotNull(byName::get)
        val appearances = members.map { family.appearanceOf(it.name) }
        val isAnimated = appearances.any { spriteSheets.sheetOf(it) != null }
        val scopes = BlockScope.ofFamily(members, nameableTypes, family, customEvents, words, conversations)
            .mapValues { (_, scope) -> scope.copy(isAnimated = isAnimated, goesAround = members.any { it.name in navigatingActorTypeNames }, notesDecidingRule = root !in olderRoots.notingNoRule, startsOnFrame = root !in olderRoots.startingAsAdded) }
        val rootScope = scopes.getValue(root)
        val features = ActorTypeFeatures(
            events = members.flatMap { family.eventsOf(it.name) },
            scope = rootScope,
            bodies = members.mapTo(mutableSetOf()) { MaskBody.of(it, actedOn.actsOn(it.name), family) },
            hasSprite = appearances.any { it.sprite?.let(SpriteFiles::accessorOf) != null },
            isAnimated = isAnimated,
            isCollidableAnyway = members.any { it.name in collidableActorTypeNames },
            containment = SceneContainment.of(members),
            isFamily = ActorClassEmitter.Role.FAMILY_ROOT.isFamily,
            project = this,
            eventScopes = members.map { it.events to scopes.getValue(it.name) },
        )
        return GeneratedFamily(root, rootScope, features, scopes)
    }

    /**
     * One family of Actor types, from its topmost type [root] down.
     *
     * @param scopes The scope of each member, by its name.
     */
    class GeneratedFamily(
        val root: String,
        val rootScope: BlockScope,
        val features: ActorTypeFeatures,
        private val scopes: Map<String, BlockScope>,
    ) {
        /**
         * The scope the Blocks of [name] are generated in, calling the parent's Event through [parentEventCall].
         */
        fun scopeOf(name: String, parentEventCall: String? = null): BlockScope = scopes.getValue(name).copy(parentEventCall = parentEventCall)
    }
}
