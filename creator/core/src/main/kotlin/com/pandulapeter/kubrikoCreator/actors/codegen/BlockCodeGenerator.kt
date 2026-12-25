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

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FULL_VOLUME
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.KotlinUi
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyPlaceholders
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.SceneValue
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.StoryBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.isInCustomBlockTakingTime
import com.pandulapeter.kubrikoCreator.actors.opensSection
import com.pandulapeter.kubrikoCreator.actors.readsEdges
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.actors.values
import com.pandulapeter.kubrikoCreator.actors.watchesForChange
import kotlin.math.absoluteValue
import kotlin.math.roundToLong

/**
 * Turns the Blocks of an Event into ordinary Kotlin statements, for every kind of block-built type.
 */
public object BlockCodeGenerator {

    internal const val INDENT = "    "
    internal const val NUMBER_TEXT_FUNCTION = "asText"
    internal const val SCENES_FIELD = "generatedScenes"
    internal const val AUDIO_FIELD = "generatedAudio"
    internal const val STATE_MANAGER_FIELD = "stateManager"
    internal const val KEYBOARD_INPUT_MANAGER_FIELD = "keyboardInputManager"
    internal const val REMOVED_FIELD = "isRemoved"
    internal const val BOUNCE_OFF_FUNCTION = "bounceOff"
    internal const val DIRECTION_FUNCTION = "velocityInDirection"
    internal const val STEERING_FUNCTION = "velocityFromKeys"
    internal const val OPACITY_FIELD = "opacity"
    internal const val ANIMATION_FIELD = "animation"
    internal const val ANIMATION_SPEED_FIELD = "animationSpeed"
    internal const val ANIMATION_LOOPING_FIELD = "isAnimationLooping"
    internal const val SET_FRAME_FUNCTION = "setFrame"
    internal const val STEP_ANIMATION_FUNCTION = "stepAnimation"
    internal const val STATE_MANAGER_IMPORT = "com.pandulapeter.kubriko.manager.StateManager"
    internal const val ABSOLUTE_VALUE_IMPORT = "kotlin.math.absoluteValue"
    internal const val SCENE_OFFSET_IMPORT = "com.pandulapeter.kubriko.types.SceneOffset"
    private const val ABSOLUTE_VALUE = "absoluteValue"
    internal const val SCENE_UNIT_EXTENSION_IMPORT = "com.pandulapeter.kubriko.helpers.extensions.sceneUnit"
    internal const val NORMALIZED_IMPORT = "com.pandulapeter.kubriko.helpers.extensions.normalized"
    internal const val LOGGER_IMPORT = "com.pandulapeter.kubriko.logger.Logger"
    internal const val KEY_IMPORT = "androidx.compose.ui.input.key.Key"
    private const val RANDOM_IMPORT = "kotlin.random.Random"
    private const val RANDOM = "Random"

    /**
     * The statements of an Event of [eventType] that runs [blocks]: their sections become Kotlin blocks, closed at the end
     * of the Event if they aren't before, and else or end Blocks that belong to no section become comments. A routine's
     * are a step counter ([RoutineCode]), whose fields start with [routinePrefix].
     *
     * @param checks The numbers of the if Blocks that keep their answer ([CheckCadenceCode]), by their index.
     */
    internal fun eventCode(
        blocks: List<BlockDefinition>,
        eventType: EventType,
        scope: BlockScope,
        checks: Map<Int, Int> = emptyMap(),
        numbering: RuleCode.Numbering = RuleCode.Numbering(),
        keepStates: Boolean = false,
        routinePrefix: String = RoutineCode.PREFIX,
    ): BlockCode = if (eventType.isRoutine || scope.isInCustomBlockTakingTime) RoutineCode(blocks, eventType, scope, routinePrefix).lines else sectionsCode(blocks, eventType, scope, checks, numbering, keepStates)

