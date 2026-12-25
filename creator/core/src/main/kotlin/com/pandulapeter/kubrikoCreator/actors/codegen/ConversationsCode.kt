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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberNaming
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendNumberTextFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerFields
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.EventFunctions.appendFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator.fieldOf
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator.importsOf
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator.ownLookupsOf
import com.pandulapeter.kubrikoCreator.actors.timerName

/**
 * The project's conversations ([Conversations]) as one Manager, [NAME]: each is a function advancing its steps as a routine's
 * does ([RoutineCode]), which what they share, the class [PLAYER] (`codegen/$PLAYER.kt` among the resources, which Creator's own
 * tests compile and run), calls while it is held. Only one is at a time, so they share where it has got to, as an Actor's states
 * share their routines'.
 */
internal object ConversationsCode {
    const val NAME = GeneratedNames.CONVERSATIONS
    const val PLAYER = GeneratedNames.DIALOGUE

    /**
     * The Composable that shows what is said, which the Manager draws.
     */
    const val BOX = GeneratedNames.CONVERSATION_BOX

    /**
     * The field an Actor or a Manager finds it in.
     */
    const val FIELD = "generatedConversations"

    /**
     * How the code in [scope] calls it: a conversation is a function of its own.
     */
    fun receiverIn(scope: BlockScope) = if (scope.typeName == Conversations.TYPE_NAME) "" else "$FIELD."

    /**
     * What a class whose Blocks call it looks up, which it is itself for the conversations'.
     */
    fun needIn(scope: BlockScope) = if (scope.typeName == Conversations.TYPE_NAME) emptySet() else setOf(BlockNeed.CONVERSATIONS)

    /**
     * The instance a Kubriko instance ([kubriko], a Kotlin expression) has, or one that holds no conversation in a game whose
     * Managers were wired by hand without it.
     */
    fun lookup(kubriko: String) = "$NAME.of($kubriko)"

    /**
     * The file of the class they share, in the generated package of [packageName].
     */
    fun generatePlayer(packageName: String) = GeneratedFile.fromResource(PLAYER, packageName)

    /**
     * The file of what that class extends, in the generated package of [packageName].
     */
    fun generateSpeech(packageName: String) = GeneratedFile.fromResource(GeneratedNames.SPEECH, packageName)

    /**
     * The file of the Composable that shows them, in the generated package of [packageName].
     */
    fun generateBox(packageName: String) = GeneratedFile.fromResource(BOX, packageName)

    /**
     * The function holding the conversation called [name].
     */
    fun functionOf(name: String) = "_play$name"

    /**
     * What the player reads [member] is called: its title, or its name in words.
     */
    fun shownNameOf(member: CastMemberDefinition): String = member.title?.ifBlank { null } ?: BlockTypeNaming.wordsOf(member.name)

    /**
     * The speaker called [name] as an expression.
     */
    fun speakerCode(name: String, portrait: String? = null): String {
        val arguments = listOfNotNull(stringLiteral(name), portrait?.let { "portrait = ${stringLiteral(it)}" }, ConversationTexts.keyOf(name)?.let { "key = ${stringLiteral(it)}" })
        return "${GeneratedNames.LINE_SPEAKER}(${arguments.joinToString()})"
    }

    /**
     * The file of what [conversations], the Actors of [types], and their journals say, given as for [generate].
     */
    fun generateTexts(
        conversations: List<EventDefinition>,
        actorTypeNames: List<String>,
        managerTypes: List<ManagerTypeDefinition>,
        family: ActorTypeFamily,
        customEvents: List<CustomEventDefinition>,
        words: List<KotlinWord>,
        types: List<BlockTypeDefinition> = emptyList(),
    ): String {
        val said = conversations.takeIf { it.isNotEmpty() }?.let { scopeOf(it, actorTypeNames, managerTypes, family, customEvents, words) to it }
        val saidAloud = types.filter { it.hasTexts }.map { BlockScope.of(it, types, family = family, conversations = conversations, customEvents = customEvents, words = words) to it.events }
        return ConversationTexts.generate(listOfNotNull(said) + saidAloud, family.cast.values.toList())
    }

    /**
     * Whether the player reads something the type says outside conversations: what an Actor says in passing, or a storyline's journal.
     */
    val BlockTypeDefinition.hasTexts: Boolean get() = events.any { event -> (event.type == EventType.BEAT && !event.journal.isNullOrBlank()) || event.blocks.any { it is ConversationBlock.SayAloud } }

