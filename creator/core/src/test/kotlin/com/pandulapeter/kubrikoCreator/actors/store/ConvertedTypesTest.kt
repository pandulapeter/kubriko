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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.EveryBlockTypes
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.testing.withoutOpening
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ConvertedTypesTest {
    private val root = createTempDirectory().toFile()
    private val source = File(root, "src/commonMain/kotlin/com/example/game")
    private val generated = File(source, "generated")
    private val wall = ActorTypeDefinition(name = "Wall", shape = ActorShape.RECTANGLE)
    private val spark = ActorTypeDefinition(
        name = "Spark",
        sprite = "drawable/spark.png",
        events = listOf(
            EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.BounceOffEdge)),
            EventDefinition(EventType.COLLISION, otherActorType = "Wall", blocks = listOf(BlockDefinition.BounceOffOther)),
        ),
    )

    private fun store() = assertNotNull(
        BlockTypeStore.open(
            root.also {
                File(it, ".kubriko/project.json").apply {
                    parentFile.mkdirs()
                    writeText("""{ "packageName": "com.example.game" }""")
                }
            },
        ),
    )

    private fun BlockTypeStore.withSparkAndWall() = apply {
        save(spark)
        save(wall)
        regenerateAll()
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aConvertedTypesClassMovesIntoThePackageAndItsDefinitionAndGeneratedClassGo() {
        val store = store().withSparkAndWall()
        store.convertToCode(spark)
        val converted = File(source, "Spark.kt").readText()
        assertTrue(converted.startsWith("package com.example.game\n"), converted)
        assertContains(converted, "import com.example.game.generated.GeneratedScenes\n")
        assertContains(converted, "import com.example.game.generated.Wall\n")
        assertFalse(File(root, ".kubriko/actors/Spark.json").exists())
        assertFalse(File(generated, "Spark.kt").exists())
        assertTrue(File(root, ".kubriko/converted/Spark.json").isFile)
        assertEquals("src/commonMain/kotlin/com/example/game/Spark.kt", store.convertedClassPath("Spark"))
        val loaded = store.load()
        assertEquals(listOf("Wall"), loaded.types.map { it.name })
        assertEquals(listOf("Spark"), loaded.convertedNames)
    }

    @Test
    fun aConvertedTypesClassImportsTheBaseClassOfATypeWithChildren() {
        val store = store().withSparkAndWall().apply {
            save(ActorTypeDefinition(name = "ThickWall", parent = "Wall"))
            regenerateAll()
        }
        store.convertToCode(spark)
        assertContains(File(source, "Spark.kt").readText(), "import com.example.game.generated.WallBase\n")
    }

    @Test
    fun aConvertedClassImportsWhateverOfTheGeneratedCodeItNames() {
        val store = store()
        EveryBlockTypes.all.forEach(store::save)
        store.regenerateAll()
        EveryBlockTypes.all.filterIsInstance<ActorTypeDefinition>().forEach { type ->
            val (imports, code) = store.convertedClass(type.name).lines().partition { it.startsWith("import ") }
            val named = KotlinIdentifiers.find(code.joinToString("\n")).map { it.name }.filterTo(HashSet()) { it.startsWith("Generated") }
            assertEquals(emptySet(), named - imports.mapTo(HashSet()) { it.substringAfterLast('.') }, type.name)
        }
    }

    @Test
    fun theGeneratedCodeStillGivesAConvertedTypeItsSpriteAndCollisionsButNoClass() {
        val store = store().withSparkAndWall()
        store.convertToCode(spark)
        store.regenerateAll()
        assertFalse(File(generated, "Spark.kt").exists())
        assertFalse("Spark.metadata" in File(generated, "GeneratedActorTypes.kt").readText())
        assertContains(File(generated, "GeneratedSprites.kt").readText(), "spark")
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "CollisionManager")
        assertContains(File(generated, "Wall.kt").readText(), "Collidable")
        assertContains(BlockTypeStore.open(root)!!.load().convertedNames, "Spark")
    }

    @Test
    fun aConvertedSolidTypeStillHasWhatItMovesThrough() {
        val store = store().withSparkAndWall()
        val solid = spark.copy(isSolid = true)
        store.save(solid)
        store.regenerateAll()
        store.convertToCode(solid)
        store.regenerateAll()
        assertContains(File(source, "Spark.kt").readText(), "import com.example.game.generated.GeneratedSolids\n")
        assertTrue(File(generated, "GeneratedSolids.kt").isFile)
    }

    @Test
    fun aConvertedTypeThatStaysWhenTheSceneChangesIsStillTakenAlong() {
        val store = store().withSparkAndWall()
        val staying = spark.copy(staysBetweenScenes = true)
        store.save(staying)
        store.regenerateAll()
        store.convertToCode(staying)
        store.regenerateAll()
        assertContains(File(source, "Spark.kt").readText(), "GeneratedScenes.StayingActor")
        assertContains(File(generated, "GeneratedScenes.kt").readText(), "interface StayingActor : ")
    }

    @Test
    fun aConvertedTypeThatGoesAroundOthersStillHasWhatTakesItAround() {
        val store = store().withSparkAndWall()
        val walking = spark.copy(isSolid = true, events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo()))))
        store.save(walking)
        store.regenerateAll()
        store.convertToCode(walking)
        store.regenerateAll()
        assertContains(File(source, "Spark.kt").readText(), "import com.example.game.generated.GeneratedNavigation\n")
        assertTrue(File(generated, "GeneratedNavigation.kt").isFile)
        assertContains(File(generated, "KubrikoWiring.kt").readText(), "NavigationManager.newInstance()")
    }

    @Test
    fun aSolidTypeConvertedBeforeAnythingWentAroundOthersIsGoneAroundToo() {
        val store = store().withSparkAndWall()
        val solid = spark.copy(isSolid = true)
        store.save(solid)
        store.regenerateAll()
        store.convertToCode(solid)
        store.regenerateAll()
        val solids = File(generated, "GeneratedSolids.kt")
        assertFalse("avigation" in solids.readText())
        store.save(ActorTypeDefinition(name = "Walker", isSolid = true, events = listOf(EventDefinition(EventType.ROUTINE, routine = "walk", blocks = listOf(MovingBlock.WalkTo())))))
        store.regenerateAll()
        assertContains(File(source, "Spark.kt").readText(), "GeneratedSolids.Solid")
        assertContains(solids.readText().substringAfter("interface Solid :").substringBefore("}"), "NavigationObstacle")
        // One changed by hand stays as it is, so what goes around can't count on it.
        assertEquals(1, Regex("NavigationObstacle").findAll(File(generated, "GeneratedNavigation.kt").readText()).count())
        assertContains(File(generated, "GeneratedNavigation.kt").readText(), "actor as? com.pandulapeter.kubriko.navigation.NavigationObstacle")
    }

    @Test
    fun aFileWhereTheClassGoesIsNeverWrittenOverAndNothingChanges() {
        val store = store().withSparkAndWall()
        File(source, "Spark.kt").writeText("class Spark")
        assertFailsWith<IOException> { store.convertToCode(spark) }
        assertEquals("class Spark", File(source, "Spark.kt").readText())
        assertTrue(File(root, ".kubriko/actors/Spark.json").isFile)
        assertTrue(File(generated, "Spark.kt").isFile)
        assertFalse(File(root, ".kubriko/converted").exists())
    }

    @Test
    fun aRecordThatCantBeWrittenTakesTheClassBackOut() {
        val store = store().withSparkAndWall()
        File(root, ".kubriko/converted").writeText("not a folder")
        assertFailsWith<IOException> { store.convertToCode(spark) }
        assertFalse(File(source, "Spark.kt").exists())
        assertTrue(File(root, ".kubriko/actors/Spark.json").isFile)
        assertTrue(File(generated, "Spark.kt").isFile)
    }

    @Test
    fun aDefinitionThatCantBeDeletedLeavesTheTypeAsItWas() {
        val store = store().withSparkAndWall()
        val definitions = File(root, ".kubriko/actors")
        definitions.setWritable(false)
        try {
            assumeTrue("This system lets a file be deleted from a folder that isn't writable.", !File(definitions, "Spark.json").let { it.delete().also { deleted -> if (deleted) it.writeText("{}") } })
            assertFailsWith<IOException> { store.convertToCode(spark) }
        } finally {
            definitions.setWritable(true)
        }
        assertFalse(File(source, "Spark.kt").exists())
        assertFalse(File(root, ".kubriko/converted/Spark.json").exists())
        assertEquals(listOf("Spark", "Wall"), store.load().types.map { it.name })
        assertEquals(emptyList(), store.load().convertedNames)
        assertTrue(File(generated, "Spark.kt").isFile)
    }

    @Test
    fun aDefinitionWhoseChangeMadeOutsideCantBeKeptLeavesTheTypeAsItWas() {
        val store = store().withSparkAndWall()
        val outside = """{ "name": "Spark", "width": 77 }"""
        val definition = File(root, ".kubriko/actors/Spark.json").apply { writeText(outside) }
        File(root, ".kubriko/local/overwritten").apply { parentFile.mkdirs() }.writeText("not a folder")
        assertFailsWith<IOException> { store.convertToCode(spark) }
        assertEquals(outside, definition.readText())
        assertFalse(File(source, "Spark.kt").exists())
        assertFalse(File(root, ".kubriko/converted/Spark.json").exists())
        assertTrue(File(generated, "Spark.kt").isFile)
    }

    @Test
    fun anUnreadableRecordOfAConvertedTypeIsReportedAndStopsTheGeneratedCodeFromChanging() {
        val store = store().withSparkAndWall()
        File(root, ".kubriko/converted/Bolt.json").apply {
            parentFile.mkdirs()
            writeText("{ not json")
        }
        val loaded = store.load()
        assertEquals(listOf(".kubriko/converted/Bolt.json"), loaded.unreadableFiles.map { it.path })
        assertEquals(RegeneratedCode(), store.regenerateAll())
    }

    @Test
    fun aConvertedTypeWhoseRecordCantBeOpenedStaysConverted() {
        val store = store().withSparkAndWall()
        store.convertToCode(spark)
        withoutOpening(File(root, ".kubriko/converted/Spark.json")) {
            val loaded = store.load()
            assertEquals(listOf("Spark"), loaded.convertedNames)
            assertEquals(listOf(".kubriko/converted/Spark.json"), loaded.unreadableFiles.map { it.path })
        }
        assertEquals(emptyList(), store.load().unreadableFiles)
    }

    @Test
    fun aRecordOfAConvertedTypeNamedOtherThanItsFileNamesTheTypeInside() {
        val store = store().withSparkAndWall()
        store.convertToCode(spark)
        File(root, ".kubriko/converted/Spark.json").renameTo(File(root, ".kubriko/converted/Bolt.json"))
        assertEquals(
            listOf(UnreadableBlockTypeFile(".kubriko/converted/Bolt.json", BlockTypeFileProblem.NameMismatch("Spark"))),
            store.load().unreadableFiles,
        )
    }
}
