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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NameUse
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.withPropertyRemoved
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DeleteTimer
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameCustomBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameRoutine
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameTimer
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.conversations.DeleteConversation
import com.pandulapeter.kubrikoCreator.commands.conversations.RenameConversation
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.managerTypes.DeleteManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RenameManagerType
import com.pandulapeter.kubrikoCreator.commands.resources.DeleteResource
import com.pandulapeter.kubrikoCreator.commands.resources.RenameResource
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.RenameScene
import com.pandulapeter.kubrikoCreator.commands.storylines.DeleteBeat
import com.pandulapeter.kubrikoCreator.commands.storylines.RenameBeat
import com.pandulapeter.kubrikoCreator.context.MissingReferenceChecks
import com.pandulapeter.kubrikoCreator.context.ProjectRelations
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.context.isInProject
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.context.projectReferences
import com.pandulapeter.kubrikoCreator.context.relationKind
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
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

    /**
     * What an Actor of the type called [name] saves for each of its Properties that a Scene keeps a value of.
     */
    private fun savedStateOf(name: String) = buildJsonObject {
        val types = EveryBlockTypes.all.filterIsInstance<ActorTypeDefinition>()
        // Another type's, so that deleting it leaves this Actor.
        val otherTypes = generateSequence(types.indexOfFirst { it.name == name }) { it + 1 }.drop(1).map { types[it % types.size].name }.iterator()
        ActorTypeFamily(types).propertiesOf(name).forEach { property ->
            when (property) {
                is PropertyDefinition.Number -> put(property.name, 2f)
                is PropertyDefinition.Text -> put(property.name, "saved")
                is PropertyDefinition.Toggle -> put(property.name, true)
                is PropertyDefinition.ActorType -> put(property.name, otherTypes.next())
                is PropertyDefinition.Sound -> put(property.name, audioFiles.sounds.first())
                is PropertyDefinition.Music -> put(property.name, audioFiles.music.first())
                else -> Unit
            }
        }
    }

    /**
     * @param isGenerated Whether the types are kept in files with their code, as a project's are, rather than in memory.
     */
    private fun TestScope.everything(isGenerated: Boolean = false): CommandContext = testDirectory().let { directory ->
        fun existing(paths: List<String>) = paths.filter { File(directory, "src/commonMain/composeResources/$it").exists() }
        // As the scan after a change finds them.
        fun existingAudio() = AudioFiles(sounds = existing(audioFiles.sounds + "files/sounds/renamed.wav"), music = existing(audioFiles.music + "files/music/renamed.mp3"))
        val repository = if (isGenerated) {
            File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
            checkNotNull(BlockTypeStore.open(directory)).apply {
                EveryBlockTypes.all.forEach { save(it) }
                EveryBlockTypes.customEvents.forEach { saveDefinition(DefinitionKinds.CUSTOM_EVENTS, it) }
                EveryBlockTypes.cast.forEach { saveDefinition(DefinitionKinds.CAST, it) }
                EveryBlockTypes.conversations.forEach { saveDefinition(DefinitionKinds.CONVERSATIONS, it) }
                EveryBlockTypes.projectBlocks.forEach { saveDefinition(DefinitionKinds.PROJECT_BLOCKS, it) }
                regenerateAll()
            }
        } else {
            FakeBlockTypeRepository(EveryBlockTypes.all).apply {
                EveryBlockTypes.customEvents.forEach { saveDefinition(DefinitionKinds.CUSTOM_EVENTS, it) }
                EveryBlockTypes.cast.forEach { saveDefinition(DefinitionKinds.CAST, it) }
                EveryBlockTypes.conversations.forEach { saveDefinition(DefinitionKinds.CONVERSATIONS, it) }
                EveryBlockTypes.projectBlocks.forEach { saveDefinition(DefinitionKinds.PROJECT_BLOCKS, it) }
            }
        }
        commandContext(blockTypes = blockTypesController(repository = repository, writeDelayInMilliseconds = if (isGenerated) 1 else 0), rootDirectory = directory, scannedAudioFiles = ::existingAudio)
    }.also { context ->
        val actors = EveryBlockTypes.all.filterIsInstance<ActorTypeDefinition>().map { SceneActorEntry(it.name, savedStateOf(it.name).toString(), it.name) }
        listOf("main", "other").forEach { context.file("files/scenes/$it.json").writeText(Json.encodeToString(actors)) }
        val named = EveryBlockTypes.all.map { ".kubriko/${if (it is ActorTypeDefinition) "actors" else "managers"}/${it.name}.json" } +
            (listOf("files/scenes/main.json", "files/scenes/other.json") + pathsByKind.values.flatten()).map { "src/commonMain/composeResources/$it" }
        File(context.project.rootDirectory, "screenplay/story.md").apply { parentFile.mkdirs() }.writeText(named.joinToString("\n", "# Story\n\n", "\n") { "- [this](${if (' ' in it) "<../$it>" else "../$it"})" })
        context.screenplay.refresh()
        (audioFiles.sounds + audioFiles.music + pathsOf(NamedKind.SPRITE) + pathsOf(NamedKind.FONT)).forEach { context.file(it).writeBytes(byteArrayOf(1)) }
        context.scenes.refresh()
    }

    /**
     * Adds what names the things of [renaming]'s new names before anything is called that, as an agent's edit or a merge
     * can leave: a type's Blocks, a Scene's Actors, and a page. The Scene and the page are laid out as nothing of
     * Creator's is, so that rewriting them shows.
     */
    private fun CommandContext.withNewNamesNamedAlready() = apply {
        val blocks = listOf(
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Renamed")),
            BlockDefinition.GoToScene("renamed"),
            BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/renamed.wav")),
            BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/renamed.mp3")),
            BlockDefinition.Log("{RenamedManager.score}"),
            BlockDefinition.Kotlin("println(Renamed::class); RenamedManager.score"),
        )
        blockTypes!!.put(ActorTypeDefinition(name = "Dangling", sprite = "drawable/renamed.png", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "RenamedEvent", blocks = blocks))))
        file("files/scenes/dangling.json").writeText("""[ {"typeId": "Renamed", "state": "{}"}, {"typeId": "RenamedManager", "state": "{}"} ]""")
        val named = listOf(".kubriko/actors/Renamed.json", ".kubriko/managers/RenamedManager.json") +
            listOf("files/scenes/renamed.json", "files/sounds/renamed.wav", "files/music/renamed.mp3", "drawable/renamed.png").map { "src/commonMain/composeResources/$it" }
        File(project.rootDirectory, "screenplay/dangling.md").writeText(named.joinToString("\n", "# Dangling\n\n", "\n") { "* [that]( ../$it )" })
        screenplay.refresh()
        scenes.refresh()
    }

    private fun CommandContext.relations() = ProjectRelations.of(model, emptyMap())

    private fun CommandContext.subjects() = relations().let { relations -> relations.names.mapNotNull(relations::subjectOf) }.distinct().filter { isInProject(it) }

    private fun CommandContext.snapshot() = listOf(
        blockTypes!!.types.value,
        blockTypes!!.customEvents.value,
        blockTypes!!.cast.value,
        blockTypes!!.projectBlocks.value,
        blockTypes!!.model.value.conversations,
        project.rootDirectory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(project.rootDirectory).invariantSeparatorsPath to it.readBytes().toList() },
    )

    private fun CommandContext.renaming(subject: RelationSubject): Pair<Invocation<*>, RelationSubject>? = when (subject) {
        is RelationSubject.Type -> (if (blockTypes!!.actorType(subject.name) == null) Invocation(RenameManagerType, RenameManagerType.Input(subject.name, "RenamedManager")) else Invocation(RenameActorType, RenameActorType.Input(subject.name, "Renamed"))).let { it to RelationSubject.Type(if (it.command == RenameManagerType) "RenamedManager" else "Renamed") }
        is RelationSubject.Property -> Invocation(EditProperty, EditProperty.Input(subject.owner, subject.name, blockTypes!![subject.owner]!!.properties.first { it.name == subject.name }.withName("renamed"))) to subject.copy(name = "renamed")
        is RelationSubject.Timer -> Invocation(RenameTimer, RenameTimer.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.Routine -> Invocation(RenameRoutine, RenameRoutine.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.State -> Invocation(RenameState, RenameState.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.CustomBlock -> Invocation(RenameCustomBlock, RenameCustomBlock.Input(subject.owner, subject.name, "renamed")) to subject.copy(name = "renamed")
        is RelationSubject.CustomEvent -> Invocation(RenameCustomEvent, RenameCustomEvent.Input(subject.name, "RenamedEvent")) to RelationSubject.CustomEvent("RenamedEvent")
        is RelationSubject.CastMember -> Invocation(RenameCastMember, RenameCastMember.Input(subject.name, "RenamedMember")) to RelationSubject.CastMember("RenamedMember")
        is RelationSubject.Beat -> Invocation(RenameBeat, RenameBeat.Input(subject.name, "RenamedBeat")) to RelationSubject.Beat("RenamedBeat")
        is RelationSubject.Conversation -> Invocation(RenameConversation, RenameConversation.Input(subject.name, "RenamedConversation")) to RelationSubject.Conversation("RenamedConversation")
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
        is RelationSubject.CastMember -> Invocation(DeleteCastMember, DeleteCastMember.Input(subject.name))
        is RelationSubject.Beat -> Invocation(DeleteBeat, DeleteBeat.Input(subject.name))
        is RelationSubject.Conversation -> Invocation(DeleteConversation, DeleteConversation.Input(subject.name))
        is RelationSubject.Scene -> Invocation(DeleteScene, DeleteScene.Input(subject.name))
        is RelationSubject.Resource -> Invocation(DeleteResource, DeleteResource.Input(subject.path))
        is RelationSubject.Routine -> Invocation(DeleteRoutine, DeleteRoutine.Input(subject.owner, subject.name))
        is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Folder -> null
    }

    private fun ProjectRelations.naming(subject: RelationSubject) = names.filter { subjectOf(it) == subject }

    private fun ProjectRelations.rolesNaming(subject: RelationSubject) = naming(subject).groupingBy { it.use.role to it.use.isUsed }.eachCount().toList().sortedBy { it.toString() }

    @Test
    fun everyKindIsNamedInEveryRoleSomewhere() = runTest {
        val names = everything().relations().names
        assertEquals(emptyList(), NameRole.entries - names.mapTo(HashSet()) { it.use.role }, "EveryBlockTypes names nothing for these.")
        assertEquals(emptyList(), NamedKind.entries - names.mapTo(HashSet()) { it.use.kind }, "EveryBlockTypes names none of these.")
        assertEquals(setOf(RelationPlace.Type::class, RelationPlace.Text::class, RelationPlace.CustomEvent::class, RelationPlace.CastMember::class), names.mapTo(HashSet()) { it.place::class })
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
            val outsideTypes = context.outsideTypes().renamed(subject, renamed, ActorTypeFamily(context.blockTypes!!.actorTypes.value))
            val places = context.relations().rolesNaming(subject)
            val applied = invocation.apply(context)
            buildList {
                applied.failure?.let { add("$subject failed: ${it.reason}") }
                val relations = context.relations()
                relations.naming(subject).forEach { add("$subject is still named at ${it.place} for ${it.use.role}") }
                relations.rolesNaming(renamed).let { followed -> if (followed != places) add("$subject isn't followed everywhere: ${places - followed.toSet()} became ${followed - places.toSet()}") }
                if (context.outsideTypes() != outsideTypes) add("$subject isn't followed in the Scenes or the screenplay")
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

    @Test
    fun undoingARenameLeavesWhatNamedTheNewNameBeforeIt() = runTest(timeout = TIMEOUT) {
        var context = everything().withNewNamesNamedAlready()
        val problems = context.subjects().flatMap { subject ->
            val rename = context.renaming(subject)?.first?.takeIf { it.validate(context) == null } ?: return@flatMap emptyList()
            val before = context.snapshot()
            val applied = rename.apply(context)
            buildList {
                applied.failure?.let { add("$subject failed: ${it.reason}") }
                val after = context.snapshot()
                val undo = checkNotNull(applied.inverse).copy(isRestoring = true)
                undo.validate(context)?.let { add("undoing renaming $subject is refused: ${it.reason}") }
                val undone = undo.apply(context)
                if (context.snapshot() != before) add("undoing renaming $subject leaves other ${context.differencesFrom(before)}")
                val redone = checkNotNull(undone.inverse).copy(isRestoring = true).apply(context)
                if (context.snapshot() != after) add("renaming $subject again leaves other ${context.differencesFrom(after)}")
                checkNotNull(redone.inverse).copy(isRestoring = true).apply(context)
                if (context.snapshot() != before) add("undoing renaming $subject again leaves other ${context.differencesFrom(before)}")
                if (isNotEmpty()) context = everything().withNewNamesNamedAlready()
            }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    /**
     * What each Actor of a Scene is and saves, and the screenplay's page.
     */
    private fun CommandContext.outsideTypes() = sceneActors() to File(project.rootDirectory, "screenplay/story.md").readText()

    private fun CommandContext.sceneActors() = (scenes.read("main") ?: scenes.read("renamed") ?: scenes.read("other")).let { Json.decodeFromString<List<SceneActorEntry>>(checkNotNull(it)) }
        .map { it.typeId to Json.parseToJsonElement(it.state).jsonObject.toMap() }

    /**
     * Where the main Scene or the screenplay's page still has [subject], once it is deleted.
     */
    private fun CommandContext.leftOutsideTypes(subject: RelationSubject): String? {
        val name = when (subject) {
            is RelationSubject.Type -> subject.name
            is RelationSubject.CastMember -> subject.name
            is RelationSubject.Resource -> subject.path
            is RelationSubject.Scene -> return "linked from a page".takeIf { "scenes/${subject.name}.json)" in outsideTypes().second }
            else -> return null
        }
        val (actors, page) = outsideTypes()
        return when {
            actors.any { (type, _) -> type == name } -> "an Actor's type"
            actors.any { (_, state) -> JsonPrimitive(name) in state.values } -> "a saved value"
            "/$name)" in page || "/$name>)" in page || "/$name.json)" in page -> "linked from a page"
            else -> null
        }
    }

    /**
     * [this] with [subject] called what [renamed] is: the Actors of a type, the values naming it, a Property's own values in
     * its family, and the page's links to its file.
     */
    private fun Pair<List<Pair<String, Map<String, JsonElement>>>, String>.renamed(subject: RelationSubject, renamed: RelationSubject, family: ActorTypeFamily): Pair<List<Pair<String, Map<String, JsonElement>>>, String> {
        val (actors, page) = this
        fun List<Pair<String, Map<String, JsonElement>>>.withValue(old: String, new: String) = map { (type, state) -> type to state.mapValues { (_, value) -> if (value == JsonPrimitive(old)) JsonPrimitive(new) else value } }
        return when (subject) {
            is RelationSubject.Type -> (renamed as RelationSubject.Type).let { new ->
                actors.withValue(subject.name, new.name).map { (type, state) -> (if (type == subject.name) new.name else type) to state } to page.replace("/${subject.name}.json)", "/${new.name}.json)")
            }
            is RelationSubject.Property -> actors.map { (type, state) ->
                type to if (type in family.familyOf(subject.owner)) state.mapKeys { (name, _) -> if (name == subject.name) (renamed as RelationSubject.Property).name else name } else state
            } to page
            is RelationSubject.Scene -> actors to page.replace("scenes/${subject.name}.json)", "scenes/${(renamed as RelationSubject.Scene).name}.json)")
            is RelationSubject.Resource -> (renamed as RelationSubject.Resource).let { new -> actors.withValue(subject.path, new.path) to page.replace("/${subject.path})", "/${new.path})").replace("/${subject.path}>)", "/${new.path}>)") }
            else -> this
        }
    }

    private suspend fun CommandContext.problemsUndoing(applied: Applied, before: List<Any>, what: String): List<String> {
        val inverse = applied.inverse?.copy(isRestoring = true) ?: return listOf("$what has no undo")
        inverse.validate(this)?.let { return listOf("undoing $what is refused: ${it.reason}") }
        inverse.apply(this).failure?.let { return listOf("undoing $what failed: ${it.reason}") }
        return differencesFrom(before).map { "undoing $what leaves other $it" }
    }

    private fun CommandContext.differencesFrom(before: List<Any>) = SNAPSHOT_PARTS.filterIndexed { index, _ -> snapshot()[index] != before[index] }

    @Test
    fun theProjectIsGeneratedAgainAfterItsRenamesAndTheirUndo() = runTest(timeout = TIMEOUT) {
        val context = everything(isGenerated = true)
        val before = context.snapshot()
        // One of each kind, all generated together, since generating this many Blocks takes a second.
        val renames = context.subjects().mapNotNull { context.renaming(it)?.first }.filter { it.validate(context) == null }.distinctBy { it.command }
        val applied = renames.map { rename ->
            assertNull(rename.validate(context), "$rename")
            rename.apply(context).also { assertNull(it.failure, "$rename") }
        }
        assertTrue(context.blockTypes!!.awaitWrites())
        assertEquals(context.blockTypes!!.types.value.toSet(), checkNotNull(BlockTypeStore.open(context.project.rootDirectory)).load().types.toSet())
        val undone = applied.reversed().mapNotNull { change -> change.inverse?.copy(isRestoring = true)?.let { it.validate(context) ?: it.apply(context).failure } }
        assertEquals(emptyList(), undone)
        assertTrue(context.blockTypes!!.awaitWrites())
        assertEquals(before, context.snapshot())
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
                context.leftOutsideTypes(subject)?.let { add("$subject is still $it") }
                addAll(context.problemsUndoing(applied, before, "deleting $subject"))
                if (isNotEmpty()) context = everything()
            }
        }
        assertEquals("", problems.joinToString("\n"))
    }

    /**
     * What deletes [subject], a type or a file, leaving what refers to it.
     */
    private fun CommandContext.deletingOnly(subject: RelationSubject): Invocation<*> = when (val input = checkNotNull(deleting(subject)).input) {
        is DeleteActorType.Input -> Invocation(DeleteActorType, input.copy(keepsUsages = true))
        is DeleteManagerType.Input -> Invocation(DeleteManagerType, input.copy(keepsUsages = true))
        is DeleteResource.Input -> Invocation(DeleteResource, input.copy(keepsUsages = true))
        is DeleteScene.Input -> Invocation(DeleteScene, input.copy(keepsUsages = true))
        else -> error("A folder holds no $subject.")
    }

    @Test
    fun deletingManyThingsTogetherLeavesWhatDeletingThemOneByOneDoes() = runTest(timeout = TIMEOUT) {
        val contents = everything().let { context -> context.subjects().filter { it is RelationSubject.Type || it is RelationSubject.Resource || it is RelationSubject.Scene } }
        // Each kind of thing a folder holds, all of them and every other one.
        val folders = contents.groupBy { it::class to (it is RelationSubject.Type && EveryBlockTypes.all.first { type -> type.name == it.name } is ActorTypeDefinition) }.values
            .flatMap { group -> listOf(group, group.filterIndexed { index, _ -> index % 2 == 0 }, group.filterIndexed { index, _ -> index % 2 == 1 }) }.filter { it.size > 1 }.distinct()
        assertTrue(folders.size >= 6)
        folders.forEach { folder ->
            val oneByOne = everything()
            val family = ActorTypeFamily(oneByOne.blockTypes!!.actorTypes.value)
            val deleted = folder.sortedByDescending { subject -> (subject as? RelationSubject.Type)?.let { family.ancestorsOf(it.name).size } ?: 0 }.filter { subject ->
                val invocation = checkNotNull(oneByOne.deleting(subject))
                invocation.validate(oneByOne) == null && invocation.apply(oneByOne).failure == null
            }
            val together = everything()
            val before = together.snapshot()
            val applied = together.deleteWithUsages(deleted, deleted.map { together.deletingOnly(it) })
            assertNull(applied.failure)
            SNAPSHOT_PARTS.forEachIndexed { index, what -> assertEquals(oneByOne.snapshot()[index], together.snapshot()[index], "Other $what without $deleted") }
            assertEquals(emptyList(), together.problemsUndoing(applied, before, "deleting $deleted"))
        }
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
        val types = context.model.typesWithStandIns
        val relations = context.relations()
        val problems = context.subjects().flatMap { subject ->
            val left = types.without(subject) ?: return@flatMap emptyList()
            val gone = ProjectRelations.of(context.model.withTypes(left), emptyMap())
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
        is RelationSubject.Beat -> withoutEvents { it.trigger.beat == subject.name }
        is RelationSubject.Conversation -> withoutEvents { it.type == EventType.CONVERSATION && it.name == subject.name }
        is RelationSubject.Scene, is RelationSubject.Resource -> this
        is RelationSubject.CustomEvent, is RelationSubject.CastMember, is RelationSubject.Timer, is RelationSubject.Page, is RelationSubject.Image, is RelationSubject.Folder -> null
    }

    private fun List<BlockTypeDefinition>.withoutEvents(isGone: (EventDefinition) -> Boolean) = map { type -> type.withEvents(type.events.map { if (isGone(it)) EventDefinition(EventType.EVERY_FRAME) else it }) }

    private companion object {
        val TIMEOUT = 5.minutes

        /**
         * What a snapshot of the project holds, in its order.
         */
        val SNAPSHOT_PARTS = listOf("types", "custom Events", "the cast", "shared custom Blocks", "conversations", "files")

        /**
         * A parent whose Events its children run, and the state before one that carries an Actor, are there to stay.
         */
        val REFUSED_DELETES = setOf(CommandProblem.PARENT_EVENT_NOT_COPIED, CommandProblem.STATE_CARRYING_FIRST)
    }
}