    /**
     * The statements of [blocks] run one after another in a frame, as [eventCode] describes them.
     */
    internal fun sectionsCode(
        blocks: List<BlockDefinition>,
        eventType: EventType,
        scope: BlockScope,
        checks: Map<Int, Int> = emptyMap(),
        numbering: RuleCode.Numbering = RuleCode.Numbering(),
        keepStates: Boolean = false,
    ): BlockCode {
        val (nesting, openSections) = BlockNesting.of(blocks)
        val scopes = scope.scopesOf(blocks)
        val positions = RuleCode.positionsOf(blocks, scopes, eventType, numbering, scope.parentEventCall)
        val rules = positions.rules
        return blocks.indices.fold(BlockCode.NONE) { code, index ->
            val depth = nesting[index].depth
            code + when (nesting[index].role) {
                BlockNesting.Role.ELSE -> BlockCode(listOf("} else {")).indented(depth)
                BlockNesting.Role.CLOSES -> BlockCode(listOf("}")).indented(depth)
                BlockNesting.Role.STRAY -> BlockCode(listOf(if (blocks[index] == BlockDefinition.Else) "// Else only works once, after an if Block." else "// End only works after a Block that starts a section.")).indented(depth)
                BlockNesting.Role.PLAIN, BlockNesting.Role.OPENS -> rules[index]?.let { position ->
                    (blocks[index] as BlockDefinition.SwitchState).let { switch ->
                        RuleCode.ruleOf(
                            switch = StateCode.switchOf(switch, scopes[index], byRule = true),
                            position = position,
                            state = switch.state,
                            minimumTimeLines = RuleCode.minimumTimeLinesOf(switch, scopes[index], position),
                            keepStates = keepStates,
                            isCarrying = switch.state in scopes[index].carriedActors,
                            isGrouped = numbering.isGrouped,
                            isNoted = scope.notesDecidingRule,
                        ).withValuesOf(switch, scopes[index])
                    }.indented(depth)
                } ?: positions.parentRules[index]?.let { position ->
                    BlockCode(RuleGroupCode.parentRulesLinesOf(checkNotNull(scope.parentEventCall), position)).indented(depth)
                } ?: blockCode(blocks[index], eventType, scopes[index]).let { blockCode ->
                    checks[index]?.let { blockCode.copy(lines = CheckCadenceCode.linesOf(blocks[index] as BlockDefinition.If, it, scopes[index])) } ?: blockCode
                }.indented(depth)
            }
        } + BlockCode((openSections - 1 downTo 0).map { depth -> INDENT.repeat(depth) + "}" })
    }

    /**
     * The statements of [block] in an Event of [eventType]. Blocks that need what only one Event knows become a comment
     * anywhere else, and so do Blocks that need an Actor in a Manager type, so that a definition edited by hand still
     * compiles.
     */
    internal fun blockCode(
        block: BlockDefinition,
        eventType: EventType,
        scope: BlockScope,
    ): BlockCode {
        val kind = BlockKind.of(block)
        val misplaced = CustomBlockRoutineCode.misplacedCommentOf(block, scope)
        return when {
            block is ActingBlock && block.onOther && scope.otherActor == null -> BlockCode(listOf("// This Block acts on the other Actor, and there is none here."))
            kind.needsActor && !(block is ActingBlock && block.onOther) && scope.kind != BlockTypeKind.ACTOR -> BlockCode(listOf("// This Block only works in an Actor type."))
            !kind.isAvailableIn(eventType, scope.kind, hasOther = scope.otherActor != null) -> misplacedCode(block, listOfNotNull(kind.misplacedComment))
            misplaced != null -> misplacedCode(block, listOf(misplaced))
            else -> emittedCode(block, eventType, scope).withValuesOf(block, scope)
        }
    }

