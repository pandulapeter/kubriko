/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NameUse
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.withPropertyRemoved
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.context.MissingReferenceChecks
import com.pandulapeter.kubrikoCreator.context.ProjectRelations
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.isInProject
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.context.relationKind
import com.pandulapeter.kubrikoCreator.context.relationsOf
import com.pandulapeter.kubrikoCreator.context.typesWithProject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/**
 * Every thing the types of [EveryBlockTypes] name, in every place naming it: a rename follows all of them, a delete leaves
 * none, undoing either brings everything back, the usages list each, and the health checks report each once it is gone. It
 * is made from the traversal of names, so a new place that names something joins by being in [EveryBlockTypes].
 */
@OptIn(EditorMutation::class)
class EveryReferenceTest {
    private val pathsByKind = ProjectRelations(EveryBlockTypes.all, emptyMap()).names.filter { it.use.kind.isResource }.groupBy({ it.use.kind }) { it.use.name }.mapValues { (_, paths) -> paths.distinct() }
    private val audioFiles = AudioFiles(sounds = pathsOf(NamedKind.SOUND), music = pathsOf(NamedKind.MUSIC))

    private fun pathsOf(kind: NamedKind) = pathsByKind[kind].orEmpty()

    private fun CommandContext.file(path: String) = File(project.rootDirectory, "src/commonMain/composeResources/$path").apply { parentFile.mkdirs() }

    private fun TestScope.everything(): CommandContext = testDirectory().let { directory ->
        fun existing(paths: List<String>) = paths.filter { File(directory, "src/commonMain/composeResources/$it").exists() }
        // As the scan after a change finds them.
        fun existingAudio() = AudioFiles(sounds = existing(audioFiles.sounds + "files/sounds/renamed.wav"), music = existing(audioFiles.music + "files/music/renamed.mp3"))
        commandContext(*EveryBlockTypes.all.toTypedArray(), rootDirectory = directory, scannedAudioFiles = ::existingAudio)
    }.also { context ->
        EveryBlockTypes.customEvents.forEach(context.blockTypes!!::putCustomEvent)
        EveryBlockTypes.projectBlocks.forEach(context.blockTypes!!::putProjectBlock)
        val actors = EveryBlockTypes.all.filterIsInstance<ActorTypeDefinition>().joinToString(",") { """{"typeId":"${it.name}","state":"{}"}""" }
        listOf("main", "other").forEach { context.file("files/scenes/$it.json").writeText("[$actors]") }
        (audioFiles.sounds + audioFiles.music + pathsOf(NamedKind.SPRITE) + pathsOf(NamedKind.FONT)).forEach { context.file(it).writeBytes(byteArrayOf(1)) }
        context.scenes.refresh()
    }

    private fun CommandContext.relations() = relationsOf(typesWithProject(), emptyMap())

    private fun CommandContext.subjects() = relations().let { relations -> relations.names.mapNotNull(relations::subjectOf) }.distinct().filter { isInProject(it) }