    /**
     * The Manager of [conversations], in the generated package of [packageName]; one without any plays none.
     *
     * @param managerTypes Every Manager type of the project, whose Properties the Blocks may use.
     * @param family How the Actor types inherit from each other, with the cast.
     * @param customEvents The project's custom Events, which the Blocks may send.
     * @param words The project's hand-written functions its Blocks may call.
     */
    fun generate(
        conversations: List<EventDefinition>,
        packageName: String,
        actorTypeNames: List<String>,
        managerTypes: List<ManagerTypeDefinition>,
        family: ActorTypeFamily,
        customEvents: List<CustomEventDefinition>,
        words: List<KotlinWord>,
    ): String {
        val scope = scopeOf(conversations, actorTypeNames, managerTypes, family, customEvents, words)
        val events = conversations.filter { it.type == EventType.CONVERSATION && GeneratedCode.isGenerated(it, BlockTypeKind.MANAGER, actorTypeNames, stateNames = emptyList()) }.distinctBy { it.name }.sortedBy { it.name }
        val blockCode = events.fold(BlockCode.NONE) { code, event -> code + BlockCodeGenerator.eventCode(event.blocks, event.type, scope.forEvent(event)) }
        val needs = blockCode.needs + BlockNeed.SCENES
        val managers = blockCode.managers.distinct().sorted()
        val gameOnlyManagers = KotlinManagerCode.among(managers, scope)
        val ownLookups = ownLookupsOf(needs)
        val timers = events.flatMap { event -> event.blocks.mapNotNull { it.timerName } }.filter(TimerNaming::isValid).distinct().sorted()
        val functionImports = mutableSetOf<String>()
        val functions = buildString {
            events.forEach { event -> EventFunctions.of(event, scope)?.let { appendFunction("private", it, listOf(event), scope, functionImports) } }
        }
        val imports = buildSet {
            add("com.pandulapeter.kubriko.Kubriko")
            add("com.pandulapeter.kubriko.helpers.extensions.get")
            addAll(functionImports)
            needs.forEach { addAll(importsOf(it)) }
            add("androidx.compose.foundation.layout.WindowInsets")
            add("androidx.compose.runtime.Composable")
            addAll(listOf("$packageName.resources.Res", "$packageName.resources.allStringResources", "org.jetbrains.compose.resources.stringResource"))
            if (family.cast.values.any { it.portraitAccessor != null }) {
                addAll(listOf("$packageName.resources.allDrawableResources", "androidx.compose.foundation.Image", "org.jetbrains.compose.resources.painterResource"))
            }
            addAll(blockCode.imports)
        }
        return GeneratedFile.withHeader("", buildString {
            appendLine("package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
            appendLine()
            imports.map { KotlinBodies.resolvedImport(it, packageName) }.sorted().forEach { appendLine("import $it") }
            appendLine()
            appendLine("/**")
            appendLine(" * The game's conversations, which [start] starts by their names.")
            appendLine(" */")
            appendLine("class $NAME(isInSceneEditor: Boolean = false) : $PLAYER(isInSceneEditor) {")
            BlockNeed.entries.filter { it in needs }.forEach { need -> fieldOf(need)?.let { appendLine("    private val $it") } }
            gameOnlyManagers.forEach { appendLine("    private lateinit var ${KotlinManagerCode.fieldOf(it, scope)}: $it") }
            ownLookups.forEach { (field, manager) -> appendLine("    private lateinit var $field: $manager") }
            (managers - gameOnlyManagers.toSet()).forEach { appendLine("    private val ${scope.managerField(it)} by manager<$it>()") }
            appendTimerFields(timers, "private")
            if (BlockNeed.CHECK_CLOCK in needs) appendClockMembers("private", BlockTypeKind.MANAGER)
            appendLine()
            appendLine("    override val sceneNumber: Int get() = $SCENES_FIELD.${ScenesCodeGenerator.SCENE_CHANGES_FIELD}")
            if (ownLookups.isNotEmpty() || gameOnlyManagers.isNotEmpty()) {
                appendLine()
                appendLine("    override fun onInitialize(kubriko: Kubriko) {")
                appendLine("        super.onInitialize(kubriko)")
                ownLookups.forEach { (field, manager) -> appendLine("        $field = $manager.of(kubriko)") }
                if (gameOnlyManagers.isNotEmpty()) appendLine("        ${ManagerTypeCodeGenerator.SCENE_EDITOR_GUARD}")
                gameOnlyManagers.forEach { appendLine("        ${KotlinManagerCode.fieldOf(it, scope)} = kubriko.get()") }
                appendLine("    }")
            }
            appendLine()
            appendLine("    override fun play(conversation: String, deltaTimeInMilliseconds: Int) {")
            if (BlockNeed.CHECK_CLOCK in needs) appendClockUpdate(BlockTypeKind.MANAGER)
            appendLine("        when (conversation) {")
            events.forEach { appendLine("            ${stringLiteral(checkNotNull(it.name))} -> ${functionOf(checkNotNull(it.name))}(deltaTimeInMilliseconds)") }
            appendLine("            else -> ${RoutineCode.STEP_FIELD} = ${RoutineCode.ENDED}")
            appendLine("        }")
            appendLine("    }")
            appendCast(events, family.cast.values.filter { CastMemberNaming.isValid(it.name) }.sortedBy { it.name })
            append(functions)
            appendTranslated()
            appendLog()
            appendBox(hasPortraits = family.cast.values.any { it.portraitAccessor != null })
            if (BlockNeed.NUMBER_TEXT in needs) appendNumberTextFunction("private")
            appendLine()
            appendLine("    companion object {")
            appendLine()
            appendLine("        /**")
            appendLine("         * The instance [kubriko] has, or for a game whose Managers were wired by hand without it, one that holds no conversation.")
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

    private fun scopeOf(
        conversations: List<EventDefinition>,
        actorTypeNames: List<String>,
        managerTypes: List<ManagerTypeDefinition>,
        family: ActorTypeFamily,
        customEvents: List<CustomEventDefinition>,
        words: List<KotlinWord>,
    ) = Conversations.standIn(conversations).let { standIn ->
        BlockScope(
            typeName = standIn.name,
            kind = BlockTypeKind.MANAGER,
            properties = emptyList(),
            actorTypeNames = actorTypeNames,
            managerTypes = managerTypes,
            baseClassNames = family.namesWithChildren,
            customBlocks = KotlinWord.signaturesCalledBy(standIn, family, words),
            customEvents = customEvents.associateBy { it.name },
            family = family,
            timeWords = KotlinWord.takingTime(words),
            conversations = Conversations.partnersOf(conversations),
        )
    }

    private val CastMemberDefinition.portraitAccessor: String? get() = portrait?.let(SpriteFiles::accessorOf)

    private fun StringBuilder.appendTranslated() {
        appendLine()
        appendLine("    @Composable")
        appendLine("    override fun translated(key: String?, text: String, values: List<Any>): String =")
        appendLine("        key?.let { Res.allStringResources[it] }?.let { stringResource(it, *values.toTypedArray()) } ?: text")
    }

    private fun StringBuilder.appendLog() {
        appendLine()
        appendLine("    override fun _log(message: String) {")
        appendLine("        if (${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.LOGGING_FLAG}) ${GeneratedNames.STORY_LOG}.log(\"Conversations\", message)")
        appendLine("    }")
    }

    private fun StringBuilder.appendBox(hasPortraits: Boolean) {
        appendLine()
        appendLine("    @Composable")
        appendLine("    override fun Composable(windowInsets: WindowInsets) {")
        appendLine("        if (showsRemarks) ${GeneratedNames.REMARKS}(this)")
        if (hasPortraits) {
            appendLine("        if (showsTextBox) $BOX(this, windowInsets) { portrait -> Res.allDrawableResources[portrait]?.let { Image(painterResource(it), contentDescription = null) } }")
        } else {
            appendLine("        if (showsTextBox) $BOX(this, windowInsets)")
        }
        appendLine("    }")
    }

    private fun StringBuilder.appendCast(events: List<EventDefinition>, cast: List<CastMemberDefinition>) {
        val names = cast.mapTo(HashSet()) { it.name }
        val speaking = events.associate { event -> checkNotNull(event.name) to Conversations.speakersOf(event.blocks).filter { it in names } }.filterValues { it.isNotEmpty() }
        appendLine()
        if (speaking.isEmpty()) {
            appendLine("    override fun castOf(conversation: String): List<String> = kotlin.collections.emptyList()")
        } else {
            appendLine("    override fun castOf(conversation: String): List<String> = when (conversation) {")
            speaking.forEach { (name, members) -> appendLine("        ${stringLiteral(name)} -> kotlin.collections.listOf(${members.joinToString(transform = ::stringLiteral)})") }
            appendLine("        else -> kotlin.collections.emptyList()")
            appendLine("    }")
        }
        appendLine()
        if (cast.isEmpty()) {
            appendLine("    override fun speakerOf(member: String): ${GeneratedNames.LINE_SPEAKER}? = null")
        } else {
            appendLine("    override fun speakerOf(member: String): ${GeneratedNames.LINE_SPEAKER}? = when (member) {")
            cast.forEach { member -> appendLine("        ${stringLiteral(member.name)} -> ${speakerCode(shownNameOf(member), member.portraitAccessor)}") }
            appendLine("        else -> null")
            appendLine("    }")
        }
    }
}