    /**
     * These statements of [block] with what the values it takes need, whichever way they are emitted: the Managers they
     * read, their imports, and what the class declares for them.
     */
    internal fun BlockCode.withValuesOf(block: BlockDefinition, scope: BlockScope): BlockCode {
        val values = block.values
        val calls = block.customBlockCalls
        return copy(
            needs = needs + NumberValueCode.needsOf(values.numbers, scope) + PlaceValueCode.needsOf(values.places, scope),
            imports = (if (values.colors.isEmpty()) imports else imports + ColorValueCode.IMPORT) + calls.flatMap { CustomBlockCallCode.importsOf(it, scope) },
            managers = managers + scope.managersReading(values.propertyReferences) + CustomBlockCallCode.managersOf(calls, scope),
        )
    }

    private fun emittedCode(
        block: BlockDefinition,
        eventType: EventType,
        scope: BlockScope,
    ): BlockCode = when (block) {
        is ActingBlock -> ActingBlockCode.of(block, scope)
        is BlockDefinition.MoveWithKeys -> moveWithKeysCode(block, scope)
        BlockDefinition.RunParentEvent -> BlockCode(
            OtherActorCode.parentEventCallOf(scope)?.let { call -> listOfNotNull(call, InteractionCode.RETURN_IF_OFFERED.takeIf { eventType == EventType.OFFER_INTERACTION }) }
                ?: listOf("// Only an Actor type with a parent runs its parent's Event."),
        )
        BlockDefinition.BounceOffEdge -> BlockCode(
            lines = listOf(
                "if (isTouchingLeftEdge && velocity.x.raw < 0f) velocity = SceneOffset(-velocity.x, velocity.y)",
                "if (isTouchingRightEdge && velocity.x.raw > 0f) velocity = SceneOffset(-velocity.x, velocity.y)",
                "if (isTouchingTopEdge && velocity.y.raw < 0f) velocity = SceneOffset(velocity.x, -velocity.y)",
                "if (isTouchingBottomEdge && velocity.y.raw > 0f) velocity = SceneOffset(velocity.x, -velocity.y)",
            ),
            needs = setOf(BlockNeed.MOVEMENT),
            imports = setOf(SCENE_OFFSET_IMPORT),
        )
        BlockDefinition.RemoveSelf -> BlockCode(listOf("$REMOVED_FIELD = true", "actorManager.remove(this)"), needs = setOf(BlockNeed.ACTOR_MANAGER))
        BlockDefinition.BounceOffOther -> OtherActorCode.bounceOffOther(scope)
        BlockDefinition.RemoveOther -> OtherActorCode.removeOther(scope)
        is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber, is BlockDefinition.SetText, is BlockDefinition.SetToggle, is BlockDefinition.SetColorProperty, is ListBlock,
        -> PropertyBlockCode.of(block, scope)
        is BlockDefinition.AddActor -> AddActorCode.of(block, scope)
        is BlockDefinition.MoveTowardsNearest -> MoveTowardsNearestCode.of(block, scope)
        is BlockDefinition.MoveTowardsOther -> OtherActorCode.moveTowardsOther(block, scope)
        is BlockDefinition.StartTimer -> startTimerCode(block, scope)
        is BlockDefinition.StopTimer -> BlockCode(listOf(if (TimerNaming.isValid(block.timer)) "${TimerNaming.remainingField(block.timer)} = 0" else "// Give this Block's Timer a name made of letters and digits."))
        is BlockDefinition.SwitchState -> StateCode.switchOf(block, scope)
        is RoutineBlock -> NamedRoutineCode.codeOf(block, scope)
        is ConversationBlock -> ConversationBlockCode.of(block, scope)
        is StoryBlock -> error("A beat generates ${block::class.simpleName} itself (RoutineCode).")
        is SavingBlock -> SavingCode.codeOf(block, scope)
        is OfferInteraction -> InteractionCode.offerOf(block, scope)
        is BlockDefinition.GoToScene -> KeyValueCode.scene(block.scene, scope)?.let { scene ->
            // A Scene value may name none while the game runs, which goes nowhere rather than to a Scene with no name.
            val line = if (block.scene is SceneValue.Fixed) "$SCENES_FIELD.goTo($scene)" else "$scene.let { _scene -> if (_scene.isNotEmpty()) $SCENES_FIELD.goTo(_scene) }"
            BlockCode(listOf(line), needs = setOf(BlockNeed.SCENES))
        } ?: BlockCode(listOf("// Choose a Scene for this Block."))
        BlockDefinition.RestartScene -> BlockCode(listOf("$SCENES_FIELD.restart()"), needs = setOf(BlockNeed.SCENES))
        is BlockDefinition.PauseGame -> BlockCode(
            lines = listOf(
                "$STATE_MANAGER_FIELD.updateIsRunning(" + when (block.action) {
                    PauseAction.PAUSE -> "false"
                    PauseAction.RESUME -> "true"
                    PauseAction.TOGGLE -> "!$STATE_MANAGER_FIELD.isRunning.value"
                } + ")",
            ),
            needs = setOf(BlockNeed.STATE_MANAGER),
        )
        is BlockDefinition.PlaySound -> AudioBlockCode.playSound(block, scope)
        is BlockDefinition.PlayMusic -> AudioBlockCode.playMusic(block, scope)
        BlockDefinition.StopMusic -> AudioBlockCode.STOP_MUSIC
        CameraBlock.FollowWithCamera -> CameraBlockCode.FOLLOW_WITH_CAMERA
        is CameraBlock.MoveCamera -> CameraBlockCode.moveCamera(block, scope)
        is CameraBlock.ShakeCamera -> CameraBlockCode.shakeCamera(block, scope)
        is CameraBlock.ZoomCamera -> CameraBlockCode.zoomCamera(block, scope)
        is BlockDefinition.SetFrame -> animationCode(scope, BlockNeed.FRAME, "$SET_FRAME_FUNCTION(${NumberValueCode.whole(block.frame, scope)})")
        is BlockDefinition.SetAnimation -> animationCode(scope, BlockNeed.ANIMATION, "$ANIMATION_SPEED_FIELD = ${NumberValueCode.float(block.speed, scope)}", "$ANIMATION_LOOPING_FIELD = ${block.isLooping}")
        is BlockDefinition.Animate -> AnimateCode.animate(block, scope)
        is BlockDefinition.If -> ConditionCode.of(block.condition, scope).let { condition ->
            val unwatched = CheckCadenceCode.UNWATCHED_COMMENT.takeIf { block.whenBecomesTrue && !scope.watchesForChange(block) }
            condition.copy(lines = listOfNotNull(unwatched, "if (${condition.lines.single()}) {"), needs = condition.needs + CheckCadenceCode.needsOf(block, scope))
        }
        is BlockDefinition.Repeat -> BlockCode(listOf("repeat(${NumberValueCode.whole(block.times, scope)}) {"))
        is TimeBlock -> error("A routine generates ${block::class.simpleName} itself (RoutineCode).")
        is BlockDefinition.WithActors -> OtherActorCode.withActors(block, scope)
        BlockDefinition.Else, BlockDefinition.End -> BlockCode.NONE
        is BlockDefinition.CallBlock -> CustomBlockCallCode.of(block, scope)
        is BlockDefinition.SendEvent -> CustomEventCode.send(block, eventType, scope)
        is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle -> CustomBlockCallCode.resultOf(block, scope)
        is NoteBlock -> BlockCode(if (block.text.isBlank()) emptyList() else block.text.lines().map { "// $it".trimEnd() })
        is BlockDefinition.Log -> logCode(block, scope)
        is BlockDefinition.Kotlin -> kotlinCode(block, scope)
    }

