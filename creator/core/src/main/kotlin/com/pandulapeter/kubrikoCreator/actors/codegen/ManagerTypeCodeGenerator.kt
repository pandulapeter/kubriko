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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendNumberTextFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerCounts
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorClassCode.appendTimerFinishes
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorWatchCode.appendCounterFields
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorWatchCode.appendEventCalls
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorWatchCode.appendNotifyFunctions
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.AUDIO_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.KEYBOARD_INPUT_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.eventCode
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.initialValueLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockMembers
import com.pandulapeter.kubrikoCreator.actors.codegen.CheckCadenceCode.appendClockUpdate
import com.pandulapeter.kubrikoCreator.actors.codegen.EventFunctions.appendFunction
import com.pandulapeter.kubrikoCreator.actors.codegen.KeyEventCode.appendHeldKeyCalls
import com.pandulapeter.kubrikoCreator.actors.codegen.KeyEventCode.appendKeyDispatch
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinEventCode.appendOverride
import com.pandulapeter.kubrikoCreator.actors.codegen.KotlinParentCode.appendCall
import com.pandulapeter.kubrikoCreator.actors.routineNames
import com.pandulapeter.kubrikoCreator.actors.signaturesOf
import com.pandulapeter.kubrikoCreator.actors.timerName

/**
 * Turns block-built Manager types into ordinary Kotlin: one `Manager` subclass per type, plus [WIRING_NAME], which
 * creates all of them for `Kubriko.newInstance`.
 *
 * Properties are Compose state, so the texts the Manager shows follow them; reading and writing them doesn't allocate.
 */
public object ManagerTypeCodeGenerator {

    public const val WIRING_NAME: String = GeneratedNames.WIRING

    /**
     * The field of [WIRING_NAME] that turns the Log Blocks on, and the system property the play session sets for it.
     */
    public const val LOGGING_FLAG: String = "isLoggingEnabled"
    public const val LOGGING_PROPERTY: String = "kubriko.creator.logging"
    public const val FIRST_SCENE_FLAG: String = "firstSceneOverride"
    public const val FIRST_BEAT_FLAG: String = "firstBeatOverride"

    /**
     * The field of [WIRING_NAME] that every random number of the Blocks is drawn from.
     */
    internal const val RANDOM_FIELD: String = "random"

    /**
     * The field of [WIRING_NAME] listing the game's running Kubriko instances, which `GameEntryPoint` reports to Kubriko
     * Creator.
     */
    public const val RUNNING_INSTANCES: String = "runningInstances"
    public const val FIRST_SCENE_PROPERTY: String = GameStart.FIRST_SCENE_PROPERTY
    public const val FIRST_BEAT_PROPERTY: String = GameStart.FIRST_BEAT_PROPERTY

    /**
     * Whether [wiring], the text of [WIRING_NAME], has [FIRST_BEAT_FLAG], or gets it the next time it is generated, which it isn't
     * once it was changed by hand.
     */
    public fun overridesFirstBeat(wiring: String): Boolean = "var $FIRST_BEAT_FLAG:" in wiring || GeneratedFile.isUnchanged(wiring)
    internal const val SCENE_EDITOR_GUARD = "if (isInSceneEditor) return"
    internal const val ACTOR_MANAGER_FIELD = "actorManager"
    internal const val VIEWPORT_MANAGER_FIELD = "viewportManager"