    private fun CommandContext.snapshot() = listOf(
        blockTypes!!.types.value,
        blockTypes!!.customEvents.value,
        blockTypes!!.projectBlocks.value,
        project.rootDirectory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(project.rootDirectory).invariantSeparatorsPath to it.readBytes().toList() },
    )

    private fun CommandContext.renaming(subject: RelationSubject): Pair<Invocation<*>, RelationSubject>? = when (subject) {
        is RelationSubject.Type -> (if (blockTypes!!.actorType(subject.name) == null) Invocation(RenameManagerType, RenameManagerType.Input(subject.name, "Renamed")) else Invocation(RenameActorType, RenameActorType.Input(subject.name, "Renamed"))) to RelationSubject.Type("Renamed")
        is RelationSubject.Property -> Invocation(EditProperty, EditProperty.Input(subject.owner, subject.name, blockTypes!![subject.owner]!!.properties.first { it.name == subject.name }.withName("renamed"))) to subject.copy(name = "renamed")
        is RelationSubject.Timer -> Invocation(RenameTimer, RenameTimer.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.Routine -> Invocation(RenameRoutine, RenameRoutine.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.State -> Invocation(RenameState, RenameState.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.CustomBlock -> Invocation(RenameCustomBlock, RenameCustomBlock.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.CustomEvent -> Invocation(RenameCustomEvent, RenameCustomEvent.Input(subject.name, "Renamed")) to RelationSubject.CustomEvent("Renamed")
        is RelationSubject.Scene -> Invocation(RenameScene, RenameScene.Input(subject.name, "renamed")) to RelationSubject.Scene("renamed")
        is RelationSubject.Resource -> "${subject.path.substringBeforeLast('/')}/renamed.${subject.path.substringAfterLast('.')}".let { path -> Invocation(RenameResource, RenameResource.Input(subject.path, path)) to RelationSubject.Resource(path) }
        is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Folder -> null
    }

    private fun CommandContext.deleting(subject: RelationSubject): Invocation<*>? = when (subject) {
        is RelationSubject.Type -> if (blockTypes!!.actorType(subject.name) == null) Invocation(DeleteManagerType, DeleteManagerType.Input(subject.name)) else Invocation(DeleteActorType, DeleteActorType.Input(subject.name))
        is RelationSubject.Property -> Invocation(RemoveProperty, RemoveProperty.Input(subject.owner, subject.name))
        is RelationSubject.Timer -> Invocation(DeleteTimer, DeleteTimer.Input(subject.owner, subject.name))
        is RelationSubject.State -> Invocation(DeleteState, DeleteState.Input(subject.owner, subject.name))
        is RelationSubject.CustomBlock -> Invocation(DeleteCustomBlock, DeleteCustomBlock.Input(subject.owner, subject.name))
        is RelationSubject.CustomEvent -> Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(subject.name))
        is RelationSubject.Scene -> Invocation(DeleteScene, DeleteScene.Input(subject.name))
        is RelationSubject.Resource -> Invocation(DeleteResource, DeleteResource.Input(subject.path))
        is RelationSubject.Routine, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Folder -> null
    }

    private fun ProjectRelations.naming(subject: RelationSubject) = names.filter { subjectOf(it) == subject }

    private fun ProjectRelations.rolesNaming(subject: RelationSubject) = naming(subject).groupingBy { it.use.role to it.use.isUsed }.eachCount().toList().sortedBy { it.toString() }

    @Test
    fun everyKindIsNamedInEveryRoleSomewhere() = runTest {
        val names = everything().relations().names
        assertEquals(emptyList(), NameRole.entries - names.mapTo(HashSet()) { it.use.role }, "EveryBlockTypes names nothing for these.")
        assertEquals(emptyList(), NamedKind.entries - names.mapTo(HashSet()) { it.use.kind }, "EveryBlockTypes names none of these.")
        assertEquals(setOf(RelationPlace.Type::class, RelationPlace.Text::class, RelationPlace.CustomEvent::class), names.mapTo(HashSet()) { it.place::class })
    }

    @Test
    fun aRenameIsFollowedEverywhereAndUndone() = runTest(timeout = TIMEOUT) {
        // Undoing leaves the project as it was, so one serves every subject until an undo doesn't.
        var context = everything()
        val mistakes = context.projectMistakes().size
        val checkedKinds = HashSet<Any>()
        val problems = context.subjects().flatMap { subject ->
            val (invocation, renamed) = context.renaming(subject) ?: return@flatMap emptyList()
            invocation.validate(context)?.let { return@flatMap listOfNotNull("$subject can't be renamed: ${it.reason}".takeIf { _ -> it.reason != CommandProblem.PROPERTY_INHERITED }) }
            val before = context.snapshot()
            val places = context.relations().rolesNaming(subject)
            val applied = invocation.apply(context)
            buildList {
                applied.failure?.let { add("$subject failed: ${it.reason}") }
                val relations = context.relations()
                relations.naming(subject).forEach { add("$subject is still named at ${it.place} for ${it.use.role}") }
                relations.rolesNaming(renamed).let { followed -> if (followed != places) add("$subject isn't followed everywhere: ${places - followed.toSet()} became ${followed - places.toSet()}") }
                // Looking through the whole project is slow, and finds the same for each subject renamed by the same command.
                if (checkedKinds.add(invocation.command)) {
                    val mistakesAfter = context.projectMistakes()
                    if (mistakesAfter.size != mistakes) add("$subject leaves mistakes: ${mistakesAfter.map { it.reason }}")
                }
                addAll(context.problemsUndoing(applied, before, "renaming $subject"))
                if (isNotEmpty()) context = everything()
            }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private suspend fun CommandContext.problemsUndoing(applied: Applied, before: List<Any>, what: String): List<String> {
        val inverse = applied.inverse?.copy(isRestoring = true) ?: return listOf("$what has no undo")
        inverse.validate(this)?.let { return listOf("undoing $what is refused: ${it.reason}") }
        inverse.apply(this).failure?.let { return listOf("undoing $what failed: ${it.reason}") }
        return listOf("types", "custom Events", "shared custom Blocks", "files").filterIndexed { index, _ -> snapshot()[index] != before[index] }.map { "undoing $what leaves other $it" }
    }

    @Test
    fun aDeleteLeavesNothingNamingItAndIsUndone() = runTest(timeout = TIMEOUT) {
        var context = everything()
        val problems = context.subjects().flatMap { subject ->
            val invocation = context.deleting(subject) ?: return@flatMap emptyList()
            invocation.validate(context)?.let { return@flatMap listOfNotNull("$subject can't be deleted: ${it.reason}".takeIf { _ -> it.reason !in REFUSED_DELETES }) }
            val before = context.snapshot()
            val applied = invocation.apply(context)
            buildList {
                applied.failure?.let { add("$subject failed: ${it.reason}") }
                val left = context.relations().naming(subject)
                if (!context.isInProject(subject)) left.forEach { add("$subject is still named at ${it.place} for ${it.use.role}") }
                addAll(context.problemsUndoing(applied, before, "deleting $subject"))
                if (isNotEmpty()) context = everything()
            }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun theUsagesListEveryPlace() = runTest(timeout = TIMEOUT) {
        val context = everything()
        val relations = context.relations()
        val problems = context.subjects().flatMap { subject ->
            val listed = context.projectReferences(subject).usagesOf(subject).mapNotNullTo(HashSet()) { (it.place as? UsagePlace.InModel)?.place }
            relations.naming(subject).filter { it.use.relationKind(null) != null && it.place !in listed && it.place.owner != subject }.map { "$subject at ${it.place} for ${it.use.role} isn't listed" }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    @Test
    fun theHealthChecksReportEveryPlaceNamingWhatIsGone() = runTest(timeout = TIMEOUT) {
        val context = everything()
        val types = context.typesWithProject()
        val relations = context.relations()
        val problems = context.subjects().flatMap { subject ->
            val left = types.without(subject) ?: return@flatMap emptyList()
            val gone = context.relationsOf(left, emptyMap())
            val files = audioFiles.copy(sounds = audioFiles.sounds.filter { it != (subject as? RelationSubject.Resource)?.path }, music = audioFiles.music.filter { it != (subject as? RelationSubject.Resource)?.path })
            val scenes = listOf("main", "other").filter { it != (subject as? RelationSubject.Scene)?.name }
            val reported = MissingReferenceChecks.of(left, gone, scenes, files, spriteAndFontPaths = (pathsOf(NamedKind.SPRITE) + pathsOf(NamedKind.FONT)).filter { it != (subject as? RelationSubject.Resource)?.path }).mapTo(HashSet()) { it.detail }
            val isInheritedNow = subject is RelationSubject.Property && relations.naming(subject).any { gone.subjectOf(it) != subject }
            if (isInheritedNow) return@flatMap emptyList()
            relations.naming(subject)
                .filter { it.use.isReportedOnceGone() && it.place.owner !in listOf(subject) }
                .filter { it in gone.names && it.place.toString() !in reported }
                .map { "$subject gone isn't reported at ${it.place}, which names it for ${it.use.role}" }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    private fun NameUse.isReportedOnceGone() = relationKind(null) != null && role != NameRole.DECLARES

    /**
     * [this] with [subject] taken out of the file it is in by hand, or null for what exists as long as it is named, or is a file.
     */
    private fun List<BlockTypeDefinition>.without(subject: RelationSubject): List<BlockTypeDefinition>? = when (subject) {
        is RelationSubject.Type -> filter { it.name != subject.name }
        is RelationSubject.Property -> map { if (it.name == subject.owner) it.withPropertyRemoved(subject.name) else it }
        is RelationSubject.State -> map { if (it is ActorTypeDefinition) it.copy(states = it.states - subject.name) else it }
        is RelationSubject.Routine -> withoutEvents { it.type == EventType.ROUTINE && it.routine == subject.name }
        is RelationSubject.CustomBlock -> withoutEvents { it.type.isCustomBlock && it.name == subject.name }
        is RelationSubject.Scene, is RelationSubject.Resource -> this
        is RelationSubject.CustomEvent, is RelationSubject.Timer, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Folder -> null
    }

    private fun List<BlockTypeDefinition>.withoutEvents(isGone: (EventDefinition) -> Boolean) = map { type -> type.withEvents(type.events.map { if (isGone(it)) EventDefinition(EventType.EVERY_FRAME) else it }) }

    private companion object {
        val TIMEOUT = 5.minutes

        /**
         * A parent whose Events its children run, and the state before one that carries an Actor, are there to stay.
         */
        val REFUSED_DELETES = setOf(CommandProblem.PARENT_EVENT_NOT_COPIED, CommandProblem.STATE_CARRYING_FIRST)
    }
}
