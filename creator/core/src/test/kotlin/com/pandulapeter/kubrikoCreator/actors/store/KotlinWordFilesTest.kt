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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class KotlinWordFilesTest {
    private val root = createTempDirectory().toFile()
    private val file = File(root, "src/commonMain/kotlin/game/Words.kt")
    private val store by lazy {
        File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        assertNotNull(BlockTypeStore.open(root))
    }

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun declare(function: String) {
        file.parentFile.mkdirs()
        file.writeText("package game\n\n@BlockSentence(\"Act\")\nfun $function() {}\n")
    }

    @Test
    fun theWordsFollowTheirFiles() {
        declare("act")
        assertEquals(listOf("game.act"), store.load().words.map { it.qualifiedName })
        declare("perform")
        assertEquals(listOf("game.perform"), store.load().words.map { it.qualifiedName })
        file.delete()
        assertEquals(emptyList(), store.load().words)
    }

    @Test
    fun whatAFileWouldDeclareIsToldWithoutBeingRemembered() {
        declare("act")
        store.load()
        val path = "src/commonMain/kotlin/game/Words.kt"
        fun wordsWith(path: String, function: String) = store.wordsWith(path, "package game\n\n@BlockSentence(\"Act\")\nfun $function() {}\n").map { it.qualifiedName }
        assertEquals(listOf("game.perform"), wordsWith(path, "perform"))
        assertEquals(listOf("game.act", "game.leap"), wordsWith("src/commonMain/kotlin/game/New.kt", "leap"))
        val loaded = store.load()
        assertEquals(listOf("game.act"), loaded.words.map { it.qualifiedName })
        assertEquals(emptyMap(), loaded.wordHistory.renames)
    }

    @Test
    fun aRenameWhileTheProjectWasClosedIsKnownOnceItIsOpened() {
        declare("act")
        store.load()
        declare("perform")
        assertEquals(mapOf("game.act" to "game.perform"), assertNotNull(BlockTypeStore.open(root)).load().wordHistory.renames)
    }

    @Test
    fun aParametersChoicesFollowTheEnumsOwnFile() {
        fun choices() = store.load().words.map { it.choicesOf("gait") }
        file.parentFile.mkdirs()
        file.writeText("package game\n\nimport game.moves.Gait\n\n@BlockSentence(\"Go at a {gait}\")\nfun go(gait: Gait) {}\n")
        assertEquals(emptyList(), choices())
        val enum = File(root, "src/commonMain/kotlin/game/moves/Gait.kt").apply { parentFile.mkdirs() }
        enum.writeText("package game.moves\n\nenum class Gait { WALK, RUN }\n")
        assertEquals(listOf(listOf("WALK", "RUN")), choices())
        enum.writeText("package game.moves\n\nenum class Gait { WALK, TROT, RUN }\n")
        assertEquals(listOf(listOf("WALK", "TROT", "RUN")), choices())
        enum.writeText("package game.other\n\nenum class Gait { WALK, RUN }\n")
        assertEquals(emptyList(), choices())
    }

    @Test
    fun aFileThatCannotBeReadKeepsItsWordsAndFailsNothing() {
        declare("act")
        store.load()
        declare("perform")
        assumeTrue(file.setReadable(false) && !file.canRead())
        assertEquals(listOf("game.act"), store.load().words.map { it.qualifiedName })
        file.setReadable(true)
        assertEquals(listOf("game.perform"), store.load().words.map { it.qualifiedName })
    }

    @Test
    fun aCategoryTakesTheSpellingTheCustomBlocksUse() {
        store.save(ActorTypeDefinition("Walker", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", category = "Combat"))))
        file.parentFile.mkdirs()
        file.writeText("package game\n\n@BlockSentence(\"Act\", category = \"combat\")\nfun act() {}\n")
        assertEquals("Combat", store.load().words.single().category)
    }

    @Test
    fun theCodeFollowsAWordThatGoesMissingAndComesBack() {
        store.save(ActorTypeDefinition("Walker", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("game.act"))))))
        declare("act")
        assertContains(generated(), "import game.act as act_\n")
        assertContains(generated(), "        act_()\n")
        file.delete()
        assertContains(generated(), "// There is no custom Block called game.act to call.")
        declare("act")
        assertContains(generated(), "        act_()\n")
    }

    @Test
    fun aTextOnSeveralLinesHasNoWindowsLineBreaks() {
        file.parentFile.mkdirs()
        file.writeText("package game\r\n\r\n@BlockSentence(\"Say {what}\")\r\nfun say(what: String = \"\"\"Good\r\nmorning\"\"\") {}\r\n")
        assertEquals(PropertyDefinition.Text("what", "Good\nmorning"), store.load().words.single().parameters.single().definition)
    }

    @Test
    fun aWordOfAPackageCalledLikeAKeywordIsImportedInBackticks() {
        file.parentFile.mkdirs()
        file.writeText("package game.`in`\n\n@BlockSentence(\"Act\")\nfun act() {}\n")
        store.save(ActorTypeDefinition("Walker", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("game.in.act"))))))
        assertContains(generated(), "import game.`in`.act as act_\n")
    }

    @Test
    fun aMemberIsAWordOnlyOfTheParentsThatHaveIt() {
        file.parentFile.mkdirs()
        file.writeText(
            "package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\nabstract class Creature : Actor {\n    @BlockSentence(\"Rest\")\n    fun rest() = Unit\n\n" +
                "    @BlockSentence(\"Eat {food}\")\n    open fun eat(food: String) = Unit\n}\n\nclass Rock : Actor {\n    @BlockSentence(\"Roll\")\n    fun roll() = Unit\n}\n",
        )
        File(file.parentFile, "Walker.kt").writeText("package game\n\nopen class Walker : Creature() {\n    override fun eat(meal: String) = Unit\n}\n")
        val loaded = store.load()
        assertEquals(listOf("game.Creature", "game.Walker"), loaded.kotlinParents.map { it.qualifiedName })
        assertEquals(mapOf("game.Creature.eat" to setOf("game.Creature"), "game.Creature.rest" to setOf("game.Creature", "game.Walker")), loaded.words.associate { it.qualifiedName to it.parents })
    }

    @Test
    fun anEventIsOnlyOneOfTheParentsWhoseChildrenCanOverrideIt() {
        fun event(name: String, modifier: String = "open ") = "    @EventSentence(\"When $name\")\n    ${modifier}fun $name() {}\n"
        file.parentFile.mkdirs()
        file.writeText(
            "package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\ninterface Talker {\n${event("onSpokenTo", "")}}\n\nopen class Creature : Actor, Talker {\n" +
                event("onHit") + event("onFed", "") + event("onPet") + "    private fun _onPet() {}\n    @BlockSentence(\"Call it\")\n" + event("onCalled") + "}\n",
        )
        File(file.parentFile, "Walker.kt").writeText("package game\n\nopen class Walker : Creature() {\n    final override fun onHit() {}\n}\n")
        val both = setOf("game.Creature", "game.Walker")
        val words = store.load().words
        assertEquals(mapOf("game.Creature.onHit" to setOf("game.Creature"), "game.Talker.onSpokenTo" to both), words.filter { it.isEvent }.associate { it.qualifiedName to it.parents })
        assertEquals(listOf("game.Creature.onCalled"), words.filterNot { it.isEvent }.map { it.qualifiedName })
    }

    @Test
    fun aParentHasOneEventForAFunctionAndNoneForOneBlocksCall() {
        fun annotated(annotation: String, code: String) = "    @$annotation\n    $code\n"
        file.parentFile.mkdirs()
        file.writeText(
            "package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\nabstract class Creature : Actor {\n    abstract var stamina: Float\n" +
                annotated("EventSentence(\"When hit\")", "open fun onHit() {}") +
                annotated("EventSentence(\"When fed\")", "open fun onFed() {}") +
                annotated("EventSentence(\"When tired\")", "open fun onTired(stamina: Float) {}") +
                "    open fun onPet(how: String) {}\n" + annotated("EventSentence(\"When petted\")", "fun onPet(times: Int) {}") +
                "    fun onSeen(how: String) {}\n" + annotated("EventSentence(\"When seen\")", "open fun onSeen(times: Int = 1) {}") + "}\n",
        )
        File(file.parentFile, "Walker.kt").writeText(
            "package game\n\nabstract class Walker : Creature() {\n" +
                annotated("EventSentence(\"When the walker is hit\")", "override fun onHit() {}") +
                annotated("BlockSentence(\"Feed it\")", "override fun onFed() {}") + "}\n",
        )
        val creature = setOf("game.Creature")
        val walker = setOf("game.Walker")
        assertEquals(
            mapOf("game.Creature.onFed" to creature, "game.Creature.onHit" to creature, "game.Creature.onSeen" to creature + walker, "game.Walker.onHit" to walker),
            store.load().words.filter { it.isEvent }.associate { it.qualifiedName to it.parents },
        )
    }

    @Test
    fun aManagersMembersAreForEveryTypeAndItIsCreatedUnlessTheGameDoes() {
        file.parentFile.mkdirs()
        fun member(code: String) = "    @BlockSentence(\"Act\")\n    $code\n"
        file.writeText(
            "package game\n\nimport com.pandulapeter.kubriko.manager.Manager\n\nclass Weather : Manager() {\n" + member("fun pour() {}") + member("protected fun dry() {}") + "    protected fun pour(size: Int) {}\n" + "}\n\n" +
                "class Given(val size: Int) : Manager() {\n" + member("fun give() {}") + "}\n\nabstract class Base : Manager() {\n" + member("fun rest() {}") + "}\n",
        )
        val words = store.load().words
        assertEquals(listOf("game.Base.rest" to false, "game.Weather.pour" to true), words.map { it.qualifiedName to it.isInManager })
        assertEquals(setOf("game.Base"), words.first().parents, "Only a Manager type extending it has one.")
        val generated = File(file.parentFile, "generated/KubrikoWiring.kt").also { it.parentFile.mkdirs() }
        generated.writeText("package game.generated\n\nval managers = listOf(game.Weather())\n")
        val files = KotlinWordFiles(file.parentFile, file.parentFile, "game.generated")
        assertEquals(listOf("game.Weather"), files.read().managers)
        val game = File(file.parentFile, "Game.kt")
        game.writeText("package game\n\n// Weather()\nval type = Weather::class\n")
        assertEquals(listOf("game.Weather"), files.read().managers)
        fun managersWith(text: String): List<String> {
            game.writeText(text)
            return files.read().managers
        }
        listOf(
            "package game\n\nval weather = Weather()\n",
            "package game.ui\n\nimport game.Weather\n\nfun create() = ::Weather\n",
            "package game.ui\n\nval managers = listOf(game.Weather())\n",
        ).forEach { assertEquals(emptyList(), managersWith(it), it) }
        listOf(
            "package game\n\nclass Storm : Weather()\n",
            "package game\n\nfun Weather(size: Int) = size\n\nval size = Weather(3)\n",
            "package game\n\nenum class Kind(val size: Int) { Weather(1) }\n",
            "package game.ui\n\nval weather = Weather()\n",
            "package game\n\nimport game.ui.Weather\n\nval weather = Weather()\n",
        ).forEach { assertEquals(listOf("game.Weather"), managersWith(it), it) }
    }

    @Test
    fun theTypeIdsAGamesOwnClassesRegisterAreKnownFromTheirFiles() {
        file.parentFile.mkdirs()
        val files = KotlinWordFiles(root, file.parentFile, "game.generated")
        file.writeText(
            """
            package game

            // EditableMetadata.create<Old, State>(typeId = "Old")
            val metadata = listOf(
                EditableMetadata.create<Spawner, State>(typeId = "Spawner") { State() },
                EditableMetadata<Gate>("Gate", { State(it) }) { State() },
                EditableMetadata(
                    typeId = "Boss",
                    deserializeState = { State("Other") },
                ),
                OtherMetadata(typeId = "Other"),
            )
            """.trimIndent(),
        )
        val generated = File(file.parentFile, "generated/Brick.kt").apply { parentFile.mkdirs() }
        generated.writeText("package game.generated\n\nval metadata = EditableMetadata.create<Brick, State>(typeId = \"Brick\") { State() }\n")
        assertEquals(listOf("Boss", "Gate", "Spawner"), files.read().typeIds)
    }

    private fun generated(): String {
        store.regenerateAll()
        return File(root, "${store.generatedPath}/Walker.kt").readText()
    }

    @Test
    fun thePluginManagersAGameCreatesForItsOnlyInstanceAreItsOwn() {
        file.parentFile.mkdirs()
        val files = KotlinWordFiles(file.parentFile, file.parentFile, "game.generated")
        fun createdWith(import: String, code: String): Set<String> {
            file.writeText("package game\n\nimport $import\n\n$code\n")
            return files.read().createdPluginManagers
        }
        val pointer = "com.pandulapeter.kubriko.pointerInput.PointerInputManager"
        val game = "val pointer = PointerInputManager.newInstance(isActiveAboveViewport = true)\nval kubriko = Kubriko.newInstance(pointer, *KubrikoWiring.createManagers().toTypedArray())"
        assertEquals(setOf("PointerInputManager"), createdWith(pointer, game))
        assertEquals(setOf("PointerInputManager"), createdWith("com.pandulapeter.kubriko.Kubriko", game.replace("= Pointer", "= com.pandulapeter.kubriko.pointerInput.Pointer")))
        assertEquals(emptySet(), createdWith("other.PointerInputManager", game))
        assertEquals(emptySet(), createdWith(pointer, "$game\nval menu = Kubriko.newInstance()"), "It may be the menu's.")
        assertEquals(emptySet(), createdWith(pointer, game.substringBefore('\n')))
    }
}
