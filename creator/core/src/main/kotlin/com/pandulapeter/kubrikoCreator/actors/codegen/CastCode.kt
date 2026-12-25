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

import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMembers
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.initialValueLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.unitLiteral

/**
 * The cast in the generated code: the Manager knowing which Actor is which member (`codegen/GeneratedCast.kt` among the
 * resources, which Creator's own tests compile and run), only in a project with one, and what the class of a type some member
 * is of has for it. The Manager's text names nothing of the project's, so a type converted to code keeps finding members
 * through it.
 */
internal object CastCode {
    const val NAME = GeneratedNames.CAST

    /**
     * The interface of the Actors that may be members, declared in the same file.
     */
    const val INTERFACE = GeneratedNames.CAST_MEMBER

    /**
     * The field an Actor or a Manager finds it in.
     */
    const val FIELD = "_cast"

    /**
     * What makes the Actor a member of the cast gone for good, once a Block removes it.
     */
    const val REMOVED_CALL = "$FIELD.onRemovedByBlock(this)"

    /**
     * The function of a type's companion giving the state of a new Actor that is a member.
     */
    private const val STATE_FUNCTION = "castMemberState"

    /**
     * The function giving an Actor a Scene has the values the member it is has of its own.
     */
    private const val START_FUNCTION = "startAsCastMember"
    private const val METADATA_SUFFIX = "CastMetadata"

    /**
     * The Actors [name] stands for, which are of the class of its type: those of the type called it, or the one of the member.
     */
    fun actorsOf(name: String, scope: BlockScope): String = if (isMember(name, scope)) actorsOf(name, scope.classOf(name)) else ActorListsCode.of(scope.classOf(name))

    /**
     * The Actor that is [member] as a list, which is of [actorClass].
     */
    fun actorsOf(member: String, actorClass: String) = "$FIELD.of<$actorClass>(${stringLiteral(member)})"

    /**
     * What a class naming [name] for [actorsOf] looks up.
     */
    fun needOf(name: String, scope: BlockScope): BlockNeed = if (isMember(name, scope)) BlockNeed.CAST else BlockNeed.ACTOR_LISTS

    fun isMember(name: String?, scope: BlockScope) = name != null && name !in scope.actorTypeNames && scope.actorTypeOf(name) != null

    /**
     * The instance a Kubriko instance ([kubriko], a Kotlin expression) has, or one of the caller's own in a game whose Managers were
     * wired by hand without it.
     */
    fun lookup(kubriko: String) = "$NAME.of($kubriko)"

    /**
     * The Manager's file, in the generated package of [packageName].
     */
    fun generate(packageName: String) = GeneratedFile.fromResource(NAME, packageName)

    /**
     * [expression], which reads the Actor of the member [name] as `it[0]`, or [absent] while the member isn't here.
     */
    fun readingMember(name: String, scope: BlockScope, absent: String, expression: String) = "${actorsOf(name, scope)}.let { if (it.isEmpty()) $absent else $expression }"

    /**
     * [condition] as an expression: false about a member that doesn't exist, whatever is asked, and where there is no Actor to
     * be one. A Manager type, which outlives its Scenes, finds that a member isn't here only in a settled one, never while its Scene
     * is being loaded.
     */
    fun condition(condition: ConditionDefinition.CastMember, scope: BlockScope): BlockCode {
        if (!isMember(condition.member, scope)) return BlockCode(listOf("false"))
        val member = stringLiteral(condition.member)
        if (condition.check == CastCheck.HERE && !condition.isSo) {
            val isAway = "$FIELD.isAway($member)"
            return if (scope.kind == BlockTypeKind.MANAGER) {
                BlockCode(listOf("${BlockCodeGenerator.SCENES_FIELD}.${SceneLoadingCode.SCENE_SETTLED_FIELD} && $isAway"), needs = setOf(BlockNeed.CAST, BlockNeed.SCENES))
            } else {
                BlockCode(listOf(isAway), needs = setOf(BlockNeed.CAST))
            }
        }
        val check = when (condition.check) {
            CastCheck.HERE -> "$FIELD.isHere($member)"
            CastCheck.GONE -> "$FIELD.isGone($member)"
            CastCheck.THIS_ACTOR -> if (scope.kind == BlockTypeKind.ACTOR) "$FIELD.isMember(this, $member)" else null
            CastCheck.OTHER_ACTOR -> if (scope.otherActor != null) "$FIELD.isMember(${OtherActorCode.OTHER}, $member)" else null
        } ?: return BlockCode(listOf("false"))
        return BlockCode(listOf((if (condition.isSo) "" else "!") + check), needs = setOf(BlockNeed.CAST))
    }