    /**
     * @param knownActorTypeNames Every Actor type of the project, which the Blocks may add.
     * @param managerTypes Every Manager type of the project, whose Properties the Blocks may use.
     * @param family How the Actor types inherit from each other, for the Blocks reaching their Actors.
     * @param customEvents The project's custom Events, which the Blocks may send and the type may receive.
     * @param words The project's hand-written functions its Blocks may call.
     * @param kotlinParents The project's hand-written classes it may extend.
     * @param conversations The project's conversations, which the Blocks may start ([BlockScope.conversations]).
     * @param usesSaving Whether the game saves its progress, so that it only starts once it knows of its saved game ([GameStartCode]).
     */
    internal fun generateManagerType(
        definition: ManagerTypeDefinition,
        packageName: String,
        knownActorTypeNames: List<String> = emptyList(),
        managerTypes: List<ManagerTypeDefinition> = listOf(definition),
        family: ActorTypeFamily = ActorTypeFamily(emptyList()),
        customEvents: List<CustomEventDefinition> = emptyList(),
        words: List<KotlinWord> = emptyList(),
        kotlinParents: List<KotlinParent> = emptyList(),
        conversations: Map<String, String?> = emptyMap(),
        usesSaving: Boolean = false,
    ): String {
        val name = definition.name
        val parent = KotlinParent.of(definition, family, kotlinParents)
        val scope = BlockScope(
            name, BlockTypeKind.MANAGER, definition.properties, knownActorTypeNames, managerTypes, baseClassNames = family.namesWithChildren,
            customBlocks = signaturesOf(definition) + KotlinWord.signaturesCalledBy(definition, family, words), customEvents = customEvents.associateBy { it.name }, family = family,
            kotlinEvents = KotlinWord.eventsReceivedBy(definition, family, words),
            routineNames = definition.routineNames,
            timeWords = KotlinWord.takingTime(words),
            conversations = conversations,
        )
        val events = definition.events.filter { it.type != EventType.CONVERSATION && GeneratedCode.isGenerated(it, BlockTypeKind.MANAGER, knownActorTypeNames, stateNames = emptyList()) }
        val keys = KeyEventCode.KeyEvents(events)
        val timerEvents = events.filter { it.type == EventType.TIMER_FINISHED }
        val startEvents = events.filter { it.type == EventType.GAME_STARTED }
        val frameEvents = events.filter { it.type == EventType.EVERY_FRAME }
        val actorEvents = events.filter { it.type == EventType.ACTOR_ADDED || it.type == EventType.ACTOR_REMOVED }
        val watches = ActorWatch.of(definition, knownActorTypeNames)
        val customBlockEvents = events.filter { it.type.isCustomBlock || it.type.isCustomEvent }
        val routineEvents = events.filter { it.type == EventType.ROUTINE }
        val routines = routineEvents.mapNotNull { it.trigger.routine }.distinct().sorted()
        val beatEvents = events.filter { it.type == EventType.BEAT }
        val generatedEvents = startEvents + frameEvents + keys.held + keys.pressed + keys.released + timerEvents + actorEvents + routineEvents + beatEvents + customBlockEvents
        val timers = (timerEvents.mapNotNull { it.timer } + generatedEvents.flatMap { event -> event.blocks.mapNotNull { it.timerName } }).filter(TimerNaming::isValid).distinct().sorted()
        val blockCode = generatedEvents.fold(BlockCode.NONE) { code, event -> code + eventCode(event.blocks, event.type, scope.forEvent(event)) } + StorylineCode.journalCodeOf(definition, scope)
        val ui = ManagerUiCode.of(definition, scope, packageName, parent)
        val usedManagers = (blockCode.managers + ui?.managers.orEmpty()).distinct().sorted()
        val gameOnlyManagers = KotlinManagerCode.among(usedManagers, scope)
        val runsEveryFrame = timers.isNotEmpty() || routineEvents.any { it.blocks.isNotEmpty() } || beatEvents.isNotEmpty() || frameEvents.any { it.blocks.isNotEmpty() } || watches.isNotEmpty() || keys.holdsKeys
        val hasStart = beatEvents.isNotEmpty() || startEvents.any { it.blocks.isNotEmpty() }
        val startsLater = usesSaving && hasStart
        // Key Events add the Manager to the Scene as an Actor, and onUpdate returns early while the game is paused.
        val needs = blockCode.needs + ui?.needs.orEmpty() + buildSet {
            if (keys.isKeyboardInputAware) add(BlockNeed.ACTOR_MANAGER)
            if (runsEveryFrame) add(BlockNeed.STATE_MANAGER)
            if (keys.holdsKeys) add(BlockNeed.KEYBOARD_INPUT_MANAGER)
            if (startsLater || (usesSaving && runsEveryFrame)) add(BlockNeed.PROGRESS)
        }
        val ownLookups = ownLookupsOf(needs)
        val overridesOnInitialize = keys.isKeyboardInputAware || gameOnlyManagers.isNotEmpty() || ownLookups.isNotEmpty() || hasStart
        val functions = generatedEvents.filter { it.blocks.isNotEmpty() || it.type.isCustomBlock || it.type.isCustomEvent }.mapNotNull { EventFunctions.of(it, scope) }.distinct()
        fun callOf(events: List<EventDefinition>) = events.firstNotNullOfOrNull { event -> EventFunctions.of(event, scope)?.takeIf { it in functions }?.call }
        val functionsCode = StringBuilder()
        val functionImports = mutableSetOf<String>()
        functions.forEach { function ->
            functionsCode.appendFunction(if (function.isCalledFromOutside) "" else "private", function, generatedEvents.filter { EventFunctions.of(it, scope) == function }, scope, functionImports)
        }
        customBlockEvents.mapNotNull(scope::kotlinEventOf).distinct().forEach { functionsCode.appendOverride(it, scope.kind, functionImports) }
        val superclass = if (parent == null) "Manager()" else KotlinParentCode.superclassOf(parent, body = "", functionImports)
        val imports = buildSet {
            if (parent == null) add("com.pandulapeter.kubriko.manager.Manager")
            addAll(functionImports)
            if (overridesOnInitialize) add("com.pandulapeter.kubriko.Kubriko")
            if (gameOnlyManagers.isNotEmpty()) add("com.pandulapeter.kubriko.helpers.extensions.get")
            if (keys.isKeyboardInputAware) addAll(listOf("androidx.compose.ui.input.key.Key", "com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware"))
            addAll(propertyImportsOf(definition.properties))
            needs.forEach { addAll(importsOf(it)) }
            addAll(blockCode.imports)
            ui?.imports?.let(::addAll)
        }.sorted()
        return GeneratedFile.withHeader(" from ${DefinitionPaths.definitionPath(definition)}", buildString {
            appendLine("package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
            appendLine()
            imports.map { KotlinBodies.resolvedImport(it, packageName) }.sorted().forEach { appendLine("import $it") }
            appendLine()
            appendHeading(name, superclass, hasParent = parent != null, isWatching = watches.isNotEmpty(), isKeyboardInputAware = keys.isKeyboardInputAware)
            definition.properties.forEach { property ->
                appendManagerProperty(property, if (parent?.properties?.any { it.name == property.name } == true) "override " else "")
            }
            if (definition.properties.isNotEmpty()) appendLine()
            BlockNeed.entries.filter { it in needs }.forEach { need -> fieldOf(need)?.let { appendLine("    private val $it") } }
            gameOnlyManagers.forEach { appendLine("    private lateinit var ${KotlinManagerCode.fieldOf(it, scope)}: $it") }
            ownLookups.forEach { (field, manager) -> appendLine("    private lateinit var $field: $manager") }
            (usedManagers - gameOnlyManagers.toSet()).forEach { appendLine("    private val ${scope.managerField(it)} by manager<$it>()") }
            appendTimerFields(timers, "private")
            with(NamedRoutineCode) { appendFields(routines, "private") }
            with(StorylineCode) { appendMembers(definition, scope) }
            val customBlocksTakingTime = functions.mapNotNull { it.customBlockTakingTime }.distinctBy { it.name }
            with(CustomBlockRoutineCode) { appendMembers(customBlocksTakingTime, "private") }
            if (BlockNeed.CHECK_CLOCK in needs) appendClockMembers("private", scope.kind)
            if (watches.isNotEmpty()) appendCounterFields(watches)
            if (overridesOnInitialize) appendOnInitialize(parent, gameOnlyManagers, ownLookups, scope, keys.isKeyboardInputAware, listOfNotNull(callOf(startEvents), StorylineCode.START_LINE.takeIf { beatEvents.isNotEmpty() }), startsLater)
            with(StorylineCode) { appendStart(definition) }
            if (runsEveryFrame || startsLater) {
                appendLine()
                appendLine("    override fun onUpdate(deltaTimeInMilliseconds: Int) {")
                appendCall(parent, "onUpdate", "deltaTimeInMilliseconds")
                GameStartCode.guardsOf(usesSaving, startsLater, runsEveryFrame).forEach { appendLine("        $it") }
                if (BlockNeed.CHECK_CLOCK in needs) appendClockUpdate(scope.kind)
                appendTimerCounts(timers)
                appendEventCalls(watches)
                appendTimerFinishes(timers) { timer -> callOf(timerEvents.filter { it.trigger.timer == timer }) }
                callOf(frameEvents)?.let { appendLine("        $it") }
                if (customBlocksTakingTime.isNotEmpty()) appendLine("        ${CustomBlockRoutineCode.FRAME_FIELD}++")
                with(NamedRoutineCode) { appendNotesAndCalls(routines.mapNotNull { routine -> callOf(routineEvents.filter { it.trigger.routine == routine })?.let { routine to it } }) }
                if (beatEvents.isNotEmpty()) with(StorylineCode) { appendUpdate(definition.name, beatEvents.mapNotNull { beat -> callOf(listOf(beat))?.let { checkNotNull(beat.name) to it } }.distinct()) }
                appendHeldKeyCalls(keys.held, ::callOf, indent = "        ")
                appendLine("    }")
            }
            // Unlike an Actor's presses, these run while the game is paused, so that a key can resume it.
            appendKeyDispatch("onKeyPressed", keys.pressed, ::callOf)
            appendKeyDispatch("onKeyReleased", keys.released, ::callOf)
            appendNotifyFunctions(watches)
            append(functionsCode)
            ui?.members?.let(::append)
            if (BlockNeed.NUMBER_TEXT in needs) appendNumberTextFunction("private")
            appendLine("}")
        })
    }

    private fun StringBuilder.appendHeading(name: String, superclass: String, hasParent: Boolean, isWatching: Boolean, isKeyboardInputAware: Boolean) {
        appendLine("/**")
        appendLine(" * @param isInSceneEditor True in the Scene editor, " + if (!hasParent) "where its Events don't run, but Actors placed there can still use it." else "which doesn't have this Manager, since the one it extends may need the running game.")
        appendLine(" */")
        if (isWatching) appendLine(AtomicsCode.OPT_IN)
        appendLine("class $name(")
        appendLine("    private val isInSceneEditor: Boolean = false,")
        appendLine(") : $superclass${if (isKeyboardInputAware) ", KeyboardInputAware" else ""} {")
    }

    /**
     * What declaring [properties] needs.
     */
    private fun propertyImportsOf(properties: List<PropertyDefinition>) = buildList {
        if (properties.any { it is PropertyDefinition.Number }) add("androidx.compose.runtime.mutableFloatStateOf")
        if (properties.any { it is PropertyDefinition.Color }) add("androidx.compose.runtime.mutableLongStateOf")
        if (properties.any { it !is PropertyDefinition.Number && it !is PropertyDefinition.Color }) add("androidx.compose.runtime.mutableStateOf")
        if (properties.isNotEmpty()) addAll(listOf("androidx.compose.runtime.getValue", "androidx.compose.runtime.setValue"))
        if (properties.any { it is PropertyDefinition.Color }) add("androidx.compose.ui.graphics.Color")
    }

    /**
     * @param pluginManagers Which of the plugins' Managers the game needs, which are created here too, so that `Game.kt`
     *   doesn't name a plugin the game doesn't use.
     * @param gameOnlyManagers Those of [managerTypeNames] extending a hand-written class, which the Scene editor doesn't have.
     * @param kotlinManagers The full names of the hand-written Managers the game doesn't create itself.
     * @param hasCast Whether the project has a cast ([CastCode]).
     * @param hasConversations Whether the project has conversations ([ConversationsCode]).
     * @param storylines The Manager types whose story [GameDescriptionCode] describes, if they have one.
     * @param describedClasses The classes whose Actors have states ([ActorDescriptionCode]).
     */
    internal fun generateWiring(
        managerTypeNames: List<String>,
        packageName: String,
        pluginManagers: PluginManagers = PluginManagers(),
        kotlinManagers: List<String> = emptyList(),
        gameOnlyManagers: Set<String> = emptySet(),
        describedClasses: List<ActorDescriptionCode.DescribedClass> = emptyList(),
        hasCast: Boolean = false,
        hasConversations: Boolean = false,
        storylines: List<ManagerTypeDefinition> = emptyList(),
    ) = GeneratedFile.withHeader("", buildString {
        val pluginManagerNames = pluginManagers.managerNames
        appendLine("package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
        appendLine()
        appendLine("import com.pandulapeter.kubriko.Kubriko")
        appendLine("import com.pandulapeter.kubriko.actor.Actor")
        if ("MusicManager" in pluginManagerNames) appendLine("import com.pandulapeter.kubriko.audioPlayback.MusicManager")
        if ("SoundManager" in pluginManagerNames) appendLine("import com.pandulapeter.kubriko.audioPlayback.SoundManager")
        if ("CollisionManager" in pluginManagerNames) appendLine("import com.pandulapeter.kubriko.collision.CollisionManager")
        if (InputTrait.KEYBOARD.managerName in pluginManagerNames) appendLine("import ${InputTrait.KEYBOARD.packageName}.${InputTrait.KEYBOARD.managerName}")
        if (GameDescriptionCode.usesGet(storylines)) appendLine("import com.pandulapeter.kubriko.helpers.extensions.get")
        appendLine("import com.pandulapeter.kubriko.manager.Manager")
        if (pluginManagers.usesSprites) appendLine("import com.pandulapeter.kubriko.sprites.SpriteManager")
        appendLine("import kotlin.concurrent.Volatile")
        appendLine("import kotlin.random.Random")
        appendLine()
        appendLine("/**")
        appendLine(" * What Kubriko needs from the types built in Kubriko Creator.")
        appendLine(" */")
        appendLine("object $WIRING_NAME {")
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether the Log Blocks log. Kubriko Creator turns it on while it plays the game (the entry points read it as")
        appendLine("     * `$LOGGING_PROPERTY`); a released game leaves it off, since every log allocates.")
        appendLine("     */")
        appendLine("    var $LOGGING_FLAG = false")
        appendLine()
        appendLine("    /**")
        appendLine("     * The Scene the game starts with instead of the one `Game.kt` names, when Kubriko Creator plays it from a Scene (the")
        appendLine("     * entry points read it as `$FIRST_SCENE_PROPERTY`); null in a released game.")
        appendLine("     */")
        appendLine("    var $FIRST_SCENE_FLAG: String? = null")
        appendLine()
        appendLine("    /**")
        appendLine("     * The beat the story starts at instead of its first one, when Kubriko Creator plays the game from a beat (the entry points")
        appendLine("     * read it as `$FIRST_BEAT_PROPERTY`); null in a released game.")
        appendLine("     */")
        appendLine("    var $FIRST_BEAT_FLAG: String? = null")
        appendLine()
        appendLine("    /**")
        appendLine("     * Where every random number of the Blocks comes from (random values and the chance condition), which a test can")
        appendLine("     * replace with a seeded one to play the game the same way every time.")
        appendLine("     */")
        appendLine("    var $RANDOM_FIELD: Random = Random.Default")
        appendLine()
        appendLine("    /**")
        appendLine("     * The game's running Kubriko instances, those the Managers created here were passed to and what the game adds, which")
        appendLine("     * `GameEntryPoint` reports, so that Kubriko Creator can wait until the game has drawn its Actors.")
        appendLine("     */")
        appendLine("    @Volatile")
        appendLine("    var $RUNNING_INSTANCES: List<Kubriko> = emptyList()")
        appendLine()
        appendLine("    /**")
        appendLine("     * Creates the Managers of every Manager type built in Kubriko Creator, the one that starts Actors, the one that loads Scenes, the")
        appendLine("     * one that keeps the Actors of each type Blocks look for (and the ones that play sounds and music and load the sprites, if")
        appendLine("     * the game has any), and those of the plugins the game uses, for Kubriko.newInstance.")
        appendLine("     *")
        appendLine("     * @param isInSceneEditor True in the Scene editor, where their Events don't run, no Scene is loaded, and the plugins'")
        appendLine("     *   Managers are left to the editor (except those it doesn't have).")
        appendLine("     * @param firstScene The name of the Scene loaded when the game starts, or null to load none.")
        appendLine("     */")
        appendLine("    fun createManagers(isInSceneEditor: Boolean = false, firstScene: String? = null): List<Manager> {")
        appendLine("        val managers = ${if (gameOnlyManagers.isEmpty()) "listOf" else "listOfNotNull"}<Manager>(")
        managerTypeNames.sorted().forEach { appendLine(if (it in gameOnlyManagers) "            if (isInSceneEditor) null else $it()," else "            $it(isInSceneEditor),") }
        appendLine("        )")
        val scenes = "listOf(${ScenesCodeGenerator.SCENES_NAME}($FIRST_SCENE_FLAG ?: firstScene, isInSceneEditor, managers.filterIsInstance<Actor>()), ${ActorListsCode.NAME}()" +
            (if (hasCast) ", ${CastCode.NAME}()" else "") +
            (if (hasConversations) ", ${ConversationsCode.NAME}(isInSceneEditor)" else "") +
            (if (pluginManagers.usesSaving) ", ${SavingCode.NAME}(isInSceneEditor)" else "") +
            (if (pluginManagers.usesAudio) ", ${AudioCodeGenerator.AUDIO_NAME}(isInSceneEditor)" else "") +
            (if (pluginManagers.usesSprites) ", SpriteManager.newInstance(), ${SpritesCodeGenerator.SPRITES_NAME}()" else "") + ")"
        if (kotlinManagers.isNotEmpty()) {
            appendLine("        val kotlinManagers = if (isInSceneEditor) {")
            appendLine("            emptyList()")
            appendLine("        } else {")
            appendLine("            listOf<Manager>(")
            kotlinManagers.forEach { appendLine("                $it(),") }
            appendLine("            )")
            appendLine("        }")
        }
        // First, so that Actors have started before any other of these Managers gets to them.
        val starts = "listOf<Manager>(${StartsCode.NAME}())"
        // Before the Manager types, whose game started Events may already call them.
        val kotlinManagersFirst = if (kotlinManagers.isEmpty()) "" else "kotlinManagers + "
        val sceneEditorManagerNames = pluginManagers.sceneEditorManagerNames
        if (pluginManagerNames.isEmpty() && sceneEditorManagerNames.isEmpty()) {
            appendLine("        return $starts + $kotlinManagersFirst$scenes + managers")
        } else {
            appendLine("        val pluginManagers = if (isInSceneEditor) {")
            appendLine("            ${if (sceneEditorManagerNames.isEmpty()) "emptyList()" else sceneEditorManagerNames.joinToString(prefix = "listOf<Manager>(", postfix = ")") { "$it.newInstance()" }}")
            appendLine("        } else {")
            appendLine("            listOf<Manager>(")
            // Its values are shared with every other game of the player's that calls its storage alike.
            pluginManagerNames.forEach { appendLine("                $it.newInstance(${if (it == PluginManagers.PERSISTENCE_MANAGER) BlockCodeGenerator.stringLiteral(packageName) else ""}),") }
            appendLine("            )")
            appendLine("        }")
            appendLine("        return $starts + pluginManagers + $kotlinManagersFirst$scenes + managers")
        }
        appendLine("    }")
        with(ActorDescriptionCode) { appendFunctions(describedClasses) }
        with(GameDescriptionCode) { appendFunctions(storylines, hasConversations) }
        appendLine("}")
    })

    /**
     * The Manager's `onInitialize`, which looks up [gameOnlyManagers] (and [ownLookups], the fields of the
     * generated Managers every game has, with their classes),
     * adds the Manager to the Scene where it [isKeyboardInputAware], and runs [startLines]: the game started Events, then what plays the game from a beat;
     * in a function of its own if it [startsLater] ([GameStartCode]).
     */
    private fun StringBuilder.appendOnInitialize(parent: KotlinParent?, gameOnlyManagers: List<String>, ownLookups: List<Pair<String, String>>, scope: BlockScope, isKeyboardInputAware: Boolean, startLines: List<String>, startsLater: Boolean) {
        if (startsLater) appendLine("    ${GameStartCode.FIELD}")
        appendLine()
        appendLine("    override fun onInitialize(kubriko: Kubriko) {")
        // Before the guard, since what the Scene editor draws or Actors call there may look through them too.
        ownLookups.forEach { (field, manager) -> appendLine("        $field = $manager.of(kubriko)") }
        appendLine("        $SCENE_EDITOR_GUARD")
        gameOnlyManagers.forEach { appendLine("        ${KotlinManagerCode.fieldOf(it, scope)} = kubriko.get()") }
        appendCall(parent, "onInitialize", "kubriko")
        // Kubriko tells Actors about key presses, so the Manager is one too (GeneratedScenes keeps it in every Scene).
        if (isKeyboardInputAware) appendLine("        actorManager.add(this)")
        (if (startsLater) listOf(GameStartCode.START_OR_WAIT) else startLines).forEach { appendLine("        $it") }
        appendLine("    }")
        if (startsLater) with(GameStartCode) { appendStart(startLines) }
    }

    /**
     * A Property of a Manager type, which is Compose state so the texts showing it follow it: a number in a float state
     * and a color, an inline class, in a long state of its packed value, behind a property of its own, so that neither
     * boxes when it changes.
     */
    private fun StringBuilder.appendManagerProperty(property: PropertyDefinition, modifiers: String) = when (property) {
        is PropertyDefinition.Number -> appendLine("    ${modifiers}var ${property.name} by mutableFloatStateOf(${initialValueLiteral(property)})")
        is PropertyDefinition.Color -> {
            // Property names have no underscores, so the backing field can't be another Property's name.
            val backingField = "_${property.name}"
            appendLine("    private val $backingField = mutableLongStateOf(${initialValueLiteral(property)}.value.toLong())")
            appendLine("    ${modifiers}var ${property.name}: Color")
            appendLine("        get() = Color($backingField.longValue.toULong())")
            appendLine("        set(value) {")
            appendLine("            $backingField.longValue = value.value.toLong()")
            appendLine("        }")
        }
        is PropertyDefinition.Text, is PropertyDefinition.Toggle, is PropertyDefinition.ActorType, is PropertyDefinition.Sound, is PropertyDefinition.Music,
        is PropertyDefinition.Scene, is PropertyDefinition.Key,
        -> appendLine("    ${modifiers}var ${property.name} by mutableStateOf(${initialValueLiteral(property)})")
        // Named in full, since the functions making a list may be called like one of the Manager's own custom Blocks.
        is PropertyDefinition.NumberList, is PropertyDefinition.TextList -> appendLine("    var ${property.name} by mutableStateOf(kotlin.collections.${initialValueLiteral(property)})")
        is PropertyDefinition.Actor, is PropertyDefinition.Place -> throw IllegalArgumentException("Only a hand-written function takes an Actor or a place.")
    }

    /**
     * The fields of the generated Managers every game has that [needs] ask for, with their classes.
     */
    internal fun ownLookupsOf(needs: Set<BlockNeed>) = listOfNotNull(
        (ActorListsCode.FIELD to ActorListsCode.NAME).takeIf { BlockNeed.ACTOR_LISTS in needs },
        (CastCode.FIELD to CastCode.NAME).takeIf { BlockNeed.CAST in needs },
        (ConversationsCode.FIELD to ConversationsCode.NAME).takeIf { BlockNeed.CONVERSATIONS in needs },
        (SavingCode.FIELD to SavingCode.NAME).takeIf { BlockNeed.PROGRESS in needs },
    )

    internal fun fieldOf(need: BlockNeed) = when (need) {
        BlockNeed.ACTOR_MANAGER -> "$ACTOR_MANAGER_FIELD by manager<ActorManager>()"
        BlockNeed.VIEWPORT_MANAGER -> "$VIEWPORT_MANAGER_FIELD by manager<ViewportManager>()"
        BlockNeed.KEYBOARD_INPUT_MANAGER -> "$KEYBOARD_INPUT_MANAGER_FIELD by manager<KeyboardInputManager>()"
        BlockNeed.STATE_MANAGER -> "$STATE_MANAGER_FIELD by manager<StateManager>()"
        BlockNeed.SCENES -> "$SCENES_FIELD by manager<${ScenesCodeGenerator.SCENES_NAME}>()"
        BlockNeed.AUDIO -> "$AUDIO_FIELD by manager<${AudioCodeGenerator.AUDIO_NAME}>()"
        BlockNeed.MOVEMENT, BlockNeed.NUMBER_TEXT, BlockNeed.BOUNCE_OFF, BlockNeed.DIRECTION, BlockNeed.STEERING, BlockNeed.ANIMATION, BlockNeed.FRAME,
        BlockNeed.ACTOR_LISTS, BlockNeed.CAST, BlockNeed.CONVERSATIONS, BlockNeed.PROGRESS, BlockNeed.ACTORS_OF_TYPE, BlockNeed.CAMERA, BlockNeed.SCALE_TWEEN, BlockNeed.OPACITY_TWEEN, BlockNeed.COLOR_TWEEN, BlockNeed.POSITION_TWEEN, BlockNeed.SIZE, BlockNeed.SCALE, BlockNeed.CHECK_CLOCK, BlockNeed.SENSING,
        BlockNeed.WALKING, BlockNeed.KEEPING_DISTANCE, BlockNeed.TURNING, BlockNeed.START_PLACE, BlockNeed.LOST_ACTOR, BlockNeed.SCENE_STAMP,
        -> null
    }

    internal fun importsOf(need: BlockNeed) = when (need) {
        BlockNeed.ACTOR_MANAGER -> listOf("com.pandulapeter.kubriko.manager.ActorManager")
        BlockNeed.VIEWPORT_MANAGER -> listOf("com.pandulapeter.kubriko.manager.ViewportManager")
        BlockNeed.KEYBOARD_INPUT_MANAGER -> listOf("androidx.compose.ui.input.key.Key", "com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager")
        BlockNeed.STATE_MANAGER -> listOf(STATE_MANAGER_IMPORT)
        BlockNeed.MOVEMENT, BlockNeed.SCENES, BlockNeed.ACTOR_LISTS, BlockNeed.CAST, BlockNeed.CONVERSATIONS, BlockNeed.PROGRESS, BlockNeed.AUDIO, BlockNeed.NUMBER_TEXT, BlockNeed.BOUNCE_OFF, BlockNeed.DIRECTION, BlockNeed.STEERING, BlockNeed.ANIMATION, BlockNeed.FRAME,
        BlockNeed.ACTORS_OF_TYPE, BlockNeed.CAMERA, BlockNeed.SCALE_TWEEN, BlockNeed.OPACITY_TWEEN, BlockNeed.COLOR_TWEEN, BlockNeed.POSITION_TWEEN, BlockNeed.SIZE, BlockNeed.SCALE, BlockNeed.CHECK_CLOCK, BlockNeed.SENSING,
        BlockNeed.WALKING, BlockNeed.KEEPING_DISTANCE, BlockNeed.TURNING, BlockNeed.START_PLACE, BlockNeed.LOST_ACTOR, BlockNeed.SCENE_STAMP,
        -> emptyList()
    }
}