    /**
     * The comment a Block that doesn't work where it is becomes, opening a section of its own if it opens one, whose Blocks
     * then run once.
     */
    private fun misplacedCode(block: BlockDefinition, comment: List<String>) = BlockCode(if (block.opensSection) comment + "run {" else comment)

    private fun animationCode(scope: BlockScope, need: BlockNeed, vararg lines: String) = if (scope.isAnimated) {
        BlockCode(lines.toList(), needs = setOf(need))
    } else {
        BlockCode(listOf("// This Block only works in an Actor type whose sprite is cut into frames."))
    }

    /**
     * Starting a Timer for a fixed time is worked out here; any other time is worked out when the Block runs, in the
     * remaining field, which the period then copies. That rounds through `toLong`, which turns a Property that became NaN
     * into the shortest time rather than throwing as `roundToLong` would.
     */
    private fun startTimerCode(block: BlockDefinition.StartTimer, scope: BlockScope): BlockCode {
        if (!TimerNaming.isValid(block.timer)) return BlockCode(listOf("// Give this Block's Timer a name made of letters and digits."))
        val remaining = TimerNaming.remainingField(block.timer)
        val period = TimerNaming.periodField(block.timer)
        val seconds = block.seconds
        return if (seconds is NumberValue.Fixed) {
            val milliseconds = (seconds.value * 1000).roundToLong().coerceAtLeast(1)
            BlockCode(listOf("$remaining = $milliseconds", "$period = ${if (block.isRepeating) milliseconds else 0}"))
        } else {
            BlockCode(
                lines = listOf("$remaining = (${NumberValueCode.float(seconds, scope)} * 1000f + 0.5f).toLong().coerceAtLeast(1)", "$period = ${if (block.isRepeating) remaining else "0"}"),
            )
        }
    }

