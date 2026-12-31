/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Holds the check of the project to every reason a command refuses something for: a new one doesn't compile until [reachOf]
 * says whether a file can hold it, and one a file can hold has to be reported.
 */
class EveryContentRuleReachesTheAiTest {

    @Test
    fun theProjectTheMistakesArePutIntoHasNone() = runTest {
        assertEquals(emptyList(), contextOf(Project()).projectMistakes())
    }

    @Test
    fun everyMistakeAFileCanHoldIsReported() = runTest {
        val unreported = CommandProblem.entries.filter { problem -> (reachOf(problem) as? InFiles)?.let { problem !in problemsOf(it.breakIt(Project())) } == true }
        assertEquals(emptyList(), unreported)
    }

    /**
     * A new type is refused for what the check of the project says of it, by the first of its rules. One written in Kotlin is refused
     * for that alone, before any of them.
     */
    @Test
    fun aNewTypeIsHeldToTheRulesTheFilesAre() = runTest {
        val valid = Project()
        val refused = CommandProblem.entries.filter { problem ->
            val broken = (reachOf(problem) as? InFiles)?.breakIt?.invoke(valid) ?: return@filter false
            val changed = broken.types.filterNot { it in valid.types }.singleOrNull() ?: return@filter false
            if (changed.events.any { it.kotlinBody }) return@filter false
            val expected = problemsOf(broken)
            val before = contextOf(broken.copy(actorTypes = broken.actorTypes.filter { it !== changed }, managerType = broken.managerType.takeIf { it !== changed }, actors = emptyList()))
            val rejection = when (changed) {
                is ActorTypeDefinition -> CreateActorType.validate(before, changed)
                is ManagerTypeDefinition -> CreateManagerType.validate(before, changed)
                else -> error("$changed can't be created.")
            }
            assertTrue(rejection != null && rejection.reason in expected, "$problem: creating ${changed.name} says $rejection, and the check says $expected.")
            true
        }
        assertTrue(refused.size > 20, "$refused")
    }

    private suspend fun TestScope.problemsOf(project: Project) = contextOf(project).projectMistakes().mapNotNull { it.problem }

