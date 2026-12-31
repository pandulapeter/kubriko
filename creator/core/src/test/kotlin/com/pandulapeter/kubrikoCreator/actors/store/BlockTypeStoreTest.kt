/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionSets
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.AudioCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.GeneratedFile
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SpritesCodeGenerator
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectFolderGoneException
import com.pandulapeter.kubrikoCreator.project.VersionCatalog
import com.pandulapeter.kubrikoCreator.sprites.SpriteFolderStore
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.testing.withoutListing
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(EditorMutation::class)
class BlockTypeStoreTest {
    private val root = createTempDirectory().toFile()
    private val generated = File(root, "src/commonMain/kotlin/com/example/game/generated")
    private val ball = ActorTypeDefinition(
        name = "Ball",
        events = listOf(EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.BounceOffEdge))),
    )

    private fun optIn(settings: String = """{ "packageName": "com.example.game" }""") = File(root, ".kubriko/project.json").apply {
        parentFile.mkdirs()
        writeText(settings)
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aProjectWithoutSettingsHasNoStore() {
        assertNull(BlockTypeStore.open(root))
    }

    @Test
    fun savingWritesTheDefinitionItsClassAndTheRegistry() {
        optIn()
        val store = assertNotNull(BlockTypeStore.open(root))
        store.saveAndRegenerate(ball)
        assertTrue(File(root, ".kubriko/actors/Ball.json").isFile)
        assertEquals(ActorTypeCodeGenerator.generateActorType(ball, "com.example.game"), File(generated, "Ball.kt").readText())
        assertContains(File(generated, "GeneratedActorTypes.kt").readText(), "Ball.metadata,")
    }

    @Test
    fun aWriteAfterTheRootIsGoneFailsWithoutCreatingIt() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        root.deleteRecursively()
        assertFailsWith<ProjectFolderGoneException> { store.save(ball) }
        assertFailsWith<ProjectFolderGoneException> { store.delete("Ball") }
        assertFailsWith<ProjectFolderGoneException> { store.regenerate(ProjectModel.EMPTY.copy(types = listOf(ball))) }
        assertFailsWith<ProjectFolderGoneException> { store.createFolder(BlockTypeKind.ACTOR, "toys") }
        assertFalse(root.exists())
    }

    @Test
    fun typesLiveInFoldersAndMovingOneLeavesNoCopyBehind() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball.withFolder("toys/round"))
        assertTrue(File(root, ".kubriko/actors/toys/round/Ball.json").isFile)
        assertEquals(listOf(ball.withFolder("toys/round")), store.load().types)
        assertEquals(setOf("toys", "toys/round"), store.folders(BlockTypeKind.ACTOR))
        store.saveAndRegenerate(ball.withFolder("toys"))
        assertFalse(File(root, ".kubriko/actors/toys/round/Ball.json").exists())
        assertEquals(listOf(ball.withFolder("toys")), store.load().types)
        store.createFolder(BlockTypeKind.MANAGER, "rules")
        assertEquals(setOf("rules"), store.folders(BlockTypeKind.MANAGER))
        // A folder with a type in it stays; an empty one goes, with its empty folders.
        store.deleteFolder(BlockTypeKind.ACTOR, "toys")
        assertEquals(setOf("toys", "toys/round"), store.folders(BlockTypeKind.ACTOR))
        store.deleteAndRegenerate("Ball")
        store.deleteFolder(BlockTypeKind.ACTOR, "toys")
        assertEquals(emptySet(), store.folders(BlockTypeKind.ACTOR))
    }

    @Test
    fun theCodeGeneratedForACustomEventIsTheSameInAnyFolder() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val hit = CustomEventDefinition("Hit", description = "Something hit it.")
        val receiver = ball.copy(events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
        fun generatedWith(event: CustomEventDefinition): Map<String, String> {
            store.regenerate(ProjectModel.EMPTY.copy(types = listOf(receiver), definitions = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, listOf(event))))
            return generated.walkTopDown().filter { it.isFile }.associate { it.name to it.readText() }
        }
        val inNoFolder = generatedWith(hit)
        assertTrue("Hit.kt" in inNoFolder || inNoFolder.values.any { "Hit" in it })
        assertEquals(inNoFolder, generatedWith(hit.copy(folder = "combat/melee")))
    }

    @Test
    fun savedDefinitionsLoadBackSortedByName() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val wall = ActorTypeDefinition(name = "Wall", shape = ActorShape.RECTANGLE, color = 0xFF000000)
        store.saveAndRegenerate(wall)
        store.saveAndRegenerate(ball)
        assertEquals(listOf(ball, wall), store.load().types)
    }

    @Test
    fun savingAgainOverwritesTheDefinitionAndItsClass() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        store.saveAndRegenerate(ball.copy(shape = ActorShape.RECTANGLE))
        assertEquals(listOf(ball.copy(shape = ActorShape.RECTANGLE)), store.load().types)
        assertContains(File(generated, "Ball.kt").readText(), "RectangleLook(")
    }

    @Test
    fun deletingRemovesTheDefinitionAndItsClassAndUpdatesTheRegistry() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        store.deleteAndRegenerate("Ball")
        assertTrue(store.load().types.isEmpty())
        assertFalse(File(generated, "Ball.kt").exists())
        assertFalse("Ball" in File(generated, "GeneratedActorTypes.kt").readText())
    }

    @Test
    fun regeneratingRestoresEveryGeneratedFile() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        generated.deleteRecursively()
        store.regenerateAll()
        assertTrue(File(generated, "Ball.kt").isFile)
        assertTrue(File(generated, "GeneratedActorTypes.kt").isFile)
    }

    @Test
    fun regeneratingAfterASpritesSheetChangedRewritesItsTypesCode() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball.copy(sprite = "drawable/ball.png"))
        assertFalse("AnimatedSprite" in File(generated, "Ball.kt").readText())
        SpriteFolderStore(root, OwnWrites()).setSheet("ball", SpriteSheet(frameWidth = 8, frameHeight = 8, frameCount = 2, framesPerRow = 2))
        store.regenerateAll()
        assertContains(File(generated, "Ball.kt").readText(), "AnimatedSprite.fromAtlas(")
    }

    @Test
    fun regeneratingAfterTheKubrikoVersionChangedRewritesHowSoundsArePlayed() {
        optIn()
        val catalog = File(root, VersionCatalog.FILE).apply { parentFile.mkdirs() }
        catalog.writeText("[versions]\nkubriko = \"0.8.0\"\n")
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball.copy(events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/hit.wav")))))))
        assertContains(File(generated, "GeneratedAudio.kt").readText(), "    fun playSound(path: String) {\n")
        catalog.writeText("[versions]\nkubriko = \"0.9.0\"\n")
        store.regenerateAll()
        assertContains(File(generated, "GeneratedAudio.kt").readText(), "    fun playSound(path: String, volume: Float = 1f) {\n")
    }

    @Test
    fun regeneratingAProjectWithoutActorTypesStillWritesTheRegistryAndTheSceneSettings() {
        optIn()
        BlockTypeStore.open(root)!!.regenerateAll()
        assertContains(File(generated, "GeneratedActorTypes.kt").readText(), "        SceneSettings.metadata,\n")
        assertTrue(File(generated, "SceneSettings.kt").isFile)
    }

    @Test
    fun theGeneratedPathIsRelativeToTheProject() {
        optIn()
        assertEquals("src/commonMain/kotlin/com/example/game/generated", BlockTypeStore.open(root)!!.generatedPath)
    }

    @Test
    fun theScenesAreLoadedFromComposeResourcesNextToTheSourceFolderOfItsModule() {
        optIn()
        assertEquals("src/commonMain/composeResources/files/scenes", BlockTypeStore.open(root)!!.scenePath)
        optIn("""{ "packageName": "com.example.game", "sourceDirectory": "shared/src/commonMain/kotlin" }""")
        assertEquals("shared/src/commonMain/composeResources/files/scenes", BlockTypeStore.open(root)!!.scenePath)
        optIn("""{ "packageName": "com.example.game", "sourceDirectory": "kotlin" }""")
        assertEquals("composeResources/files/scenes", BlockTypeStore.open(root)!!.scenePath)
    }

    @Test
    fun theSourceFolderComesFromTheSettings() {
        optIn("""{ "packageName": "io.game", "sourceDirectory": "shared/src/commonMain/kotlin" }""")
        BlockTypeStore.open(root)!!.saveAndRegenerate(ball)
        assertTrue(File(root, "shared/src/commonMain/kotlin/io/game/generated/Ball.kt").isFile)
    }

    @Test
    fun definitionsAreStoredAsReadableJsonThatSurvivesUnknownFields() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val ball = ball.copy(color = 0xFF6060AA, description = "The ball the player bounces off the paddle, again and again, until it is lost.")
        store.saveAndRegenerate(ball)
        val file = File(root, ".kubriko/actors/Ball.json")
        val text = file.readText()
        assertContains(text, "\n  \"name\": \"Ball\",")
        assertContains(text, "\"type\": \"bounceOffEdge\"")
        assertContains(text, "\"color\": \"#6060AA\"")
        assertFalse("null" in text, text)
        file.writeText(text.replace("\"name\": \"Ball\",", "\"name\": \"Ball\", \"addedLater\": true,"))
        assertEquals(listOf(ball), store.load().types)
    }

    @Test
    fun collisionEventsCompileOnlyWhileTheirOtherActorTypeExists() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ActorTypeDefinition(name = "Paddle"))
        store.saveAndRegenerate(ball.copy(events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Paddle", blocks = listOf(BlockDefinition.BounceOffOther)))))
        assertContains(File(generated, "Ball.kt").readText(), "is Paddle ->")
        store.deleteAndRegenerate("Paddle")
        assertFalse("Paddle" in File(generated, "Ball.kt").readText())
        store.saveAndRegenerate(ActorTypeDefinition(name = "Paddle"))
        assertContains(File(generated, "Ball.kt").readText(), "is Paddle ->")
    }

    @Test
    fun generatedCodeChangedByHandIsKeptAndReported() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        assertEquals(emptySet(), store.saveAndRegenerate(ball))
        val file = File(generated, "Ball.kt")
        val editedByHand = file.readText().replace("override val body = state.body", "override val body = state.body // tuned")
        file.writeText(editedByHand)
        assertEquals(setOf("Ball"), store.saveAndRegenerate(ball.copy(shape = ActorShape.RECTANGLE)))
        assertEquals(editedByHand, file.readText())
        assertEquals(setOf("Ball"), store.regenerateAll().changedByHand)
    }

    @Test
    fun theWiringDescribesTheStatesOnlyOfClassesThatAreAsGenerated() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val wiring = File(generated, "KubrikoWiring.kt")
        store.saveAndRegenerate(ball)
        assertContains(wiring.readText(), "    fun describe(actor: Actor): Map<String, String>? = null\n")
        val file = File(generated, "Ball.kt")
        val generatedText = file.readText()
        file.writeText("$generatedText// tuned\n")
        store.saveAndRegenerate(ball.copy(states = listOf("rolling")))
        assertContains(wiring.readText(), "    fun describe(actor: Actor): Map<String, String>? = null\n")
        file.writeText(generatedText)
        store.regenerateAll()
        assertContains(wiring.readText(), "        is Ball -> _describe(\n            state = when (actor.currentState) {\n                Ball.STATE_ROLLING -> \"rolling\"\n                else -> null\n            },\n            rule = -1,\n        )\n")
    }

    @Test
    fun theRulesOfAChildNoteThemselvesOnlyWhereTheClassOfItsFamilyHasTheFieldForIt() {
        optIn()
        val rules = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("grazing"))))
        BlockTypeStore.open(root)!!.saveAndRegenerate(ActorTypeDefinition(name = "Animal", states = listOf("grazing"), events = rules))
        BlockTypeStore.open(root)!!.saveAndRegenerate(ActorTypeDefinition(name = "Deer", parent = "Animal", events = rules))
        val animal = File(generated, "Animal.kt")
        val deer = File(generated, "Deer.kt")
        assertContains(deer.readText(), "_decidedBy = ")
        animal.appendText("// tuned\n")
        BlockTypeStore.open(root)!!.regenerateAll()
        assertContains(deer.readText(), "_decidedBy = ")
        animal.writeText(animal.readText().replace("_decidedBy", "_older"))
        val store = BlockTypeStore.open(root)!!
        store.regenerateAll()
        assertFalse("_decidedBy" in deer.readText())
        assertContains(deer.readText(), "_heldAt")
        store.regenerateAll(overwriting = setOf("Animal"))
        assertContains(deer.readText(), "_decidedBy = ")
    }

    @Test
    fun generatedCodeSomeoneElseReplacedIsNotAsLeftUntilItIsGeneratedAgain() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val registry = File(generated, "GeneratedActorTypes.kt")
        store.regenerateAll()
        val older = registry.readText()
        store.save(ball)
        store.regenerateAll()
        assertTrue(store.isGeneratedCodeAsLeft())
        val ballFile = File(generated, "Ball.kt")
        val ballCode = ballFile.readText()
        registry.writeText(older)
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertContains(registry.readText(), "Ball.metadata,")
        assertTrue(store.isGeneratedCodeAsLeft())
        val byHand = ballCode.replace("override val body = state.body", "override val body = state.body // tuned")
        ballFile.writeText(byHand)
        assertFalse(store.isGeneratedCodeAsLeft())
        assertEquals(setOf("Ball"), store.regenerateAll().changedByHand)
        assertEquals(byHand, ballFile.readText())
        assertTrue(store.isGeneratedCodeAsLeft())
        store.delete("Ball")
        store.regenerateAll()
        assertTrue(store.isGeneratedCodeAsLeft())
        ballFile.writeText(ballCode)
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertFalse(ballFile.exists())
        assertTrue(store.isGeneratedCodeAsLeft())
    }

    private val playing = ball.copy(events = ball.events + EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")))))

    @Test
    fun aSupportFilePutBackAfterItStoppedBeingGeneratedIsDeletedAgain() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val audio = File(generated, "GeneratedAudio.kt")
        store.saveAndRegenerate(playing)
        val code = audio.readText()
        store.saveAndRegenerate(ball)
        assertFalse(audio.exists())
        audio.writeText(code)
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertFalse(audio.exists())
        assertTrue(store.isGeneratedCodeAsLeft())
    }

    @Test
    fun aSupportFileKeptForCodeChangedByHandIsAsLeftUntilThatIsGone() {
        optIn()
        BlockTypeStore.open(root)!!.apply {
            save(ActorTypeDefinition(name = "Wall"))
            saveAndRegenerate(playing)
        }
        val audio = File(generated, "GeneratedAudio.kt")
        val wall = File(generated, "Wall.kt").apply { appendText("// Uses GeneratedAudio.\n") }
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        assertTrue(audio.isFile)
        assertTrue(store.isGeneratedCodeAsLeft(), "It would be generated again before every build.")
        wall.delete()
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertFalse(audio.exists())
        assertTrue(store.isGeneratedCodeAsLeft())
    }

    @Test
    fun theGeneratedCodeOfATypeRemovedOutsideWithItIsForgotten() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        listOf("Wall", "Door").forEach { store.save(ActorTypeDefinition(name = it)) }
        store.saveAndRegenerate(ball)
        File(generated, "Door.kt").appendText("// mine\n")
        store.regenerateAll()
        listOf("Wall", "Door").forEach { name -> listOf(File(root, ".kubriko/actors/$name.json"), File(generated, "$name.kt")).forEach { assertTrue(it.delete()) } }
        store.regenerateAll()
        assertTrue(store.isGeneratedCodeAsLeft(), "It would be generated again before every build.")
    }

    @Test
    fun aSupportFileKeptOnlyForALeftoverIsDeletedOnceThatIs() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ActorTypeDefinition(name = "Wall"))
        store.saveAndRegenerate(playing)
        val audio = File(generated, "GeneratedAudio.kt")
        val wall = File(generated, "Wall.kt").apply { appendText("// Uses GeneratedAudio.\n") }
        store.delete("Wall")
        store.saveAndRegenerate(ball)
        assertTrue(audio.isFile && wall.isFile)
        assertTrue(store.isGeneratedCodeAsLeft())
        audio.writeText(GeneratedFile.withHeader("another version", "// Another version.\n"))
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertTrue(store.isGeneratedCodeAsLeft(), "It would be generated again before every build.")
        assertTrue(wall.delete())
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertFalse(audio.exists())
        assertTrue(store.isGeneratedCodeAsLeft())
    }

    @Test
    fun generatedCodeNamedLikeATypesButForItsCapitalsIsAsLeft() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val code = File(generated, "Ball.kt").readText()
        val twin = File(generated, "BALL.kt")
        assumeFalse("This file system tells names apart by case.", twin.exists())
        twin.writeText(code)
        assertFalse(store.isGeneratedCodeAsLeft())
        store.regenerateAll()
        assertTrue(twin.isFile)
        assertTrue(store.isGeneratedCodeAsLeft())
    }

    @Test
    fun aLeftoverThatCanNotBeReadIsNoProblemForWhetherTheCodeIsAsLeft() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val leftover = File(generated, "Helpers.kt").apply { writeText("package com.example.game.generated\n") }
        store.regenerateAll()
        RandomAccessFile(leftover, "rw").use { file ->
            // Windows refuses to read what is locked, others what no one may read.
            file.channel.lock()
            leftover.setReadable(false)
            assertFailsWith<IOException> { leftover.readText() }
            assertTrue(store.isGeneratedCodeAsLeft())
        }
        leftover.setReadable(true)
    }

    @Test
    fun aChildStartsAsItIsAddedWhereTheClassOfItsFamilyWasChangedByHandBeforeActorsWaited() {
        optIn()
        val log = listOf(BlockDefinition.Log("Here"))
        BlockTypeStore.open(root)!!.saveAndRegenerate(ActorTypeDefinition(name = "Animal", events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = log))))
        BlockTypeStore.open(root)!!.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, CustomEventDefinition("Called"))
        val sending = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent("Called")))
        BlockTypeStore.open(root)!!.saveAndRegenerate(ActorTypeDefinition(name = "Deer", parent = "Animal", events = List(2) { EventDefinition(EventType.EVERY_FRAME, blocks = log) } + sending))
        val animal = File(generated, "Animal.kt")
        val deer = File(generated, "Deer.kt")
        val asGenerated = deer.readText()
        assertContains(asGenerated, "if (_isIdle) return")
        animal.appendText("// tuned\n")
        BlockTypeStore.open(root)!!.regenerateAll()
        assertEquals(asGenerated, deer.readText(), "The class of the family has what it takes.")
        animal.writeText(animal.readText().replace("fun _begin(", "fun older("))
        val store = BlockTypeStore.open(root)!!
        store.regenerateAll()
        assertFalse("_isIdle" in deer.readText())
        assertContains(deer.readText(), "if (isRemoved) return")
        // From Kubriko's thread, so for the next frame, with what the class of the family still declares.
        assertContains(deer.readText(), "generatedScenes.queueCalled(sceneChangesWhenAdded, ")
        assertContains(animal.readText(), "var sceneChangesWhenAdded = 0")
        assertContains(File(generated, "GeneratedScenes.kt").readText(), "    fun queueCalled(_scene: Int, ")
        store.regenerateAll(overwriting = setOf("Animal"))
        assertEquals(asGenerated, deer.readText())
    }

    @Test
    fun aCustomBlockLooksTheSameToAChildChangedByHandWhicheverEventsCallIt() {
        optIn()
        val announce = EventDefinition(EventType.CUSTOM_BLOCK, name = "announce", blocks = listOf(BlockDefinition.Log("Here")))
        val sending = announce.copy(blocks = listOf(BlockDefinition.SendEvent("Called")))
        val calling = EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.CallBlock("announce")))
        BlockTypeStore.open(root)!!.apply {
            saveDefinition(DefinitionKinds.CUSTOM_EVENTS, CustomEventDefinition("Called"))
            save(ActorTypeDefinition("Animal", events = listOf(announce, calling)))
            saveAndRegenerate(ActorTypeDefinition("Deer", parent = "Animal", events = listOf(sending)))
        }
        val animal = File(generated, "Animal.kt")
        fun declaration() = animal.readLines().single { "fun announce(" in it }
        val called = declaration()
        assertContains(called, "open fun announce()")
        val deer = File(generated, "Deer.kt").apply { appendText("// tuned\n") }
        val kept = deer.readText()
        assertContains(kept, "override fun announce()")
        BlockTypeStore.open(root)!!.saveAndRegenerate(ActorTypeDefinition("Animal", events = listOf(announce)))
        assertEquals(called, declaration())
        assertEquals(kept, deer.readText())
    }

    @Test
    fun generatedCodeWhoseChangesByHandWereUndoneIsNoLongerReported() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val file = File(generated, "Ball.kt")
        val generatedText = file.readText()
        file.writeText("$generatedText// tuned\n")
        assertEquals(setOf("Ball"), store.regenerateAll().changedByHand)
        file.writeText(generatedText)
        assertEquals(emptySet(), store.regenerateAll().changedByHand)
    }

    @Test
    fun generatedCodeCheckedOutWithWindowsLineBreaksIsNeitherReportedNorRewritten() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        assertEquals(emptySet(), store.saveAndRegenerate(ball))
        val file = File(generated, "Ball.kt")
        file.writeText(file.readText().replace("\n", "\r\n"))
        assertEquals(emptySet(), store.regenerateAll().changedByHand)
        assertEquals(emptySet(), BlockTypeStore.open(root)!!.regenerateAll().changedByHand)
        assertContains(file.readText(), "\r\n")
    }

    @Test
    fun aDefinitionAndGeneratedCodeWithWindowsLineBreaksKeepThemWhenWrittenAgain() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val definition = File(root, ".kubriko/actors/Ball.json")
        val code = File(generated, "Ball.kt")
        val before = listOf(definition, code).map { file -> file.readText().replace("\n", "\r\n").also(file::writeText) }
        store.saveAndRegenerate(ball.copy(events = ball.events + EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RemoveSelf))))
        listOf(definition, code).zip(before).forEach { (file, text) ->
            assertTrue(file.readText() != text, file.name)
            assertFalse(Regex("(?<!\r)\n").containsMatchIn(file.readText()), file.name)
        }
    }

    @Test
    fun theGeneratedCodeOfATypeDeletedOutsideCreatorIsDeleted() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        store.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        File(root, ".kubriko/actors/Wall.json").delete()
        val regenerated = store.regenerateAll()
        assertEquals(listOf("src/commonMain/kotlin/com/example/game/generated/Wall.kt"), regenerated.removedLeftovers)
        assertFalse(File(generated, "Wall.kt").exists())
        assertTrue(File(generated, "Ball.kt").isFile)
        assertTrue(File(generated, "GeneratedScenes.kt").isFile)
        assertTrue(File(generated, "KubrikoWiring.kt").isFile)
        assertEquals(emptyList(), store.regenerateAll().removedLeftovers)
    }

    @Test
    fun theGeneratedCodeOfADeletedTypeIsDeletedEvenWhenTheStoreDidntWriteIt() {
        optIn()
        BlockTypeStore.open(root)!!.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        File(root, ".kubriko/actors/Wall.json").delete()
        assertEquals(1, BlockTypeStore.open(root)!!.regenerateAll().removedLeftovers.size)
        assertFalse(File(generated, "Wall.kt").exists())
    }

    @Test
    fun whatAWiringChangedByHandDoesNotCreateIsReportedUntilItDoes() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ManagerTypeDefinition(name = "Level"))
        val wiring = File(generated, "KubrikoWiring.kt").apply { appendText("// mine\n") }
        assertEquals(emptySet(), store.regenerateAll().managersNotCreated)
        File(generated.parentFile, "Weather.kt").writeText("package com.example.game\n\nimport com.pandulapeter.kubriko.manager.Manager\n\nclass Weather : Manager() {\n    @BlockSentence(\"Pour\")\n    fun pour() {}\n}\n")
        assertEquals(setOf("com.example.game.Weather"), store.regenerateAll().managersNotCreated)
        wiring.appendText("val weather = com.example.game.Weather()\n")
        assertEquals(emptySet(), store.regenerateAll().managersNotCreated)
    }

    @Test
    fun aWiringChangedByHandHasToCreateTheConversationsWhatIsSaidInPassingNeeds() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ManagerTypeDefinition(name = "Level"))
        File(generated, "KubrikoWiring.kt").appendText("// mine\n")
        store.save(ActorTypeDefinition("Crier", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(ConversationBlock.SayAloud("Hear!"))))))
        assertEquals(setOf("GeneratedCast", "GeneratedConversations"), store.regenerateAll().managersNotCreated)
    }

    @Test
    fun theGeneratedCodeOfADeletedTypeChangedByHandIsKeptAndReported() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        val file = File(generated, "Wall.kt").apply { appendText("// mine\n") }
        val handWritten = File(generated, "Helpers.kt").apply { writeText("package com.example.game.generated\n") }
        File(root, ".kubriko/actors/Wall.json").delete()
        val regenerated = store.regenerateAll()
        assertEquals(emptyList(), regenerated.removedLeftovers)
        assertEquals(emptySet(), regenerated.changedByHand)
        assertEquals(
            setOf("src/commonMain/kotlin/com/example/game/generated/Helpers.kt", "src/commonMain/kotlin/com/example/game/generated/Wall.kt"),
            regenerated.leftoversChangedByHand,
        )
        assertTrue(file.isFile)
        assertTrue(handWritten.isFile)
        assertEquals(regenerated.leftoversChangedByHand, store.regenerateAll().leftoversChangedByHand)
        file.delete()
        handWritten.delete()
        assertEquals(emptySet(), store.regenerateAll().leftoversChangedByHand)
    }

    @Test
    fun deletingATypeKeepsItsGeneratedCodeChangedByHand() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        val file = File(generated, "Wall.kt").apply { appendText("// mine\n") }
        val editedByHand = file.readText()
        store.delete("Wall")
        assertEquals(editedByHand, file.readText())
        assertEquals(setOf("src/commonMain/kotlin/com/example/game/generated/Wall.kt"), store.regenerateAll().leftoversChangedByHand)
    }

    @Test
    fun renamingATypeKeepsItsOldGeneratedCodeChangedByHand() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        val file = File(generated, "Wall.kt").apply { appendText("// mine\n") }
        val editedByHand = file.readText()
        store.save(ActorTypeDefinition(name = "Fence"))
        store.delete("Wall")
        val regenerated = store.regenerateAll()
        assertEquals(editedByHand, file.readText())
        assertTrue(File(generated, "Fence.kt").isFile)
        assertEquals(setOf("src/commonMain/kotlin/com/example/game/generated/Wall.kt"), regenerated.leftoversChangedByHand)
    }

    @Test
    fun theAudioFileIsntALeftover() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.regenerateAll()
        val audio = File(generated, "GeneratedAudio.kt").apply { writeText("// mine\n") }
        assertEquals(emptySet(), store.regenerateAll().leftoversChangedByHand)
        assertTrue(audio.isFile)
    }

    @Test
    fun changesMadeByHandCanBeDiscarded() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val file = File(generated, "Ball.kt")
        file.appendText("// tuned\n")
        assertEquals(emptySet(), store.regenerateAll(overwriting = setOf("Ball")).changedByHand)
        assertEquals(ActorTypeCodeGenerator.generateActorType(ball, "com.example.game"), file.readText())
    }

    @Test
    fun aRegistryChangedByHandIsKept() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val registry = File(generated, "GeneratedActorTypes.kt")
        registry.appendText("// mine\n")
        store.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        assertContains(registry.readText(), "// mine")
    }

    @Test
    fun aSupportFileChangedByHandIsReportedAndKept() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val scenes = File(generated, "GeneratedScenes.kt")
        scenes.appendText("// mine\n")
        store.saveAndRegenerate(ActorTypeDefinition(name = "Wall"))
        assertContains(scenes.readText(), "// mine")
        val regenerated = store.regenerateAll()
        assertEquals(setOf(ScenesCodeGenerator.SCENES_NAME), regenerated.supportFilesChangedByHand)
        assertEquals(emptySet(), regenerated.changedByHand)
    }

    @Test
    fun whatConversationsSayIsAResourceKeptOnceItIsChangedByHand() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val texts = File(root, store.codeLocation.generatedPathOf(GeneratedNames.TEXTS))
        assertFalse(texts.exists(), "Nobody says anything.")
        fun say(text: String) = store.saveDefinition(DefinitionKinds.CONVERSATIONS, EventDefinition(EventType.CONVERSATION, name = "Greeting", blocks = listOf(ConversationBlock.Say(text = text))))
        say("Hello")
        store.regenerateAll()
        assertContains(texts.readText(), ">Hello</string>")
        texts.writeText(texts.readText().replace("Hello", "Hi").replace("\n", "\r\n"))
        say("Good morning")
        assertEquals(setOf(GeneratedNames.TEXTS), store.regenerateAll().supportFilesChangedByHand)
        assertContains(texts.readText(), ">Hi</string>")
        store.regenerateAll(overwriting = setOf(GeneratedNames.TEXTS))
        assertContains(texts.readText(), ">Good morning</string>")
        store.deleteDefinition(DefinitionKinds.CONVERSATIONS, "Greeting")
        store.regenerateAll()
        assertFalse(texts.exists())
    }

    @Test
    fun overwritingASupportFileDiscardsItsChanges() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val scenes = File(generated, "GeneratedScenes.kt")
        val sight = File(generated, "GeneratedSight.kt")
        val generatedScenes = scenes.readText()
        val generatedSight = sight.readText()
        scenes.appendText("// mine\n")
        sight.appendText("// mine\n")
        assertEquals(setOf("GeneratedScenes", "GeneratedSight"), store.regenerateAll().supportFilesChangedByHand)
        assertEquals(setOf("GeneratedSight"), store.regenerateAll(overwriting = setOf("GeneratedScenes")).supportFilesChangedByHand)
        assertEquals(generatedScenes, scenes.readText())
        assertEquals(emptySet(), store.regenerateAll(overwriting = setOf("GeneratedSight")).supportFilesChangedByHand)
        assertEquals(generatedSight, sight.readText())
    }

    @Test
    fun codeWhoseHeaderLostItsChecksumIsKept() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val file = File(generated, "Ball.kt")
        file.writeText("// Generated by Kubriko Creator from .kubriko/actors/Ball.json. Edit it in Kubriko Creator.\npackage old\n")
        assertEquals(setOf("Ball"), store.regenerateAll().changedByHand)
        assertContains(file.readText(), "package old")
    }

    @Test
    fun managerTypesAreKeptApartAndWiredIn() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score")), texts = listOf(ScreenTextDefinition("{score}")))
        store.saveAndRegenerate(ball)
        store.saveAndRegenerate(game)
        assertTrue(File(root, ".kubriko/managers/Game.json").isFile)
        assertEquals(listOf(ball, game), store.load().types)
        assertEquals(ManagerTypeCodeGenerator.generateManagerType(game, "com.example.game", listOf("Ball"), listOf(game)), File(generated, "Game.kt").readText())
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "        Game(isInSceneEditor),\n")
        assertEquals(ScenesCodeGenerator.generate("com.example.game"), File(generated, "GeneratedScenes.kt").readText())
        assertEquals(SceneSettingsCodeGenerator.generate("com.example.game"), File(generated, "SceneSettings.kt").readText())
        store.deleteAndRegenerate("Game")
        assertFalse(File(root, ".kubriko/managers/Game.json").exists())
        assertFalse(File(generated, "Game.kt").exists())
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "        val managers = listOf<Manager>(\n        )\n")
    }

    @Test
    fun actorTypesAreRegeneratedWhenAManagerTheyUseChanges() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val brick = ActorTypeDefinition("Brick", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("score", manager = "Game")))))
        store.saveAndRegenerate(brick)
        assertContains(File(generated, "Brick.kt").readText(), "// Choose a Property for this Block.")
        store.saveAndRegenerate(ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score"))))
        assertContains(File(generated, "Brick.kt").readText(), "gameManager.score += 1f")
    }

    @Test
    fun theAudioManagerIsWrittenWhileTheGamePlaysAudioAndRemovedAfterwards() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val audio = File(generated, "GeneratedAudio.kt")
        store.saveAndRegenerate(ball)
        assertFalse(audio.exists())
        val hit = ball.copy(events = ball.events + EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")))))
        store.saveAndRegenerate(hit)
        assertEquals(AudioCodeGenerator.generate("com.example.game", setOf("files/sounds/hit.wav"), emptySet()), audio.readText())
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "SoundManager.newInstance()")
        store.saveAndRegenerate(ball)
        assertFalse(audio.exists())
        assertFalse("SoundManager" in File(generated, "KubrikoWiring.kt").readText())
    }

    @Test
    fun whatSolidActorsMoveThroughIsWrittenWhileAnActorTypeIsSolid() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val solids = File(generated, "GeneratedSolids.kt")
        store.saveAndRegenerate(ball)
        assertFalse(solids.exists())
        store.saveAndRegenerate(ball.copy(isSolid = true))
        assertContains(solids.readText(), "package com.example.game.generated\n")
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "CollisionManager.newInstance()")
        store.saveAndRegenerate(ball)
        assertFalse(solids.exists())
    }

    @Test
    fun whatTakesSolidActorsAroundOthersIsWrittenWhileOneWalksSomewhere() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val navigation = File(generated, "GeneratedNavigation.kt")
        val walking = ball.copy(events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo()))))
        store.saveAndRegenerate(walking)
        assertFalse(navigation.exists())
        store.saveAndRegenerate(walking.copy(isSolid = true))
        assertContains(navigation.readText(), "package com.example.game.generated\n")
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "NavigationManager.newInstance()")
        assertContains(File(generated, "Ball.kt").readText(), "_navigation.next(")
        assertContains(File(generated, "GeneratedSolids.kt").readText(), "navigation.NavigationObstacle")
        store.saveAndRegenerate(ball.copy(isSolid = true))
        assertFalse(navigation.exists())
        assertFalse("NavigationManager" in File(generated, "KubrikoWiring.kt").readText())
    }

    @Test
    fun solidActorsWalkStraightInAProjectWhoseKubrikoHasNoNavigation() {
        optIn()
        val catalog = File(root, "gradle/libs.versions.toml").apply { parentFile.mkdirs() }
        val store = BlockTypeStore.open(root)!!
        val walking = ball.copy(isSolid = true, events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo()))))
        catalog.writeText("[versions]\nkubriko = \"0.9.0\"\n")
        store.saveAndRegenerate(walking)
        assertFalse(File(generated, "GeneratedNavigation.kt").exists())
        assertFalse(generated.walk().any { it.isFile && "avigation" in it.readText() })
        catalog.writeText("[versions]\nkubriko = \"0.10.0\"\n")
        store.regenerateAll()
        assertTrue(File(generated, "GeneratedNavigation.kt").isFile)
    }

    @Test
    fun aGeneratedFileThatCodeChangedByHandStillUsesIsKept() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val solids = File(generated, "GeneratedSolids.kt")
        store.saveAndRegenerate(ball.copy(isSolid = true))
        val file = File(generated, "Ball.kt").apply { appendText("// mine\n") }
        store.saveAndRegenerate(ball)
        assertContains(file.readText(), "GeneratedSolids")
        assertTrue(solids.isFile)
        file.delete()
        store.regenerateAll()
        assertFalse(solids.exists())
    }

    @Test
    fun theSpritesManagerIsWrittenWhileAnActorTypeHasASpriteAndRemovedAfterwards() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val sprites = File(generated, "GeneratedSprites.kt")
        store.saveAndRegenerate(ball)
        assertFalse(sprites.exists())
        store.saveAndRegenerate(ball.copy(sprite = "drawable/ball.png"))
        store.saveAndRegenerate(ActorTypeDefinition("Brick", sprite = "drawable/ball.png"))
        assertEquals(SpritesCodeGenerator.generate("com.example.game", setOf("ball")), sprites.readText())
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "SpriteManager.newInstance(), GeneratedSprites()")
        store.saveAndRegenerate(ball)
        store.delete("Brick")
        store.regenerateAll()
        assertFalse(sprites.exists())
        assertFalse("SpriteManager" in File(generated, "KubrikoWiring.kt").readText())
    }

    @Test
    fun aGameWhoseResourcesHaveAPackageOfTheirOwnIsReadThroughIt() {
        optIn("""{ "packageName": "com.example.game", "resourcesPackage": "com.example.object.art", "templateVersion": 0 }""")
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball.copy(sprite = "drawable/ball.png"))
        val files = generated.listFiles()!!.filter { "Res" in it.readText() }
        listOf("Ball.kt", "GeneratedScenes.kt", "GeneratedSprites.kt").forEach { name ->
            val text = File(generated, name).readText()
            assertContains(text, "\nimport com.example.`object`.art.Res\n")
            assertFalse("com.example.game.resources" in text)
        }
        assertTrue(files.size >= 3)
        assertEquals(emptySet(), store.regenerateAll().changedByHand)
        File(generated, "Ball.kt").appendText("// mine\n")
        assertEquals(setOf("Ball"), store.regenerateAll().changedByHand)
    }

    @Test
    fun aSceneWithMusicMakesTheGamePlayAudio() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val scenes = File(root, "src/commonMain/composeResources/files/scenes").apply { mkdirs() }
        File(scenes, "main.json").writeText("""[{"typeId":"SceneSettings","state":"{\"music\":\"files/music/theme.mp3\"}"}]""")
        File(scenes, "broken.json").writeText("not a Scene")
        store.saveAndRegenerate(ball)
        assertContains(File(generated, "GeneratedAudio.kt").readText(), "            \"files/music/theme.mp3\",\n")
        File(scenes, "main.json").writeText("""[{"typeId":"SceneSettings","state":"{\"music\":\"\"}"}]""")
        store.regenerateAll()
        assertFalse(File(generated, "GeneratedAudio.kt").exists())
    }

    @Test
    fun anAudioManagerChangedByHandIsKept() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball.copy(events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.StopMusic)))))
        File(generated, "GeneratedAudio.kt").appendText("// Mine\n")
        store.saveAndRegenerate(ball)
        assertContains(File(generated, "GeneratedAudio.kt").readText(), "// Mine")
    }

    @Test
    fun regeneratingLeavesUnchangedFilesAlone() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val file = File(generated, "Ball.kt")
        file.setLastModified(1_000_000L)
        store.regenerateAll()
        assertEquals(1_000_000L, file.lastModified())
    }

    @Test
    fun aWiringChangedByHandIsLeftAlone() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        File(generated, "KubrikoWiring.kt").appendText("// Mine\n")
        store.saveAndRegenerate(ManagerTypeDefinition("Game"))
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "// Mine")
    }

    @Test
    fun codeThatDidNotChangeIsNotWrittenOrReadAgain() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val file = File(generated, "Ball.kt")
        val lastModified = file.lastModified()
        store.regenerate(store.load().toModel())
        assertEquals(lastModified, file.lastModified())
        store.save(ball.copy(shape = ActorShape.RECTANGLE))
        store.regenerate(store.load().toModel())
        assertContains(file.readText(), "RectangleLook")
    }

    @Test
    fun aGeneratedFileThatCouldntBeWrittenIsWrittenByTheNextRegeneration() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        val file = File(generated, "Ball.kt")
        val changed = ball.copy(shape = ActorShape.RECTANGLE)
        generated.setWritable(false)
        assumeFalse(generated.canWrite())
        assertFails { store.regenerate(ProjectModel.EMPTY.copy(types = listOf(changed))) }
        generated.setWritable(true)
        store.regenerate(ProjectModel.EMPTY.copy(types = listOf(changed)))
        assertContains(file.readText(), "RectangleLook")
    }

    @Test
    fun anUnreadableFileIsReportedByPathWhileTheOthersLoad() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball)
        File(root, ".kubriko/actors/bricks/Brick.json").apply { parentFile.mkdirs() }.writeText("{ \"name\": ")
        File(root, ".kubriko/managers/Game.json").apply { parentFile.mkdirs() }.writeText("{}")
        val loaded = store.load()
        assertEquals(listOf(ball), loaded.types)
        assertEquals(listOf(".kubriko/actors/bricks/Brick.json", ".kubriko/managers/Game.json"), loaded.unreadableFiles.map { it.path })
        assertTrue(loaded.unreadableFiles.all { (it.problem as BlockTypeFileProblem.Unparsable).message.let { message -> message.isNotBlank() && '\n' !in message } })
    }

    @Test
    fun aFolderOfDefinitionsThatCannotBeListedFailsTheLoadRatherThanLosingItsTypes() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball.withFolder("toys"))
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble"))
        listOf(".kubriko/actors", ".kubriko/actors/toys", ".kubriko/blocks").forEach { folder ->
            withoutListing(File(root, folder)) {
                assertFailsWith<IOException>(folder) { store.load() }
            }
        }
        assertEquals(listOf("Ball"), store.load().types.map { it.name })
    }

    @Test
    fun aFileFixedSinceItCouldNotBeReadIsWrittenAgainWithoutLoading() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val file = File(root, ".kubriko/actors/Ball.json").apply { parentFile.mkdirs() }
        file.writeText("<<<<<<< HEAD")
        store.load()
        assertEquals(".kubriko/actors/Ball.json", assertFailsWith<UnreadableDefinitionException> { store.save(ball) }.file.path)
        assertEquals("<<<<<<< HEAD", file.readText())
        file.writeText("""{ "name": "Puck" }""")
        assertEquals(BlockTypeFileProblem.NameMismatch("Puck"), assertFailsWith<UnreadableDefinitionException> { store.save(ball) }.file.problem)
        file.writeText("""{ "name": "Ball" }""")
        store.save(ball)
        assertEquals(listOf(ball), store.load().types)
    }

    @Test
    fun aTypeIsWrittenAgainOnceTheOtherFileOfItsNameIsGone() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball)
        val copy = File(root, ".kubriko/managers/BALL.json").apply { parentFile.mkdirs() }
        copy.writeText("""{ "name": "BALL" }""")
        store.load()
        assertEquals(BlockTypeFileProblem.DuplicateName(listOf(".kubriko/managers/BALL.json")), assertFailsWith<UnreadableDefinitionException> { store.save(ball) }.file.problem)
        copy.delete()
        store.save(ball)
        assertEquals(emptyList(), store.load().unreadableFiles)
    }

    @Test
    fun aTypeNamedOtherThanItsFileIsReportedRatherThanLoaded() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball)
        File(root, ".kubriko/actors/Ball.json").renameTo(File(root, ".kubriko/actors/Puck.json"))
        val loaded = store.load()
        assertEquals(emptyList(), loaded.types)
        assertEquals(listOf(UnreadableBlockTypeFile(".kubriko/actors/Puck.json", BlockTypeFileProblem.NameMismatch("Ball"))), loaded.unreadableFiles)
        assertEquals("Puck", loaded.unreadableFiles.single().name)
    }

    @Test
    fun namesThatCantBeClassNamesAreReported() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        File(root, ".kubriko/actors/my enemy.json").apply { parentFile.mkdirs() }.writeText("""{ "name": "my enemy" }""")
        File(root, ".kubriko/managers/Color.json").apply { parentFile.mkdirs() }.writeText("""{ "name": "Color" }""")
        assertEquals(
            listOf(
                UnreadableBlockTypeFile(".kubriko/actors/my enemy.json", BlockTypeFileProblem.InvalidName("my enemy")),
                UnreadableBlockTypeFile(".kubriko/managers/Color.json", BlockTypeFileProblem.ReservedName("Color")),
            ),
            store.load().unreadableFiles,
        )
    }

    @Test
    fun aTypeWithAnInvalidPropertyNameIsUnreadable() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball.copy(properties = listOf(PropertyDefinition.Number("2x"))))
        val loaded = store.load()
        assertEquals(listOf(UnreadableBlockTypeFile(".kubriko/actors/Ball.json", BlockTypeFileProblem.InvalidPropertyName("2x"))), loaded.unreadableFiles)
        assertTrue(loaded.types.none { it.name == "Ball" })
        assertFails { store.save(ball) }
    }

    @Test
    fun aTypeWithAReservedPropertyNameIsUnreadable() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ManagerTypeDefinition(name = "Game", properties = listOf(PropertyDefinition.Number("velocity"))))
        assertEquals(listOf(UnreadableBlockTypeFile(".kubriko/managers/Game.json", BlockTypeFileProblem.InvalidPropertyName("velocity"))), store.load().unreadableFiles)
    }

    @Test
    fun aTypeWithTwoPropertiesDifferingOnlyInCaseIsUnreadable() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball.copy(properties = listOf(PropertyDefinition.Number("score"), PropertyDefinition.Number("Score"))))
        assertEquals(listOf(UnreadableBlockTypeFile(".kubriko/actors/Ball.json", BlockTypeFileProblem.InvalidPropertyName("score"))), store.load().unreadableFiles)
    }

    @Test
    fun aTypeWithAPropertyListedTwiceIsUnreadable() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball.copy(properties = listOf(PropertyDefinition.Number("hp"), PropertyDefinition.Toggle("hp"))))
        assertEquals(listOf(UnreadableBlockTypeFile(".kubriko/actors/Ball.json", BlockTypeFileProblem.InvalidPropertyName("hp"))), store.load().unreadableFiles)
    }

    @Test
    fun aChildRepeatingItsParentsPropertyLoads() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val enemy = ActorTypeDefinition(name = "Enemy", properties = listOf(PropertyDefinition.Number("hp", initialValue = 3f)))
        val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy", properties = listOf(PropertyDefinition.Number("hp", initialValue = 1f)))
        store.save(enemy)
        store.save(bat)
        val loaded = store.load()
        assertEquals(listOf(bat, enemy), loaded.types)
        assertEquals(emptyList(), loaded.unreadableFiles)
    }

    @Test
    fun typesOfOneNameAreAllReportedAndNoneIsDeletedBySaving() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball)
        File(root, ".kubriko/actors/Ball.json").copyTo(File(root, ".kubriko/actors/toys/Ball.json"))
        File(root, ".kubriko/managers/BALL.json").apply { parentFile.mkdirs() }.writeText("""{ "name": "BALL" }""")
        val wall = ActorTypeDefinition(name = "Wall")
        store.save(wall)
        val loaded = store.load()
        assertEquals(listOf(wall), loaded.types)
        assertEquals(
            listOf(
                UnreadableBlockTypeFile(".kubriko/actors/Ball.json", BlockTypeFileProblem.DuplicateName(listOf(".kubriko/actors/toys/Ball.json", ".kubriko/managers/BALL.json"))),
                UnreadableBlockTypeFile(".kubriko/actors/toys/Ball.json", BlockTypeFileProblem.DuplicateName(listOf(".kubriko/actors/Ball.json", ".kubriko/managers/BALL.json"))),
                UnreadableBlockTypeFile(".kubriko/managers/BALL.json", BlockTypeFileProblem.DuplicateName(listOf(".kubriko/actors/Ball.json", ".kubriko/actors/toys/Ball.json"))),
            ),
            loaded.unreadableFiles,
        )
        store.save(wall.withFolder("walls"))
        assertTrue(File(root, ".kubriko/actors/toys/Ball.json").isFile)
        assertTrue(File(root, ".kubriko/actors/Ball.json").isFile)
    }

    @Test
    fun nothingIsRegeneratedWhileAFileCantBeRead() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball)
        File(root, ".kubriko/actors/Brick.json").writeText("not JSON")
        assertEquals(emptySet(), store.regenerateAll().changedByHand)
        assertFalse(File(generated, "Ball.kt").exists())
    }

    @Test
    fun anUnreadableFileIsNeverWrittenOverOrDeleted() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val broken = File(root, ".kubriko/actors/toys/Ball.json").apply { parentFile.mkdirs() }.apply { writeText("not JSON") }
        store.load()
        assertFails { store.save(ball.withFolder("toys")) }
        store.save(ball)
        store.delete("Ball")
        assertEquals("not JSON", broken.readText())
        assertFalse(File(root, ".kubriko/actors/Ball.json").exists())
    }

    @Test
    fun aMovedTypeLeavesNoOldFile() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.save(ball.withFolder("a"))
        store.save(ball.withFolder("b"))
        assertFalse(File(root, ".kubriko/actors/a/Ball.json").exists())
        assertTrue(File(root, ".kubriko/actors/b/Ball.json").isFile)
        store.save(ball.withFolder("a"))
        assertFalse(File(root, ".kubriko/actors/b/Ball.json").exists())
        assertEquals(listOf(ball.withFolder("a")), store.load().types)
    }

    @Test
    fun deleteRemovesEveryFileOfTheName() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.save(ball)
        store.save(ManagerTypeDefinition(name = "Ball"))
        store.delete("Ball")
        assertFalse(File(root, ".kubriko/actors/Ball.json").exists())
        assertFalse(File(root, ".kubriko/managers/Ball.json").exists())
    }

    @Test
    fun aDefinitionThatCantBeDeletedFailsTheDeleteAndTheMove() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.saveAndRegenerate(ball.withFolder("toys"))
        val folder = File(root, ".kubriko/actors/toys")
        folder.setWritable(false)
        try {
            assumeFalse(folder.canWrite())
            assertFailsWith<IOException> { store.delete("Ball") }
            assertFailsWith<IOException> { store.save(ball) }
        } finally {
            folder.setWritable(true)
        }
        assertTrue(File(folder, "Ball.json").isFile)
        assertTrue(File(generated, "Ball.kt").isFile)
        store.delete("Ball")
        assertEquals(emptyList(), store.load().types)
    }

    @Test
    fun aMoveThatCantBeWrittenLeavesTheTypeWhereItWas() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.save(ball.withFolder("a"))
        File(root, ".kubriko/actors/b").writeText("not a folder")
        assertFails { store.save(ball.withFolder("b")) }
        assertEquals(listOf(ball.withFolder("a")), store.load().types)
    }

    @Test
    fun aCaseOnlyRenameLeavesOneFileNamedTheNewWay() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.saveAndRegenerate(ball.withFolder("toys"))
        store.renameCase(BlockTypeKind.ACTOR, "Ball", "BALL")
        store.saveAndRegenerate(ball.withName("BALL").withFolder("toys"))
        assertEquals(listOf("BALL.json"), File(root, ".kubriko/actors/toys").list().orEmpty().sorted())
        assertEquals(listOf("BALL.kt"), generated.list().orEmpty().filter { it.equals("Ball.kt", ignoreCase = true) })
        assertEquals(listOf(ball.withName("BALL").withFolder("toys")), store.load().types)
    }

    @Test
    fun whatWasBeingRenamedOnlyInCaseGetsTheNameItHoldsBackOnceTheProjectOpensAgain() {
        optIn()
        val hit = CustomEventDefinition("Hit", folder = "combat")
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.saveAndRegenerate(ball.withFolder("toys"))
        store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, hit)
        File(root, ".kubriko/actors/broken.json").writeText("{")
        store.renameCase(BlockTypeKind.ACTOR, "Ball", "BALL")
        store.renameDefinitionCase(DefinitionKinds.CUSTOM_EVENTS, "Hit", "HIT")
        val reopened = BlockTypeStore.open(root)!!
        reopened.cleanUpInterruptedChanges()
        val loaded = reopened.load()
        assertEquals(listOf(ball.withFolder("toys")), loaded.types)
        assertEquals(listOf(hit), loaded.customEvents)
        assertEquals(listOf(".kubriko/actors/broken.json"), loaded.unreadableFiles.map { it.path })
        assertEquals(listOf("Ball.kt"), generated.list().orEmpty().filter { it.equals("Ball.kt", ignoreCase = true) })
    }

    @Test
    fun aCaseOnlyRenameKeepsTheChangesMadeByHandToTheGeneratedClass() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.load()
        store.saveAndRegenerate(ball)
        File(generated, "Ball.kt").writeText("class Ball // mine\n")
        store.renameCase(BlockTypeKind.ACTOR, "Ball", "BALL")
        assertEquals(setOf("BALL"), store.saveAndRegenerate(ball.withName("BALL")))
        assertEquals(listOf("BALL.kt"), generated.list().orEmpty().filter { it.equals("Ball.kt", ignoreCase = true) })
        assertEquals("class Ball // mine\n", File(generated, "BALL.kt").readText())
    }

    @Test
    fun aMoveToTheSameFolderInAnotherCaseKeepsTheType() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball.withFolder("Toys"))
        assumeTrue("This file system tells names apart by case.", File(root, ".kubriko/actors/toys/Ball.json").isFile)
        store.load()
        store.save(ball.withFolder("toys"))
        assertEquals(listOf("Ball"), store.load().types.map { it.name })
    }

    @Test
    fun aTypeDeletedAndSavedAgainIsRegeneratedFromTheSameTypes() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.saveAndRegenerate(ball)
        store.delete("Ball")
        store.saveAndRegenerate(ball)
        assertEquals(ActorTypeCodeGenerator.generateActorType(ball, "com.example.game"), File(generated, "Ball.kt").readText())
    }

    @Test
    fun aReplacingSaveLeavesTheSameFilesAsADeleteAndASave() {
        val deletedAndSaved = projectWithABallManagerChangedByHand("deleted")
        val replaced = projectWithABallManagerChangedByHand("replaced")
        deletedAndSaved.store.delete("Ball")
        deletedAndSaved.store.save(ball.withFolder("toys"))
        replaced.store.save(ball.withFolder("toys"), isReplacing = true)
        assertEquals(deletedAndSaved.store.regenerateAll(), replaced.store.regenerateAll())
        assertEquals(deletedAndSaved.files(), replaced.files())
        assertContains(File(replaced.directory, "src/commonMain/kotlin/com/example/game/generated/Ball.kt").readText(), "// tuned\n")
        assertEquals(listOf(ball.withFolder("toys"), ActorTypeDefinition(name = "Wall")), replaced.store.load().types)
    }

    private class Project(val directory: File, val store: BlockTypeStore) {
        fun files() = directory.walkTopDown().filter { it.isFile }.associate { it.relativeTo(directory).invariantSeparatorsPath to it.readText() }
    }

    /**
     * A project in its own folder whose Manager type Ball, in a folder, has generated code changed by hand, next to an
     * Actor type Wall.
     */
    private fun projectWithABallManagerChangedByHand(name: String): Project {
        val directory = File(root, name)
        File(directory, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        val store = BlockTypeStore.open(directory)!!
        store.load()
        store.save(ManagerTypeDefinition(name = "Ball").withFolder("rules"))
        store.save(ActorTypeDefinition(name = "Wall"))
        store.regenerateAll()
        val generatedBall = File(directory, "src/commonMain/kotlin/com/example/game/generated/Ball.kt")
        generatedBall.writeText(generatedBall.readText() + "// tuned\n")
        assertEquals(setOf("Ball"), store.regenerateAll().changedByHand)
        return Project(directory, store)
    }

    @Test
    fun aStoreUsedBeforeLoadingStillFindsOldFiles() {
        optIn()
        BlockTypeStore.open(root)!!.save(ball.withFolder("old"))
        val store = BlockTypeStore.open(root)!!
        store.save(ball.withFolder("new"))
        assertFalse(File(root, ".kubriko/actors/old/Ball.json").exists())
        assertTrue(File(root, ".kubriko/actors/new/Ball.json").isFile)
    }

    @Test
    fun aFileCopiedInAfterLoadingIsLeftForTheNextLoadToReport() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        store.save(ball)
        store.load()
        File(root, ".kubriko/actors/Ball.json").copyTo(File(root, ".kubriko/actors/toys/Ball.json"))
        store.save(ball.withFolder("balls"))
        assertTrue(File(root, ".kubriko/actors/toys/Ball.json").isFile)
        assertFalse(File(root, ".kubriko/actors/Ball.json").exists())
        assertEquals(
            listOf(".kubriko/actors/balls/Ball.json", ".kubriko/actors/toys/Ball.json"),
            store.load().unreadableFiles.map { it.path },
        )
    }

    @Test
    fun anUnreadableFileIsNeverDeletedThroughTheIndex() {
        optIn()
        val store = BlockTypeStore.open(root)!!
        val broken = File(root, ".kubriko/actors/toys/Ball.json").apply { parentFile.mkdirs() }.apply { writeText("not JSON") }
        store.load()
        store.save(ball.withFolder("balls"))
        store.save(ball)
        store.delete("Ball")
        assertEquals("not JSON", broken.readText())
        assertFalse(File(root, ".kubriko/actors/balls/Ball.json").exists())
        assertFalse(File(root, ".kubriko/actors/Ball.json").exists())
    }

    private fun BlockTypeStore.saveAndRegenerate(definition: BlockTypeDefinition): Set<String> {
        save(definition)
        return regenerateAll().changedByHand
    }

    private fun BlockTypeStore.deleteAndRegenerate(name: String): Set<String> {
        delete(name)
        return regenerateAll().changedByHand
    }
}