    /**
     * A position in the Scene, or, if [isRelative], from this Actor's. An edge is where it is in the Scene either way, so
     * only the other coordinate is added to this Actor's.
     */
    internal fun placementCode(x: NumberValue, y: NumberValue, isRelative: Boolean, scope: BlockScope) = when {
        !isRelative -> offsetCode(x, y, scope)
        !x.readsEdges && !y.readsEdges -> "body.position + ${offsetCode(x, y, scope)}"
        else -> "SceneOffset(${relativeCoordinate(x, "x", scope)}, ${relativeCoordinate(y, "y", scope)})"
    }

    private fun relativeCoordinate(value: NumberValue, axis: String, scope: BlockScope) =
        if (value.readsEdges) NumberValueCode.sceneUnit(value, scope) else "body.position.$axis + ${NumberValueCode.sceneUnit(value, scope)}"

    /**
     * Which keys are held is read at the call, so only the Block's own keys are checked, and the speed is an argument,
     * read with no local of the Block in scope.
     */
    private fun moveWithKeysCode(block: BlockDefinition.MoveWithKeys, scope: BlockScope): BlockCode {
        fun held(arrow: String, letter: String) = listOfNotNull(arrow.takeIf { block.keys.usesArrows }, letter.takeIf { block.keys.usesWasd })
            .joinToString(" || ") { "$KEYBOARD_INPUT_MANAGER_FIELD.isKeyPressed(Key.$it)" }
        return BlockCode(
            lines = listOf(
                "velocity = $STEERING_FUNCTION(",
                "${INDENT}speed = ${NumberValueCode.float(block.speed, scope)},",
                "${INDENT}isLeftHeld = ${held("DirectionLeft", "A")},",
                "${INDENT}isRightHeld = ${held("DirectionRight", "D")},",
                "${INDENT}isUpHeld = ${held("DirectionUp", "W")},",
                "${INDENT}isDownHeld = ${held("DirectionDown", "S")},",
                "${INDENT}movesDiagonally = ${block.movesDiagonally},",
                ")",
            ),
            needs = setOf(BlockNeed.MOVEMENT, BlockNeed.KEYBOARD_INPUT_MANAGER, BlockNeed.STEERING),
            imports = setOf(KEY_IMPORT),
        )
    }