    @OptIn(EditorMutation::class)
    private suspend fun TestScope.contextOf(project: Project): CommandContext {
        val repository = FakeBlockTypeRepository(project.types).apply {
            kotlinParents = listOf(KotlinParent("game.Walker", "Walker.kt", properties = listOf(PropertyDefinition.Number("pace")), memberNames = setOf("stride")))
            storedCustomEvents[project.customEvent.name] = project.customEvent
            storedProjectBlocks[checkNotNull(project.projectBlock.name)] = project.projectBlock
            storedDefinitions(DefinitionKinds.CAST)[project.castMember.name] = project.castMember
        }
        return commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() }).also { it.scenes.write("main", project.actors) }
    }

    /**
     * A project without a mistake, which the rows of [reachOf] each put one into, as a file edited by hand would.
     */
    private data class Project(
        val actorTypes: List<ActorTypeDefinition> = listOf(
            ActorTypeDefinition(
                name = "Enemy",
                properties = listOf(PropertyDefinition.Number("hp")),
                states = listOf("idle", "chasing"),
                carriedActors = listOf(CarriedActor(state = "chasing", actorType = "Wall")),
                events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"), EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(PropertyDefinition.Number("strength")))),
            ),
            ActorTypeDefinition(name = "Bat", parent = "Enemy"),
            ActorTypeDefinition(name = "Thing", isOnlyParent = true),
            ActorTypeDefinition(name = "Wall", interacts = Interactor()),
        ),
        val managerType: ManagerTypeDefinition? = ManagerTypeDefinition(name = "Hud", properties = listOf(PropertyDefinition.Number("score"))),
        val customEvent: CustomEventDefinition = CustomEventDefinition(name = "Hit", parameters = listOf(PropertyDefinition.Number("damage"))),
        val projectBlock: EventDefinition = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble"),
        val castMember: CastMemberDefinition = CastMemberDefinition(name = "Smith", actorType = "Enemy"),
        val actors: List<SceneActorEntry> = listOf(SceneActorEntry("Wall", "{}", "a1")),
    ) {
        val types: List<BlockTypeDefinition> get() = actorTypes + listOfNotNull(managerType)

        fun actor(name: String, change: ActorTypeDefinition.() -> ActorTypeDefinition) = copy(actorTypes = actorTypes.map { if (it.name == name) it.change() else it })

        fun enemyWith(vararg added: EventDefinition) = actor("Enemy") { copy(events = events + added) }

        fun manager(change: ManagerTypeDefinition.() -> ManagerTypeDefinition) = copy(managerType = managerType?.change())

        fun placing(actor: SceneActorEntry) = copy(actors = actors + actor)

        fun roar(vararg parameters: PropertyDefinition) = EventDefinition(EventType.CUSTOM_BLOCK, name = "roar", parameters = parameters.toList())

        fun everyFrame(vararg locals: PropertyDefinition) = EventDefinition(EventType.EVERY_FRAME, locals = locals.toList())
    }

    /**
     * Where a reason to refuse something can come up.
     */
    private sealed interface Reach

    /**
     * A file can hold it, as [breakIt] puts it there, and the check of the project reports it.
     */
    private class InFiles(val breakIt: Project.() -> Project) : Reach

    /**
     * A Block can hold it, and [ProjectMistakesTest] holds the check to saying of each Block what editing it does.
     */
    private data object InABlock : Reach

    /**
     * A file can hold it, and reading the file already says so.
     */
    private data object ReadingTheFile : Reach

    /**
     * Only what a command is asked for or what it would take away from a project, or the state of the editor, can be it.
     */
    private data object OnlyACommand : Reach

    private fun reachOf(problem: CommandProblem): Reach = when (problem) {
        CommandProblem.ACTOR_ID_LETTER_BEYOND_A_TO_Z -> InFiles { placing(SceneActorEntry("Wall", "{}", "fal\u00e1")) }
        CommandProblem.ACTOR_ID_INVALID -> InFiles { placing(SceneActorEntry("Wall", "{}", "a 2")) }
        CommandProblem.ACTOR_TYPE_ONLY_PARENT -> InFiles { placing(SceneActorEntry("Thing", "{}", "a2")) }
        CommandProblem.DESCRIPTION_INVALID -> InFiles { actor("Wall") { copy(description = "Two\nlines") } }
        CommandProblem.NUMBER_INVALID -> InFiles { actor("Wall") { copy(properties = listOf(PropertyDefinition.Number("hp", Float.NaN))) } }
        CommandProblem.CODE_CHANGED, CommandProblem.CODE_NOT_SHOWN_AGAIN, CommandProblem.CODE_UNREADABLE -> OnlyACommand
        CommandProblem.PARENT_CYCLE -> InFiles { actor("Wall") { copy(parent = "Bat") }.actor("Enemy") { copy(parent = "Wall") } }
        CommandProblem.KOTLIN_PARENT_MISSING -> InFiles { actor("Wall") { copy(parent = "game.Missing") } }
        CommandProblem.KOTLIN_MANAGER_PARENT_MISSING -> InFiles { manager { copy(parent = "game.Missing") } }
        CommandProblem.KOTLIN_PARENT_CLASH -> InFiles { actor("Wall") { copy(parent = "game.Walker", properties = listOf(PropertyDefinition.Number("stride"))) } }
        CommandProblem.KOTLIN_PARENT_NEEDS -> InFiles { actor("Wall") { copy(parent = "game.Walker") } }
        CommandProblem.PARENT_PROPERTY_KIND -> InFiles { actor("Bat") { copy(properties = listOf(PropertyDefinition.Text("hp"))) } }
        CommandProblem.SIZE_INVALID -> InFiles { actor("Wall") { copy(width = -1f) } }
        CommandProblem.TEXT_SIZE_INVALID -> InFiles { manager { copy(texts = listOf(ScreenTextDefinition("Score", size = 0f))) } }
        CommandProblem.TEXT_CONDITION_NOT_ALLOWED -> InFiles { manager { copy(texts = listOf(ScreenTextDefinition("Score", shownWhen = ConditionDefinition.InState("idle")))) } }
        CommandProblem.INTERACTOR_TAKEN -> InFiles { actor("Enemy") { copy(interacts = Interactor()) } }
        CommandProblem.STATE_SPELLED_TWICE -> InFiles { actor("Bat") { copy(states = listOf("chaSing")) } }
        CommandProblem.ROUTINE_TAKEN -> InFiles { enemyWith(EventDefinition(EventType.STATE_ROUTINE, state = "idle"), EventDefinition(EventType.STATE_ROUTINE, state = "idle")) }
        CommandProblem.STATE_CARRYING_FIRST -> InFiles { actor("Enemy") { copy(carriedActors = listOf(CarriedActor(state = "idle", actorType = "Wall"))) } }
        CommandProblem.CUSTOM_EVENT_PARAMETER_IS_LOCAL -> InFiles { enemyWith(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", locals = listOf(PropertyDefinition.Number("damage")))) }
        CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER -> InFiles { actor("Bat") { copy(properties = listOf(PropertyDefinition.Number("damage"))) } }
        CommandProblem.PARAMETER_TAKEN -> InFiles { enemyWith(roar(PropertyDefinition.Number("power"), PropertyDefinition.Number("Power"))) }
        CommandProblem.PARAMETER_IS_PROPERTY -> InFiles { enemyWith(roar(PropertyDefinition.Number("hp"))) }
        CommandProblem.PROPERTY_IS_PARAMETER -> InFiles { enemyWith(roar(PropertyDefinition.Number("hp"))) }
        CommandProblem.KOTLIN_BODY_IN_FAMILY -> InFiles { enemyWith(EventDefinition(EventType.CUSTOM_BLOCK, name = "roar", kotlinBody = true)) }
        CommandProblem.ROUTINE_NAME_TAKEN -> InFiles { enemyWith(EventDefinition(EventType.ROUTINE, routine = "patrol"), EventDefinition(EventType.ROUTINE, routine = "patrol")) }
        CommandProblem.PROJECT_BLOCK_KOTLIN_BODY -> InFiles { copy(projectBlock = projectBlock.copy(kotlinBody = true)) }
        CommandProblem.PROPERTY_KIND_NOT_ALLOWED -> InFiles { actor("Wall") { copy(properties = listOf(PropertyDefinition.Scene("next"))) } }
        CommandProblem.PARAMETER_KIND_NOT_ALLOWED -> InFiles { enemyWith(roar(PropertyDefinition.NumberList("powers"))) }
        CommandProblem.LOCAL_KIND_NOT_ALLOWED -> InFiles { enemyWith(everyFrame(PropertyDefinition.Color("tint"))) }
        CommandProblem.LOCAL_TAKEN -> InFiles { enemyWith(everyFrame(PropertyDefinition.Number("count"), PropertyDefinition.Number("count"))) }
        CommandProblem.LOCAL_IS_PROPERTY -> InFiles { enemyWith(everyFrame(PropertyDefinition.Number("hp"))) }
        CommandProblem.PROPERTY_IS_LOCAL -> InFiles { enemyWith(everyFrame(PropertyDefinition.Number("count"))).actor("Bat") { copy(properties = listOf(PropertyDefinition.Number("count"))) } }
        CommandProblem.SENTENCE_INVALID -> InFiles { enemyWith(roar().copy(sentence = "Two\nlines")) }
        CommandProblem.SENTENCE_PARAMETER_UNKNOWN -> InFiles { enemyWith(roar(PropertyDefinition.Number("power")).copy(sentence = "Roar by {volume}")) }
        CommandProblem.SENTENCE_PARAMETER_UNKNOWN_NO_PARAMETERS -> InFiles { enemyWith(roar().copy(sentence = "Roar by {power}")) }
        CommandProblem.SENTENCE_PARAMETER_REPEATED -> InFiles { enemyWith(roar(PropertyDefinition.Number("power")).copy(sentence = "Roar {power} {power}")) }
        CommandProblem.CATEGORY_INVALID -> InFiles { enemyWith(roar().copy(category = "Two\nlines")) }
        CommandProblem.CUSTOM_BLOCK_SIGNATURE_IN_FAMILY -> InFiles { actor("Bat") { copy(events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "explode"))) } }
        CommandProblem.CAST_MEMBER_WITHOUT_TYPE -> InFiles { copy(castMember = castMember.copy(actorType = "")) }
        CommandProblem.CAST_MEMBER_OF_OTHER_TYPE -> InFiles { placing(SceneActorEntry("Bat", SMITH, "a2")) }
        CommandProblem.CAST_MEMBER_PLACED_ALREADY -> InFiles { placing(SceneActorEntry("Enemy", SMITH, "a2")).placing(SceneActorEntry("Enemy", SMITH, "a3")) }
        CommandProblem.COLORS_COUNT, CommandProblem.COLORS_NOT_OPAQUE, CommandProblem.ANIMATED_COLOR_NOT_OPAQUE,
        CommandProblem.SPEED_RANDOM_EVERY_FRAME, CommandProblem.SCALE_NEGATIVE, CommandProblem.OPACITY_OUT_OF_RANGE,
        CommandProblem.VOLUME_OUT_OF_RANGE, CommandProblem.ZOOM_OUT_OF_RANGE, CommandProblem.SIZE_NEGATIVE, CommandProblem.SHAKE_NEGATIVE,
        CommandProblem.NUMBER_EDGE_NOT_TAKEN, CommandProblem.NUMBER_EDGE_ACROSS, CommandProblem.CUSTOM_BLOCK_RECURSION,
        CommandProblem.CUSTOM_EVENT_LOOP, CommandProblem.CUSTOM_EVENT_SENT_OFF_THE_FRAME, CommandProblem.ARGUMENT_OF_OTHER_KIND,
        CommandProblem.NEW_ACTOR_VALUES_WITHOUT_TYPE, CommandProblem.NEW_ACTOR_VALUE_OF_OTHER_KIND, CommandProblem.NEW_ACTOR_VALUE_REPEATED,
        CommandProblem.ARGUMENT_REPEATED, CommandProblem.PROJECT_BLOCK_ROUTINE, CommandProblem.PROJECT_BLOCK_TIMER,
        CommandProblem.CONVERSATION_TIMER, CommandProblem.CONVERSATION_PARTNER_NOT_FITTING, CommandProblem.SECTION_NAME_TAKEN,
        CommandProblem.BLOCK_IN_KOTLIN_BODY, CommandProblem.CHOICE_UNKNOWN, CommandProblem.ACTOR_NOT_HERE, CommandProblem.CUSTOM_BLOCK_WITHOUT_OTHER, CommandProblem.KOTLIN_BODY_WITH_OTHER, CommandProblem.PROPERTY_CALLED,
        CommandProblem.RESULT_NOT_GIVEN -> InABlock
        CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS, CommandProblem.CONVERSATIONS_ONLY, CommandProblem.SCENE_CONTENT_INVALID, CommandProblem.SCENE_INVALID -> ReadingTheFile
        CommandProblem.WRITTEN_HEADING_UNKNOWN,
        CommandProblem.CAST_MEMBER_VALUE, CommandProblem.CAST_MEMBER_TYPE_NOT_FITTING, CommandProblem.TURN_CANCELLED, CommandProblem.RUN_DECLINED, CommandProblem.RUN_WAITS_FOR_USER, CommandProblem.ACTOR_ID_EMPTY,
        CommandProblem.ACTOR_ID_REPEATED, CommandProblem.ACTOR_ID_TAKEN, CommandProblem.ACTOR_TYPE_HAS_CHILDREN,
        CommandProblem.PARENT_EVENT_NOT_COPIED, CommandProblem.ONLY_PARENT_HAS_ACTORS, CommandProblem.ACTORS_EMPTY,
        CommandProblem.ALREADY_UNDER_VERSION_CONTROL, CommandProblem.AUDIO_FOLDER_RESERVED, CommandProblem.BLOCK_SECTION_MARKER_BETWEEN_EVENTS,
        CommandProblem.BLOCK_SECTION_UNENDED_NOT_LAST, CommandProblem.BLOCKS_NOTHING_TO_REPLACE, CommandProblem.COMPOSABLE_FILE_TAKEN,
        CommandProblem.COMPOSABLE_NOT_WRITTEN, CommandProblem.COMPOSABLE_NAME_INVALID, CommandProblem.CHANGE_PARTLY_UNDONE,
        CommandProblem.CHANGE_MISSING, CommandProblem.CHANGED_BESIDE, CommandProblem.CHANGED_MEANWHILE, CommandProblem.CHANGED_OUTSIDE, CommandProblem.CHANGES_NOT_WRITTEN,
        CommandProblem.COMMIT_BEING_SIGNED, CommandProblem.COMMIT_CONFLICTS, CommandProblem.COMMIT_MESSAGE_EMPTY, CommandProblem.DOCUMENT_NOT_MOVED, CommandProblem.DOCUMENT_TAKEN,
        CommandProblem.DOCUMENT_TOO_LONG, CommandProblem.DOCUMENT_UNREADABLE, CommandProblem.FAILED, CommandProblem.GENERATED_CODE_NOT_WRITTEN,
        CommandProblem.GENERATED_CODE_PAUSED, CommandProblem.INPUT_INVALID, CommandProblem.NO_ACTOR_TYPES, CommandProblem.NO_REPOSITORY,
        CommandProblem.PROJECT_CLOSED, CommandProblem.NOT_CHANGED_BY_HAND, CommandProblem.NOT_A_GENERATED_FILE, CommandProblem.CONVERT_MANAGER_TYPE,
        CommandProblem.CONVERT_IN_A_FAMILY, CommandProblem.CONVERT_KOTLIN_BODY, CommandProblem.CONVERT_NAMED_ELSEWHERE,
        CommandProblem.CONVERT_NOT_GENERATED, CommandProblem.CONVERT_CLASS_EXISTS, CommandProblem.CONVERT_CHANGED_SINCE_SHOWN,
        CommandProblem.CONVERT_FAILED, CommandProblem.CONVERT_SERIALIZATION_BY_HAND, CommandProblem.NAME_UNCHANGED,
        CommandProblem.NAME_DIFFERS_ONLY_IN_CASE, CommandProblem.NOTHING_TO_COMMIT, CommandProblem.SIGNING_CANCELLED,
        CommandProblem.PLAY_DURATION_INVALID, CommandProblem.PLAY_TARGET_MISSING, CommandProblem.FIRST_SCENE_NOT_FOLLOWED,
        CommandProblem.GAME_ENTRY_POINT_MISSING, CommandProblem.GAME_ENTRY_POINT_ELSEWHERE, CommandProblem.TOOL_MISSING, CommandProblem.NO_TOOLS, CommandProblem.TOOLS_UNKNOWN,
        CommandProblem.GAME_SETTINGS_UNAVAILABLE, CommandProblem.PAGE_NOT_UTF8, CommandProblem.PAGE_NOT_MOVED, CommandProblem.MENTIONS_NOT_FOLLOWED,
        CommandProblem.MARKDOWN_MISSING, CommandProblem.PAGE_IMAGE_SOURCE, CommandProblem.PAGE_IMAGE_OUTSIDE_PROJECT,
        CommandProblem.PAGE_IMAGE_UNREADABLE, CommandProblem.SETTINGS_FILE_UNREADABLE, CommandProblem.PLAN_OUTSIDE_PANEL,
        CommandProblem.PLAN_INVALID, CommandProblem.SUMMARY_INVALID, CommandProblem.QUESTION_INVALID, CommandProblem.PAGE_TAKEN,
        CommandProblem.PAGE_TOO_LONG, CommandProblem.PROJECT_SETTINGS_EMPTY, CommandProblem.PROJECT_SETTINGS_UNAVAILABLE,
        CommandProblem.PROPERTY_INHERITED, CommandProblem.PROPERTY_KIND_CHANGED, CommandProblem.PROPERTY_KIND_IN_DESCENDANT,
        CommandProblem.PROPERTY_VALUE_INVALID, CommandProblem.RESOURCE_CONTENT_MISMATCH, CommandProblem.RESOURCE_SAMPLE_RATE, CommandProblem.RESOURCE_SOUND_LENGTH, CommandProblem.RESOURCE_NOT_ADDED, CommandProblem.RESOURCE_KIND_CHANGED,
        CommandProblem.RESOURCE_AUDIO_NOT_FOLLOWED, CommandProblem.RESOURCE_NAMED_IN_CODE, CommandProblem.RESOURCE_FOLDER_NOT_MOVED,
        CommandProblem.RESOURCE_NOT_MOVED_BACK, CommandProblem.RESOURCE_NOT_DELETED, CommandProblem.RESOURCE_NOT_MOVED,
        CommandProblem.RESOURCE_PATH_INVALID, CommandProblem.RESOURCE_SOURCE_EXTENSION, CommandProblem.RESOURCE_SOURCE_UNREADABLE,
        CommandProblem.RESOURCE_TAKEN, CommandProblem.RELATIONS_SUBJECT, CommandProblem.SCENE_ACTOR_NOT_BLOCK_BUILT,
        CommandProblem.SCENE_MARKER_WITHOUT_GENERATED_CODE, CommandProblem.SCENE_MARKER_ONLY_POSITION_AND_NAME,
        CommandProblem.SCENE_ACTOR_WITHOUT_POSITION, CommandProblem.SCENE_ACTOR_NOT_CREATED, CommandProblem.SCENE_IS_FIRST,
        CommandProblem.SCENE_VALUES_NOTHING_TO_CHANGE, CommandProblem.SCENE_VALUE_NAMED_TWICE, CommandProblem.TIMER_TAKEN,
        CommandProblem.INTERACTOR_USED, CommandProblem.INTERACTOR_OFFER_READ, CommandProblem.INTERACTOR_SETTING_WITHOUT_INTERACTING,
        CommandProblem.CARRIED_ACTOR_USED, CommandProblem.RULE_UNKNOWN, CommandProblem.RULE_TARGET_NOT_DECIDING, CommandProblem.RULE_OTHER_SECTIONS,
        CommandProblem.RULE_ALREADY_THERE, CommandProblem.RULE_OTHER_GROUP, CommandProblem.RULE_SECTION_UNENDED_NOT_LAST,
        CommandProblem.CUSTOM_BLOCK_RECURSION_IN_FAMILY, CommandProblem.CUSTOM_EVENT_SENT_BY_MANAGER, CommandProblem.CUSTOM_EVENT_SENDER_USED,
        CommandProblem.CUSTOM_EVENT_PARAMETER_STILL_CHECKED, CommandProblem.PARAMETER_STILL_CHECKED, CommandProblem.KOTLIN_BODY_HAS_BLOCKS,
        CommandProblem.PROJECT_BLOCK_NOT_MOVED, CommandProblem.KOTLIN_BODY_NOT_MADE, CommandProblem.KOTLIN_BODY_NOT_COPIED, CommandProblem.KOTLIN_BODY_FILE_TAKEN,
        CommandProblem.KOTLIN_BODY_NOT_WRITTEN, CommandProblem.LOCAL_NOTHING_TO_SET, CommandProblem.LOCAL_STILL_CHECKED,
        CommandProblem.NAMED_WITHOUT_TYPE, CommandProblem.NAMED_WITHOUT_GROUP, CommandProblem.RESULT_STILL_READ,
        CommandProblem.RESULT_OF_CUSTOM_BLOCK_TAKING_TIME, CommandProblem.RESULT_RETURNED_IN_KOTLIN, CommandProblem.RESULT_CALLED_IN_KOTLIN, CommandProblem.OTHER_ACTOR_CALLED_IN_KOTLIN,
        CommandProblem.RESULT_BLOCKS_LEFT, CommandProblem.UPGRADE_BY_HAND, CommandProblem.UPGRADE_CHANGED_SINCE_SHOWN,
        CommandProblem.UPGRADE_NOT_NEEDED, CommandProblem.UPGRADE_NOT_WRITTEN, CommandProblem.FOLDER_EXISTS, CommandProblem.FOLDER_TOP,
        CommandProblem.FOLDER_INTO_ITSELF, CommandProblem.FOLDER_ALREADY_THERE, CommandProblem.FOLDER_NOT_EMPTY, CommandProblem.GAME_COMMAND_FAILED,
        CommandProblem.GAME_DURATION_INVALID, CommandProblem.GAME_KEYS_COUNT, CommandProblem.GAME_KEYS_OR_STEPS, CommandProblem.GAME_STEPS_COUNT,
        CommandProblem.GAME_STEPS_DURATION, CommandProblem.GAME_NO_ANSWER, CommandProblem.GAME_NOT_ON_DESKTOP, CommandProblem.GAME_NOT_RUNNING,
        CommandProblem.GAME_UNSUPPORTED, CommandProblem.INTERNAL, CommandProblem.FILE_NOT_PUT_IN_FOLDER, CommandProblem.SCENE_FOLDER_RESERVED,
        CommandProblem.FILE_MISSING, CommandProblem.FILE_TAKEN, CommandProblem.FILE_NOT_RENAMED, CommandProblem.FILE_TOO_LARGE_TO_DELETE, CommandProblem.FILE_CLASS_NAMED,
        CommandProblem.SCENE_NAME_TAKEN, CommandProblem.SCENE_NOT_MOVED, CommandProblem.SCENE_NAMED_IN_CODE,
        CommandProblem.BLOCKS_PART_OF_SECTION, CommandProblem.BLOCKS_CHANGE_OWN_VALUE, CommandProblem.BLOCKS_CHANGE_KEPT_VALUE,
        CommandProblem.BLOCKS_USE_OWN_VALUE, CommandProblem.BLOCKS_RETURN, CommandProblem.BLOCKS_RUN_PARENT_EVENT,
        CommandProblem.BLOCKS_DECIDE_STATE, CommandProblem.BLOCKS_NAME_EVENT_VALUE,
        CommandProblem.BLOCKS_NAME_MISSING_IN_OWNER, CommandProblem.BLOCKS_CHECKED_NOW_AND_THEN,
        CommandProblem.PARAMETER_OF_DIFFERENT_VALUES, CommandProblem.CUSTOM_BLOCK_OUT_OF_REACH,
        CommandProblem.BLOCK_NOT_A_CALL, CommandProblem.BLOCKS_BACK_FROM_ANOTHER_TYPE,
        CommandProblem.BLOCKS_BACK_FROM_REPLACED, CommandProblem.BLOCKS_BACK_NOT_THE_SAME,
        CommandProblem.BLOCKS_BACK_PARAMETER, CommandProblem.BLOCKS_BACK_DECIDE_STATE -> OnlyACommand
    }

    private companion object {
        const val SMITH = """{"castMember":"Smith"}"""
    }
}
