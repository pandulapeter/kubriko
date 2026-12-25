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

import com.pandulapeter.kubrikoCreator.actors.ActorNames
import com.pandulapeter.kubrikoCreator.actors.CastMembers
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * The functions of the registry with which a game's own code creates Actors by the name of their type and reads them back, for
 * one that keeps its Actors in records of its own rather than in Scenes. Nothing else generated calls them.
 */
internal object ActorCreationCode {
    private const val START_FUNCTION = "_startIn"
    private const val POSITION = "com.pandulapeter.kubriko.types.SceneOffset"
    private const val CAST_NOTE = "\n     *\n" +
        "     * The name of a member of the cast creates that one, with its own values for what [values] leaves out. Whether one the\n" +
        "     * game removes is gone for good is the game's to say, with [${CastCode.NAME}.setGone]."

    /**
     * A type whose Actors can be created.
     *
     * @param stateClass The class declaring the constants of its [states], or null without any.
     * @param cast The names of the members of the cast that are of it, which create one each.
     * @param carryingStates Those of its [states] that carry an Actor, which no Actor can start in.
     */
    data class CreatedType(
        val name: String,
        val properties: List<PropertyDefinition>,
        val stateClass: String?,
        val states: List<String>,
        val carryingStates: Set<String>,
        val cast: List<String>,
    )

    /**
     * The types of [project] whose Actors can be created, leaving out those that are only parents, and those whose class or
     * one it extends is among [changedByHand]: it may lack what its type got since, and naming that would keep the game from
     * compiling.
     */
    fun typesOf(project: GeneratedFamilies, changedByHand: Set<String>): List<CreatedType> {
        val family = project.family
        return family.names
            .filter { name -> family.definitionOf(name)?.isOnlyParent == false && name !in changedByHand && family.ancestorsOf(name).none { it in changedByHand } }
            .sorted()
            .map { name ->
                val root = family.rootOf(name)
                val scope = project.of(root).rootScope
                val states = family.statesOf(name).filter(StateNaming::isValid)
                CreatedType(name, family.propertiesOf(name), scope.classOf(root).takeIf { states.isNotEmpty() }, states, states.filterTo(HashSet()) { it in scope.carriedActors }, family.castOf(name).map { it.name })
            }
    }

    /**
     * The function of a class with states that [appendFunctions] has its Actors start in another one with.
     */
    fun StringBuilder.appendStartFunction() {
        appendLine()
        appendLine("    /**")
        appendLine("     * Has the Actor start in [state] instead of the first one, called before it is added to the game.")
        appendLine("     */")
        appendLine("    fun $START_FUNCTION(state: Int) {")
        appendLine("        ${StateNaming.CURRENT_STATE_FIELD} = state")
        appendLine("    }")
    }

    fun StringBuilder.appendFunctions(types: List<CreatedType>) {
        val castNote = if (types.any { it.cast.isNotEmpty() }) CAST_NOTE else ""
        appendLine(
            """
            |
            |    /**
            |     * What [create] and [valuesOf] call an Actor's position (a SceneOffset), its state (its name), and its own name, which no
            |     * Property is called.
            |     */
            |    const val POSITION = "body.position"
            |    const val STATE = "state"
            |    const val ACTOR_NAME = "${ActorNames.PROPERTY}"
            |
            |    /**
            |     * A new Actor of the Actor type called [name], for the game to add to its `ActorManager`, or null if there is no such type.
            |     * It starts with [values], by the names of its Properties, [POSITION], [STATE], and [ACTOR_NAME], and with what a new Actor
            |     * has for the rest. A number can be of any kind, a color is a Compose Color, and a list is a List of numbers or texts.
            |     *
            |     * A value of the wrong kind makes it null too. One the type has nothing for, as in a save from before a Property or a
            |     * state was deleted, is left out. Each is logged once rather than thrown, since the game is running. An Actor can't start in a
            |     * state that carries another one, so it starts in the first instead, and every state's routine starts from its beginning.
            |     *
            |     * This is for where the game adds Actors, never for every frame, since it allocates. A type whose class was changed by hand,
            |     * or whose parent's was, can't be created.$castNote
            |     */
            |    fun create(name: String, values: Map<String, Any> = emptyMap()): Actor? = when (name) {
            """.trimMargin(),
        )
        types.forEach { appendCreation(it) }
        appendLine(
            """
            |        else -> null.also { _logOnce("There is no Actor type called \"${'$'}name\" to create.") }
            |    }
            |
            |    /**
            |     * The name of the Actor type [actor] is of, for [create], or null if it is of none that can be created.
            |     */
            |    fun nameOf(actor: Actor): String? = when (actor) {
            """.trimMargin(),
        )
        types.forEach { appendLine("        is ${it.name} -> ${if (it.cast.isEmpty()) stringLiteral(it.name) else "actor.${CastMembers.PROPERTY}.ifEmpty { ${stringLiteral(it.name)} }"}") }
        appendLine(
            """
            |        else -> null
            |    }
            |
            |    /**
            |     * The Properties, position, state, and name [actor] has now, with which [create] makes one like it, or null if [nameOf]
            |     * is. How far its routine and its Timers got isn't among them. This allocates, so it isn't for every frame either.
            |     */
            |    fun valuesOf(actor: Actor): Map<String, Any>? = when (actor) {
            """.trimMargin(),
        )
        types.forEach { appendValues(it) }
        appendLine(
            """
            |        else -> null
            |    }
            |
            |    /**
            |     * Creates the Actor, whose values [set] sets one by one, returning null for one of the wrong kind.
            |     */
            |    private fun <T> _create(name: String, metadata: EditableMetadata<T>, values: Map<String, Any>, set: (actor: T, key: String, value: Any) -> Unit?): Actor? where T : com.pandulapeter.kubriko.sceneEditor.Editable<T>, T : Actor {
            |        val position = values[POSITION] ?: $POSITION.Zero
            |        val actor = if (position is $POSITION) metadata.instantiate(position).restore() else null
            |        val wrong = if (actor == null) POSITION else values.keys.firstOrNull { it != POSITION && set(actor, it, values.getValue(it)) == null }
            |        if (wrong == null) return actor
            |        _logOnce("${'$'}name can't be created, since the value of its \"${'$'}wrong\" is of the wrong kind.")
            |        return null
            |    }
            |
            |    private fun _leaveOut(name: String, value: String) = _logOnce("${'$'}name has no \"${'$'}value\", which is left out.")
            |
            |    private fun _numberOf(value: Any?): Float? = (value as? kotlin.Number)?.toFloat()
            |
            |    private fun _numbersOf(value: Any): List<Float>? = (value as? List<*>)?.map { _numberOf(it) ?: return null }
            |
            |    private fun _textsOf(value: Any): List<String>? = (value as? List<*>)?.map { it as? String ?: return null }
            |
            |    @kotlin.concurrent.Volatile
            |    private var _logged = emptySet<String>()
            |
            |    private fun _logOnce(message: String) {
            |        if (message in _logged) return
            |        _logged = _logged + message
            |        com.pandulapeter.kubriko.logger.Logger.log(message = message, source = "${ActorTypeCodeGenerator.REGISTRY_NAME}")
            |        println("[${ActorTypeCodeGenerator.REGISTRY_NAME}] ${'$'}message")
            |    }
            """.trimMargin(),
        )
    }