    /**
     * Logging allocates on every call, so a released game, which leaves it off, doesn't pay for it. While Kubriko Creator
     * plays the game it also prints, on one line, since only the desktop's session reports what Kubriko's Logger holds,
     * and Creator reads what a game in the browser or on a phone prints instead.
     */
    private fun logCode(block: BlockDefinition.Log, scope: BlockScope): BlockCode {
        val message = templateLiteral(block.message, scope)
        return BlockCode(
            lines = listOf(
                "if (${ManagerTypeCodeGenerator.WIRING_NAME}.${ManagerTypeCodeGenerator.LOGGING_FLAG}) ${message.code}.let { logged ->",
                "    Logger.log(message = logged, source = ${stringLiteral(scope.typeName)})",
                "    println(${stringLiteral("[${scope.typeName}] ")} + logged.replace('\\n', ' '))",
                "}",
            ),
            needs = if (message.usesNumberText) setOf(BlockNeed.NUMBER_TEXT) else emptySet(),
            imports = setOf(LOGGER_IMPORT),
            managers = message.managers,
        )
    }

    /**
     * Each Kotlin Block gets a scope of its own, like GameMaker's code actions, so two of them can declare the same name.
     * Its code may use anything an Actor has, so it gets all of it, and the type of its velocity is imported in an Actor
     * type's file. The import lines it starts with become imports of the file, as Kotlin UI's do ([KotlinUi]).
     */
    private fun kotlinCode(block: BlockDefinition.Kotlin, scope: BlockScope): BlockCode {
        val (imports, statements) = KotlinUi.splitImports(block.code)
        val lines = statements.dropWhile { it.isEmpty() }
        if (lines.isEmpty()) return BlockCode(emptyList(), imports = imports.toSet())
        return BlockCode(
            lines = listOf("run {") + lines.map { if (it.isEmpty()) it else INDENT + it } + "}",
            needs = setOf(BlockNeed.MOVEMENT, BlockNeed.ACTOR_MANAGER, BlockNeed.VIEWPORT_MANAGER),
            imports = imports.toSet() + setOfNotNull(
                SCENE_OFFSET_IMPORT.takeIf { scope.kind == BlockTypeKind.ACTOR },
                ABSOLUTE_VALUE_IMPORT.takeIf { KotlinIdentifiers.find(lines.joinToString("\n")).any { it.name == ABSOLUTE_VALUE } },
                randomImportFor(lines.joinToString("\n"), imports),
            ),
        )
    }

    /**
     * Kotlin's `Random` for [code] that names it without importing a `Random` of its own ([imports]): generated files
     * imported it for every chance condition until the Blocks' randomness moved to the wiring, and Kotlin written since
     * may rely on it.
     */
    internal fun randomImportFor(code: String, imports: Collection<String>) = RANDOM_IMPORT.takeIf {
        imports.none { it.substringAfterLast('.') == RANDOM || it.endsWith(" as $RANDOM") } &&
            KotlinIdentifiers.find(code).any { it.name == RANDOM && it.receiver == null }
    }

    /**
     * A type's own Property by its name, a Manager type's through the field the generated class keeps it in
     * ([managersReachedBy] names that Manager type), and the other Actor's through `other`.
     */
    internal fun propertyExpression(reference: PropertyReference, scope: BlockScope) = reference.manager.let { owner ->
        when {
            owner == null || scope.isOwn(owner) -> reference.name
            owner in scope.actorTypeNames -> OtherActorCode.propertyExpression(reference, scope)
            else -> "${scope.managerField(owner)}.${reference.name}"
        }
    }

    /**
     * The other Manager type a Property of [manager] is reached through, if it isn't the type's own.
     */
    internal fun managersReachedBy(manager: String?, scope: BlockScope) = setOfNotNull(scope.managerReached(manager))

    /**
     * A string literal for text whose placeholders show Properties.
     *
     * @param usesNumberText Whether it shows a number through [NUMBER_TEXT_FUNCTION].
     * @param managers The other Manager types whose Properties it shows.
     * @param values The expressions of what its placeholders show, in their order.
     * @param resourceText The text as a string resource has it, with `%1$s` for the first of [values].
     */
    internal data class TemplateLiteral(
        val code: String,
        val usesNumberText: Boolean,
        val managers: Set<String>,
        val values: List<String>,
        val resourceText: String,
    )