    /**
     * The lines of [block] adding a member, at [position]: nothing while it is here, and otherwise the Actor the registry makes,
     * given its [values], lines setting them on [added].
     */
    fun addLines(member: String, position: String, scope: BlockScope, added: String, values: List<String>): List<String> {
        val actorClass = checkNotNull(scope.actorTypeOf(member))
        val found = "(${ActorTypeValueCode.metadataCall(stringLiteral(member))}?.instantiate($position)?.restore() as? $actorClass)?.let { $FIELD.bring(it) }"
        return if (values.isEmpty()) {
            listOf("$found?.let { actorManager.add(it) }")
        } else {
            listOf("$found?.let { $added ->") + values.map { "    $it" } + "    actorManager.add($added)" + "}"
        }
    }

    /**
     * What the class of a type some of the cast, its [members], are of keeps: which member the Actor is, and the values each has of
     * its own.
     */
    fun StringBuilder.appendMemberField(members: List<CastMemberDefinition>) {
        appendLine()
        appendLine("    @set:com.pandulapeter.kubriko.sceneEditor.Exposed(name = \"${CastMembers.PROPERTY}\")")
        appendLine("    override var ${CastMembers.PROPERTY}: String = state.${CastMembers.PROPERTY}")
        val differing = members.filter { it.values.isNotEmpty() }
        if (differing.isEmpty()) return
        appendLine()
        appendLine("    override fun $START_FUNCTION() {")
        appendLine("        when (${CastMembers.PROPERTY}) {")
        differing.forEach { member ->
            appendLine("            ${stringLiteral(member.name)} -> {")
            member.values.forEach { appendLine("                ${it.name} = ${savedLiteral(it)}") }
            appendLine("            }")
        }
        appendLine("        }")
        appendLine("    }")
    }

    private fun savedLiteral(value: PropertyDefinition) = if (PropertyKind.of(value).isList) "kotlin.collections.${initialValueLiteral(value)}" else initialValueLiteral(value)

    /**
     * The companion's function giving a new member's state.
     */
    fun StringBuilder.appendStateFunction(appearance: ActorAppearance, members: List<CastMemberDefinition>) {
        val differing = members.filter { it.values.isNotEmpty() }
        appendLine()
        appendLine("        /**")
        appendLine("         * The state of a new Actor that is the member of the cast called [name], at [position], with the values it has of its own.")
        appendLine("         */")
        appendLine("        fun $STATE_FUNCTION(name: String, position: com.pandulapeter.kubriko.types.SceneOffset) =")
        appendLine("            State(body = BoxBody(initialPosition = position, initialSize = SceneSize(${unitLiteral(appearance.width)}, ${unitLiteral(appearance.height)})), ${CastMembers.PROPERTY} = name)" + if (differing.isEmpty()) "" else ".let { state ->")
        if (differing.isEmpty()) return
        appendLine("                when (name) {")
        differing.forEach { member -> appendLine("                    ${stringLiteral(member.name)} -> state.copy(${member.values.joinToString { "${it.name} = ${savedLiteral(it)}" }})") }
        appendLine("                    else -> state")
        appendLine("                }")
        appendLine("            }")
    }

    /**
     * What the registry makes the Actor of [member] with, as it makes those of a type.
     */
    fun metadataOf(member: String) = "_$member$METADATA_SUFFIX"

    /**
     * The registry's metadata of each of [members], made the first time a Block adds it.
     */
    fun StringBuilder.appendMetadata(members: Collection<CastMemberDefinition>) = members.sortedBy { it.name }.forEach { member ->
        appendLine()
        appendLine("    private val ${metadataOf(member.name)} by lazy {")
        appendLine("        EditableMetadata.create<${member.actorType}, ${member.actorType}.State>(typeId = ${stringLiteral(member.actorType)}) { position -> ${member.actorType}.$STATE_FUNCTION(${stringLiteral(member.name)}, position) }")
        appendLine("    }")
    }
}