    private fun StringBuilder.appendCreation(type: CreatedType) {
        if (type.cast.isEmpty()) {
            appendLine("        ${stringLiteral(type.name)} -> _create(name, ${type.name}.metadata, values) { actor, key, value ->")
        } else {
            appendLine("        ${(listOf(type.name) + type.cast).joinToString { stringLiteral(it) }} -> _create(")
            appendLine("            name,")
            appendLine("            when (name) {")
            type.cast.forEach { appendLine("                ${stringLiteral(it)} -> ${CastCode.metadataOf(it)}") }
            appendLine("                else -> ${type.name}.metadata")
            appendLine("            },")
            appendLine("            values,")
            appendLine("        ) { actor, key, value ->")
        }
        appendLine("            when (key) {")
        type.properties.forEach { appendLine("                ${stringLiteral(it.name)} -> ${readOf(PropertyKind.of(it))}?.let { actor.${it.name} = it }") }
        if (type.stateClass != null) {
            appendLine("                STATE -> (value as? String)?.let { state ->")
            appendLine("                    when (state) {")
            type.states.forEach { state ->
                val start = if (state in type.carryingStates) "Unit" else "actor.$START_FUNCTION(${type.stateClass}.${StateNaming.constantOf(state)})"
                appendLine("                        ${stringLiteral(state)} -> $start")
            }
            appendLine("                        else -> _leaveOut(name, state)")
            appendLine("                    }")
            appendLine("                }")
        }
        appendLine("                ACTOR_NAME -> (value as? String)?.let { actor.${ActorNames.PROPERTY} = it }")
        appendLine("                else -> _leaveOut(name, key)")
        appendLine("            }")
        appendLine("        }")
    }

    private fun StringBuilder.appendValues(type: CreatedType) {
        appendLine("        is ${type.name} -> buildMap {")
        appendLine("            put(POSITION, actor.body.position)")
        appendLine("            put(ACTOR_NAME, actor.${ActorNames.PROPERTY})")
        type.properties.forEach { appendLine("            put(${stringLiteral(it.name)}, actor.${it.name})") }
        if (type.stateClass != null) {
            appendLine("            when (actor.${StateNaming.CURRENT_STATE_FIELD}) {")
            type.states.forEach { appendLine("                ${type.stateClass}.${StateNaming.constantOf(it)} -> put(STATE, ${stringLiteral(it)})") }
            appendLine("            }")
        }
        appendLine("        }")
    }

    /**
     * What reads a value given for a Property of [kind], null for one of another kind.
     */
    private fun readOf(kind: PropertyKind) = when (kind) {
        PropertyKind.NUMBER -> "_numberOf(value)"
        PropertyKind.NUMBER_LIST -> "_numbersOf(value)"
        PropertyKind.TEXT_LIST -> "_textsOf(value)"
        PropertyKind.COLOR -> "(value as? androidx.compose.ui.graphics.Color)"
        else -> "(value as? ${kind.kotlinType})"
    }
}