    /**
     * [text] as a string literal in which each placeholder ([PropertyPlaceholders]) is the value of its Property (a whole
     * number without its ".0", through [NUMBER_TEXT_FUNCTION]). Braces around anything else stay as they are.
     */
    internal fun templateLiteral(text: String, scope: BlockScope): TemplateLiteral {
        var end = 0
        var usesNumberText = false
        val managers = mutableSetOf<String>()
        val values = mutableListOf<String>()
        val resourceText = StringBuilder()
        val code = buildString {
            append('"')
            PropertyPlaceholders.find(text).forEach { placeholder ->
                // A color has no words to show, so its placeholder stays as it is written, as an unknown name's does.
                val property = scope.propertyOf(placeholder)?.takeUnless { it is PropertyDefinition.Color } ?: return@forEach
                appendEscaped(text.substring(end, placeholder.range.first))
                values += propertyExpression(PropertyReference(placeholder.name, PropertyKind.of(property), placeholder.manager), scope) + when (property) {
                    is PropertyDefinition.Number -> ".$NUMBER_TEXT_FUNCTION()"
                    is PropertyDefinition.NumberList -> ".joinToString { it.$NUMBER_TEXT_FUNCTION() }"
                    is PropertyDefinition.TextList -> ".joinToString()"
                    else -> ""
                }
                append("\${").append(values.last())
                resourceText.append(text, end, placeholder.range.first).append("%${values.size}\$s")
                if (property is PropertyDefinition.Number || property is PropertyDefinition.NumberList) usesNumberText = true
                append('}')
                managers += managersReachedBy(placeholder.manager, scope)
                end = placeholder.range.last + 1
            }
            appendEscaped(text.substring(end))
            append('"')
        }
        return TemplateLiteral(code, usesNumberText, managers, values, resourceText.append(text, end, text.length).toString())
    }

    public fun stringLiteral(text: String): String = buildString {
        append('"')
        appendEscaped(text)
        append('"')
    }

    private fun StringBuilder.appendEscaped(text: String) {
        text.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '$' -> append("\\$")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(character)
            }
        }
    }

    internal fun initialValueLiteral(property: PropertyDefinition) = when (property) {
        is PropertyDefinition.Number -> floatLiteral(property.initialValue)
        is PropertyDefinition.Text -> stringLiteral(property.initialValue)
        is PropertyDefinition.Toggle -> property.initialValue.toString()
        is PropertyDefinition.Color -> "Color(${colorLiteral(property.initialValue)})"
        is PropertyDefinition.ActorType -> stringLiteral(property.initialValue)
        is PropertyDefinition.AudioFile -> stringLiteral(property.initialValue)
        is PropertyDefinition.Scene -> stringLiteral(property.initialValue)
        is PropertyDefinition.Key -> KeyValueCode.literalOf(property.initialValue) ?: "Key.Unknown"
        is PropertyDefinition.NumberList -> ListCode.literal(property.initialValue.map(::floatLiteral), "Float")
        is PropertyDefinition.TextList -> ListCode.literal(property.initialValue.map(::stringLiteral), "String")
        is PropertyDefinition.Actor, is PropertyDefinition.Place -> throw IllegalArgumentException("Only a hand-written function takes an Actor or a place.")
    }

    internal fun offsetCode(x: NumberValue, y: NumberValue, scope: BlockScope) = "SceneOffset(${NumberValueCode.sceneUnit(x, scope)}, ${NumberValueCode.sceneUnit(y, scope)})"

    internal fun unitLiteral(value: Float) = "${floatLiteral(value)}.sceneUnit"

    internal fun floatLiteral(value: Float) = when {
        !value.isFinite() -> "0f"
        value == value.toLong().toFloat() && value.absoluteValue < 1e9f -> "${value.toLong()}f"
        else -> "${value}f"
    }

    internal fun colorLiteral(color: Long) = "0x" + (color and 0xFFFFFFFFL).toString(16).uppercase().padStart(8, '0')
}
