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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.SavedNames
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.Storylines
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.initialValueLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * Saving the game: the Manager [NAME], only in a game that saves, which knows what of the project a saved game keeps. How it is kept
 * is the class it extends, [BASE] (`codegen/$BASE.kt` among the resources, which Creator's own tests compile and run). The classes
 * of the types know nothing of it, since it reads and writes their Properties from outside.
 */
internal object SavingCode {
    const val NAME = GeneratedNames.PROGRESS
    const val BASE = GeneratedNames.SAVED_GAME

    /**
     * The field an Actor or a Manager finds it in.
     */
    const val FIELD = "_progress"
    private const val TYPE_FUNCTION = "_typeSavedAs"
    private const val VALUES = GeneratedNames.SAVED_VALUES

    /**
     * What stands for a name that wasn't saved, which no type or file is called.
     */
    private const val NOT_SAVED = "?"
    private val SAVED_KINDS = mapOf(
        PropertyKind.NUMBER to "Number",
        PropertyKind.TEXT to "Text",
        PropertyKind.TOGGLE to "Toggle",
        PropertyKind.COLOR to "Color",
        PropertyKind.ACTOR_TYPE to "Text",
        PropertyKind.SOUND to "Text",
        PropertyKind.MUSIC to "Text",
        PropertyKind.NUMBER_LIST to "Numbers",
        PropertyKind.TEXT_LIST to "Texts",
    )

    /**
     * The instance a Kubriko instance ([kubriko], a Kotlin expression) has, or one that saves nothing in a game whose Managers were
     * wired by hand without it.
     */
    fun lookup(kubriko: String) = "$NAME.of($kubriko)"

    fun codeOf(block: SavingBlock, scope: BlockScope): BlockCode = when (block) {
        SavingBlock.SaveGame -> BlockCode(listOf("$FIELD.save()"), needs = setOf(BlockNeed.PROGRESS))
        SavingBlock.LoadGame -> BlockCode(listOf("$FIELD.load()"), needs = setOf(BlockNeed.PROGRESS))
        is SavingBlock.StartNewGame -> KeyValueCode.scene(block.scene, scope)?.let { scene ->
            val line = if (block.scene is SceneValue.Fixed) "$FIELD.startNewGame($scene)" else "$scene.let { _scene -> if (_scene.isNotEmpty()) $FIELD.startNewGame(_scene) }"
            BlockCode(listOf(line), needs = setOf(BlockNeed.PROGRESS))
        } ?: BlockCode(listOf("// Choose a Scene for this Block."))
    }

    fun condition(condition: ConditionDefinition.SavedGame): BlockCode = BlockCode(listOf("${if (condition.isThere) "" else "!"}$FIELD.isThere"), needs = setOf(BlockNeed.PROGRESS))

    /**
     * Whether the game has started, which one that saves only does once it knows whether there is a saved game.
     */
    const val IS_OPEN = "$FIELD.isOpen"

    /**
     * What the loading of the first Scene begins with.
     */
    const val AWAIT_FIRST_SCENE = "$FIELD.awaitFirstScene()"

    /**
     * Whether the game saves by itself as a beat is over, which only one that loads has any use for.
     */
    fun savesBeats(blocks: Sequence<BlockDefinition>): Boolean = blocks.any { it == SavingBlock.LoadGame }

    /**
     * What a saved game keeps the Properties of.
     */
    private val ManagerTypeDefinition.isKept: Boolean get() = isSaved || Storylines.beatNamesOf(this).isNotEmpty()

    /**
     * The Manager's file, in the generated package of [packageName].
     *
     * @param savesBeats Whether it saves by itself ([savesBeats]).
     * @param names What everything is saved as.
     * @param hasStaying Whether Actors may stay when the Scene changes ([SceneStayingCode]).
     */
    fun generate(packageName: String, managerTypes: List<ManagerTypeDefinition>, family: ActorTypeFamily, savesBeats: Boolean, names: SavedNames, hasStaying: Boolean): String {
        val kept = managerTypes.filter { it.isKept }.sortedBy { it.name }
        val storylines = kept.filter { Storylines.beatNamesOf(it).isNotEmpty() }
        val members = family.cast.values.filter { CastMemberNaming.isValid(it.name) && family.definitionOf(it.actorType) != null }.sortedBy { it.name }
        val values = members.associateWith { propertiesOf(it, family) }
        val keys = values.mapValues { (member, properties) -> keysOf(member, properties, family, names) }
        val usesColors = (kept.flatMap { it.properties } + values.values.flatten()).any { it is PropertyDefinition.Color }
        return GeneratedFile.withHeader("", buildString {
            appendLine("package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
            appendLine()
            if (usesColors) appendLine("import androidx.compose.ui.graphics.Color")
            appendLine("import com.pandulapeter.kubriko.Kubriko")
            appendLine("import com.pandulapeter.kubriko.actor.Actor")
            appendLine("import com.pandulapeter.kubriko.helpers.extensions.get")
            if (members.isNotEmpty()) appendLine("import com.pandulapeter.kubriko.types.SceneOffset")
            appendLine()
            appendLine("/**")
            appendLine(" * What a saved game keeps of the project.")
            appendLine(" */")
            appendLine("class $NAME(isInSceneEditor: Boolean = false) : $BASE(isInSceneEditor) {")
            appendLine("    private lateinit var _scenes: ${ScenesCodeGenerator.SCENES_NAME}")
            kept.forEach { appendLine("    private lateinit var ${fieldOf(it)}: ${it.name}") }
            storylines.forEach { type ->
                appendLine("    private val ${beatsOf(type)} = kotlin.collections.listOf(${Storylines.beatNamesOf(type).joinToString { stringLiteral(names.ofBeat(it)) }})")
            }
            appendLine("    override val members: Map<String, String> = " + if (members.isEmpty()) "kotlin.collections.emptyMap()" else "kotlin.collections.mapOf(${members.joinToString { "${stringLiteral(it.name)} to ${stringLiteral(names.ofType(it.name))}" }})")
            val overrides = listOfNotNull(ManagerTypeCodeGenerator.FIRST_SCENE_FLAG, ManagerTypeCodeGenerator.FIRST_BEAT_FLAG.takeIf { storylines.isNotEmpty() })
            appendLine("    override val isTrial: Boolean get() = ${overrides.joinToString(" || ") { "${ManagerTypeCodeGenerator.WIRING_NAME}.$it != null" }}")
            appendLine("    override val isSceneThere: Boolean get() = !_scenes.isLoading && _scenes.isSceneSettled")
            appendLine("    override val firstScene: String? get() = _scenes.firstScene")
            appendLine("    override val shownScene: String? get() = _scenes.currentScene${renamed(names.savedScenes, isSaving = true)}")
            appendLine()
            appendLine("    override fun onInitialize(kubriko: Kubriko) {")
            appendLine("        super.onInitialize(kubriko)")
            appendLine("        ${ManagerTypeCodeGenerator.SCENE_EDITOR_GUARD}")
            appendLine("        _scenes = kubriko.get()")
            kept.forEach { appendLine("        ${fieldOf(it)} = kubriko.get(${it.name}::class)") }
            if (savesBeats) storylines.forEach { appendLine("        ${storylineOf(it)}._onBeatOver = ::saveBeat") }
            // No beat's Blocks run before it is known whether there is a saved game.
            if (storylines.isNotEmpty()) appendLine("        if (!isOpen) holdStorylines(true)")
            appendLine("    }")
            appendLine()
            appendLine("    override fun sceneNamed(saved: String): String = saved${renamed(names.savedScenes, isSaving = false)}")
            appendLine()
            appendLine("    override fun goTo(scene: String, onLeft: () -> Unit, onArriving: (List<Actor>) -> List<Actor>) = _scenes.goToAnew(scene, onLeft, onArriving)")
            appendLine()
            appendLine("    override fun stays(actor: Actor): Boolean = ${if (hasStaying) SceneStayingCode.stays("actor") else "false"}")
            appendLine()
            appendLine("    override fun givesSavedValues(actor: Actor): Boolean = ${ManagerSceneValuesCode.typesWithValues(kept).joinToString(" || ") { "actor is ${ActorTypeCodeGenerator.REGISTRY_NAME}.${it.name}" }.ifEmpty { "false" }}")
            appendFunction("save(values: $VALUES)", kept.flatMap { type -> type.properties.mapNotNull { savingLine(it, fieldOf(type), names.ofProperty(type.name, it.name), prefix = null, names) } + savingStorylines(type, names) })
            appendFunction("load(values: $VALUES)", kept.flatMap { type -> type.properties.mapNotNull { loadingLine(it, fieldOf(type), names.ofProperty(type.name, it.name), prefix = null, names) } + loadingStorylines(type, names) })
            appendFunction("holdStorylines(isHeld: Boolean)", storylines.map { "if (isHeld) ${storylineOf(it)}._hold() else ${storylineOf(it)}._release()" })
            appendMembers("saveMember", values) { member, property -> savingLine(property, "actor", keys.getValue(member).getValue(property.name), prefix = "name", names) }
            appendMembers("loadMember", values) { member, property -> loadingLine(property, "actor", keys.getValue(member).getValue(property.name), prefix = "name", names) }
            appendLine()
            appendLine("    override fun newMember(member: String): Actor? = " + if (members.isEmpty()) "null" else "${ActorTypeValueCode.metadataCall("member")}?.instantiate(SceneOffset.Zero)?.restore() as? Actor")
            if ((kept.flatMap { it.properties } + values.values.flatten()).any { it is PropertyDefinition.ActorType }) {
                appendLine()
                appendLine("    /**")
                appendLine("     * The Actor type saved as [saved], or [startingValue] once there is none.")
                appendLine("     */")
                appendLine("    private fun $TYPE_FUNCTION(saved: String, startingValue: String): String = saved${renamed(names.savedTypes, isSaving = false)}.let { _type -> if (_type.isEmpty() || ${ActorTypeValueCode.metadataCall("_type")} != null) _type else startingValue }")
            }
            appendLine()
            appendLine("    companion object {")
            appendLine()
            appendLine("        /**")
            appendLine("         * The instance [kubriko] has, or for a game whose Managers were wired by hand without it, one that saves nothing.")
            appendLine("         */")
            appendLine("        fun of(kubriko: Kubriko): $NAME = try {")
            appendLine("            kubriko.get()")
            appendLine("        } catch (_: IllegalStateException) {")
            appendLine("            $NAME(isInSceneEditor = true)")
            appendLine("        }")
            appendLine("    }")
            appendLine("}")
        })
    }

    // Class names have no underscores, so no field can be called like another's.
    private fun fieldOf(type: ManagerTypeDefinition) = "_of${type.name}"

    private fun beatsOf(type: ManagerTypeDefinition) = "_beatsOf${type.name}"

    private fun storylineOf(type: ManagerTypeDefinition) = "${fieldOf(type)}.${StorylineCode.FIELD}"

    private fun savingStorylines(type: ManagerTypeDefinition, names: SavedNames) =
        if (Storylines.beatNamesOf(type).isEmpty()) emptyList() else listOf("values.putText(${stringLiteral(storyKeyOf(type, names))}, ${storylineOf(type)}._saved(${beatsOf(type)}))")

    /**
     * After the Properties of [type], which its journal reads.
     */
    private fun loadingStorylines(type: ManagerTypeDefinition, names: SavedNames) =
        if (Storylines.beatNamesOf(type).isEmpty()) emptyList() else listOf("${storylineOf(type)}._restore(values.text(${stringLiteral(storyKeyOf(type, names))}, \"\"), ${beatsOf(type)})")

    private fun storyKeyOf(type: ManagerTypeDefinition, names: SavedNames) = "${names.ofType(type.name)}.:story"

    /**
     * The Properties [member] has, but for what only the game itself sets.
     */
    private fun propertiesOf(member: CastMemberDefinition, family: ActorTypeFamily) = family.propertiesOf(member.actorType).filter { PropertyKind.of(it) in SAVED_KINDS }

    private fun keyCode(key: String, prefix: String?) = if (prefix == null) stringLiteral(key) else "\"${'$'}$prefix.$key\""

    /**
     * What each of [properties] of [member] is saved as, by its name. A type and its parent may have saved two under one name, since each
     * renames its own, and then the one that was called that first keeps it.
     */
    private fun keysOf(member: CastMemberDefinition, properties: List<PropertyDefinition>, family: ActorTypeFamily, names: SavedNames): Map<String, String> {
        val taken = HashSet<String>()
        return properties
            .map { property -> checkNotNull(family.declarerOf(member.actorType, property.name)).let { declarer -> Triple(property.name, declarer, names.ofPropertyAlone(declarer, property.name)) } }
            .sortedBy { (name, _, saved) -> name == saved }
            .associate { (name, declarer, saved) -> name to if (taken.add(saved)) saved else "$saved@${names.ofType(declarer)}" }
    }

    /**
     * What everything [property] may name is saved as.
     */
    private fun renamedIn(property: PropertyDefinition, names: SavedNames): Map<String, String> = when (property) {
        is PropertyDefinition.ActorType -> names.savedTypes
        is PropertyDefinition.AudioFile -> names.savedFiles
        else -> emptyMap()
    }

    private fun savingLine(property: PropertyDefinition, owner: String, key: String, prefix: String?, names: SavedNames) =
        SAVED_KINDS[PropertyKind.of(property)]?.let { "values.put$it(${keyCode(key, prefix)}, $owner.${property.name}${renamed(renamedIn(property, names), isSaving = true)})" }

    private fun loadingLine(property: PropertyDefinition, owner: String, key: String, prefix: String?, names: SavedNames): String? {
        val kind = SAVED_KINDS[PropertyKind.of(property)] ?: return null
        // An Actor keeps what it was placed with, a Manager type starts over.
        val otherwise = if (prefix != null) "$owner.${property.name}" else (if (PropertyKind.of(property).isList) "kotlin.collections." else "") + initialValueLiteral(property)
        if (property is PropertyDefinition.ActorType) return "$owner.${property.name} = $TYPE_FUNCTION(values.text(${keyCode(key, prefix)}, \"$NOT_SAVED\"), $otherwise)"
        val files = renamedIn(property, names)
        if (files.isNotEmpty()) return "$owner.${property.name} = values.text(${keyCode(key, prefix)}, \"$NOT_SAVED\")${renamed(files, isSaving = false, otherwise)}"
        return "$owner.${property.name} = values.${kind.replaceFirstChar { it.lowercase() }}(${keyCode(key, prefix)}, $otherwise)"
    }

    /**
     * What follows an expression of the name of something, for what it is saved as, or the other way round.
     *
     * @param otherwise What stands for what was deleted or not saved ([NOT_SAVED]), as Kotlin, or null for a name nothing has.
     */
    private fun renamed(renamed: Map<String, String>, isSaving: Boolean, otherwise: String? = null): String {
        if (renamed.isEmpty()) return ""
        val cases = renamed.entries.sortedBy { it.key }.map { (name, saved) ->
            when {
                isSaving -> "${stringLiteral(name)} -> ${stringLiteral(saved)}"
                otherwise != null && SavedNames.isDeleted(name) -> "${stringLiteral(saved)} -> $otherwise"
                else -> "${stringLiteral(saved)} -> ${stringLiteral(name)}"
            }
        } + listOfNotNull(otherwise?.let { "\"$NOT_SAVED\" -> $it" })
        return ".let { _name -> when (_name) { ${cases.joinToString("; ")}; else -> _name } }"
    }

    private fun StringBuilder.appendFunction(signature: String, lines: List<String>) {
        appendLine()
        if (lines.isEmpty()) {
            appendLine("    override fun $signature = Unit")
        } else {
            appendLine("    override fun $signature {")
            lines.forEach { appendLine("        $it") }
            appendLine("    }")
        }
    }

    private fun StringBuilder.appendMembers(function: String, values: Map<CastMemberDefinition, List<PropertyDefinition>>, lineOf: (CastMemberDefinition, PropertyDefinition) -> String?) {
        val lines = values.mapValues { (member, properties) -> properties.mapNotNull { lineOf(member, it) } }.filterValues { it.isNotEmpty() }
        val signature = "$function(member: String, actor: Actor, name: String, values: $VALUES)"
        appendFunction(
            signature,
            if (lines.isEmpty()) emptyList() else listOf("when (member) {") + lines.flatMap { (member, ofMember) ->
                listOf("    ${stringLiteral(member.name)} -> if (actor is ${member.actorType}) {") + ofMember.map { "        $it" } + "    }"
            } + "}",
        )
    }
}
