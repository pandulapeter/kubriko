/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCategories
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import java.util.IdentityHashMap

/**
 * What the type editor is handed besides the type itself: what its Blocks can refer to, what it inherits, and the palette
 * categories of the project's own its custom Blocks can join.
 */
internal data class TypeEditorContext(
    val scope: BlockScope,
    val inheritance: Inheritance,
    val ownCategories: List<String> = emptyList(),
)

/**
 * Makes [TypeEditorContext]s, building their parts again only when what they are made of changes: the types' outlines
 * ([TypeOutline]), the Scenes, and the audio files for the scope, and for the inheritance also the Events of the type's
 * ancestors, what they look like, and the triggers of its own. Typing into a Block changes none of these, so the editor keeps the same scope and
 * inheritance, and a project of hundreds of types isn't built into a family again per keystroke. One is kept per type
 * editor shown, so the types it holds go with the editor. Nothing in the editor validates calls or Sends, so its scope holds
 * no [com.pandulapeter.kubrikoCreator.actors.CustomBlockCalls] or [com.pandulapeter.kubrikoCreator.actors.CustomEventGraph],
 * which would go stale with the Blocks it isn't built again for.
 */
internal class TypeEditorContextCache {
    private var types: List<BlockTypeDefinition>? = null
    private var outlines: List<TypeOutline>? = null
    private var outlinesByDefinition = IdentityHashMap<BlockTypeDefinition, TypeOutline>()
    private var cast: List<CastMemberDefinition> = emptyList()
    private var family: ActorTypeFamily? = null
    private var managerTypes: List<ManagerTypeDefinition> = emptyList()
    private var actorTypesByName: Map<String, ActorTypeDefinition> = emptyMap()
    private var scopeKey: List<Any?>? = null
    private var scope: BlockScope? = null
    private var inheritanceKey: List<Any?>? = null
    private var inheritance: Inheritance? = null
    private var ownCategoriesOf: List<BlockTypeDefinition>? = null
    private var ownCategories: List<String> = emptyList()

    fun contextOf(
        definition: BlockTypeDefinition,
        types: List<BlockTypeDefinition>,
        sceneNames: List<String>,
        audioFiles: AudioFiles?,
        definitions: DefinitionSets = DefinitionSets.EMPTY,
        words: List<KotlinWord> = emptyList(),
    ): TypeEditorContext {
        val cast = definitions[DefinitionKinds.CAST]
        val projectBlocks = definitions[DefinitionKinds.PROJECT_BLOCKS]
        val customEvents = definitions[DefinitionKinds.CUSTOM_EVENTS]
        // Nothing here reads what is said in them, which a keystroke changes.
        val conversations = definitions[DefinitionKinds.CONVERSATIONS].mapNotNull { event -> event.name?.let { it to event.otherActorType } }.toMap()
        val family = familyOf(types, cast)
        val scopeKey = listOf(family, definition.name, sceneNames, audioFiles, projectBlocks, customEvents, conversations, words)
        val scope = scope?.takeIf { scopeKey == this.scopeKey } ?: BlockScope.of(
            definition = definition,
            types = types,
            sceneNames = sceneNames,
            audioFiles = audioFiles,
            family = family,
            projectBlocks = projectBlocks,
            customEvents = customEvents,
            words = words,
        ).copy(managerTypes = managerTypes, conversations = conversations, customBlockCalls = null, customEventGraph = null).also {
            this.scopeKey = scopeKey
            this.scope = it
        }
        val inheritanceKey = listOf(
            family,
            definition.name,
            definition.events.map { it.trigger },
            family.ancestorsOf(definition.name).map { actorTypesByName[it]?.events },
            family.parentOf(definition.name)?.let { family.appearanceOf(it, actorTypesByName::get) },
        )
        val inheritance = inheritance?.takeIf { inheritanceKey == this.inheritanceKey } ?: Inheritance.of(definition, types, family).also {
            this.inheritanceKey = inheritanceKey
            this.inheritance = it
        }
        if (ownCategoriesOf !== types) {
            ownCategoriesOf = types
            ownCategories = CustomBlockCategories.ownCategoriesOf(types)
        }
        return TypeEditorContext(scope, inheritance, ownCategories)
    }

    /**
     * The family of [types]' Actor types and the [cast] of them, the same instance for as long as their outlines stay the same. A definition
     * kept from the last list keeps its outline, so a keystroke outlines only the type it changed. The family and the
     * scope's Manager types are built from the outlines ([TypeOutline.definition]), so what is kept holds no Blocks that
     * go stale.
     */
    private fun familyOf(types: List<BlockTypeDefinition>, cast: List<CastMemberDefinition>): ActorTypeFamily {
        val current = family
        if (current != null && types === this.types && cast == this.cast) return current
        this.types = types
        actorTypesByName = types.filterIsInstance<ActorTypeDefinition>().associateBy { it.name }
        val previousOutlines = outlinesByDefinition
        outlinesByDefinition = IdentityHashMap<BlockTypeDefinition, TypeOutline>(types.size)
        val outlines = types.map { definition -> (previousOutlines[definition] ?: TypeOutline.of(definition)).also { outlinesByDefinition[definition] = it } }
        if (current != null && outlines == this.outlines && cast == this.cast) return current
        this.outlines = outlines
        this.cast = cast
        val definitions = outlines.map(TypeOutline::definition)
        managerTypes = definitions.filterIsInstance<ManagerTypeDefinition>()
        return ActorTypeFamily(definitions.filterIsInstance<ActorTypeDefinition>(), cast).also { family = it }
    }
}
