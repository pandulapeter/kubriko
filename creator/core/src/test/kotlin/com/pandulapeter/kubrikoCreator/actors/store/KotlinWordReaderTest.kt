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

import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EveryKotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinWordReaderTest {

    @Test
    fun whatAFunctionSaysIsRead() {
        val words = KotlinWordReader.read(KotlinSource(EveryKotlinWord.text), EveryKotlinWord.PATH, KotlinSurroundings(KotlinEnum.allIn(KotlinSource(EveryKotlinWord.text)), "com.example.integration.generated")).associateBy { it.functionName }
        assertEquals(listOf("walk", "paint", "crowdSize", "townName", "isNight", "greet", "boast", "scold", "moveOn", "WIND", "isHighUp", "follow", "lookAt", "adopt", "distanceBetween", "isTired", "seesWayOut", "rain", "isRaining", "pour", "waitForDryWeather", "watch", "write", "isFull", "onPageFinished", "rest", "onStruck", "isWornOut", "onMet"), words.keys.toList())
        val walk = words.getValue("walk")
        assertEquals("com.example.integration.words.walk", walk.qualifiedName)
        assertEquals("Positionable", walk.receiver)
        assertEquals("Walk {distance} at {speed}", walk.sentence)
        assertEquals("Motion", walk.category)
        assertEquals(CustomBlockIcon.MOVE_TOWARDS, walk.icon)
        assertEquals("Walks on.", walk.description)
        assertEquals(
            listOf(PropertyDefinition.Number("distance"), PropertyDefinition.Number("speed", 2f), PropertyDefinition.Number("steps", 1f)),
            walk.parameters.map { it.definition },
        )
        assertEquals(
            listOf(CustomBlockResult.NUMBER, CustomBlockResult.TEXT, CustomBlockResult.TOGGLE),
            listOf("crowdSize", "townName", "isNight").map { words.getValue(it).result },
        )
    }

    @Test
    fun aFunctionWithAStepBesideItTakesTime() {
        fun stepOf(code: String) = read(code).singleOrNull()?.step
        assertEquals("walking", stepOf("@BlockSentence(\"Walk\", step = \"walking\")\nfun walk() = println()\n\nfun walking(deltaTimeInMilliseconds: Int): Boolean = false"))
        assertEquals("walking", stepOf("import com.pandulapeter.kubriko.actor.traits.Positionable\n\n@BlockSentence(\"Walk\", step = \"walking\")\nfun Positionable.walk() {}\n\ninternal fun Positionable.walking(delta: Int): Boolean = false"))
        assertEquals(null, stepOf("@BlockSentence(\"Walk\", step = \"\")\nfun walk() {}"))
        assertEquals("game.Guard.walking", read("class Guard {\n    @BlockSentence(\"Walk\", step = \"walking\")\n    fun walk() {}\n\n    fun walking(deltaTimeInMilliseconds: Int): Boolean = false\n}").single().stepQualifiedName)
    }

    @Test
    fun aFunctionNamingAStepThatIsntThereOrCantBeCalledEveryFrameIsNoWord() {
        val word = "@BlockSentence(\"Walk\", step = \"walking\")\nfun walk() {}\n\n"
        assertEquals(emptyList(), read(word))
        assertEquals(emptyList(), read(word + "private fun walking(deltaTimeInMilliseconds: Int): Boolean = false"))
        assertEquals(emptyList(), read(word + "fun walking(seconds: Float): Boolean = false"))
        assertEquals(emptyList(), read(word + "fun walking(deltaTimeInMilliseconds: Int) = Unit"))
        assertEquals(emptyList(), read(word + "fun walking(deltaTimeInMilliseconds: Int): Boolean? = null"))
        assertEquals(emptyList(), read("@BlockSentence(\"it is wet\", step = \"walking\")\nval isWet: Boolean = true\n\nfun walking(deltaTimeInMilliseconds: Int): Boolean = false"))
        assertEquals(emptyList(), read("import com.pandulapeter.kubriko.actor.traits.Positionable\n\n" + word.replace("fun walk()", "fun Positionable.walk()") + "fun walking(deltaTimeInMilliseconds: Int): Boolean = false"))
        assertEquals(emptyList(), read("@BlockSentence(\"Walk\", step = \"walking\")\nfun walk(): Float = 1f\n\nfun walking(deltaTimeInMilliseconds: Int): Boolean = false"))
        assertEquals(emptyList(), read("class Weather : Manager() {\n    @BlockSentence(\"Wait\", step = \"raining\")\n    fun waitDry() {}\n\n    protected fun raining(deltaTimeInMilliseconds: Int): Boolean = false\n}"))
        assertEquals("raining", read("open class Weather {\n    @BlockSentence(\"Wait\", step = \"raining\")\n    protected fun waitDry() {}\n\n    protected fun raining(deltaTimeInMilliseconds: Int): Boolean = false\n}").single().step)
        assertEquals(emptyList(), read("class Guard {\n    @BlockSentence(\"Walk\", step = \"walking\")\n    fun walk() {}\n}\n\nclass Dog {\n    fun walking(deltaTimeInMilliseconds: Int): Boolean = false\n}"))
    }

    @Test
    fun onlyAFunctionSayingSoIsExpensive() {
        fun isExpensive(arguments: String) = read("@BlockSentence($arguments)\nfun look(): Boolean = true").single().isExpensive
        assertEquals(listOf(true, true), listOf("\"it sees\", isExpensive = true", "\"it sees\", \"\", \"\", \"\", true").map(::isExpensive))
        assertEquals(listOf(false, false), listOf("\"it sees\"", "\"it sees\", isExpensive = false").map(::isExpensive))
    }

    @Test
    fun theSentenceMayBeNamedSplitOrHoldWhatLooksLikeCode() {
        assertEquals(listOf("Say (hi), \"you\""), sentencesOf("@BlockSentence(\n    sentence = \"Say (hi), \" +\n        \"\\\"you\\\"\",\n)\n@Suppress(\"unused\")\ninternal fun say() {}"))
        assertEquals(listOf("Wait"), sentencesOf("@BlockSentence(\"Wait\")\nfun wait(isLong: Boolean = 2 > 1, seconds: Float) = Unit"))
        assertEquals(listOf("isLong", "seconds"), read("@BlockSentence(\"Wait\")\nfun wait(isLong: Boolean = 2 > 1, seconds: Float) = Unit").single().parameters.map { it.definition.name })
    }

    @Test
    fun onlyAPlainDefaultIsKnown() {
        val word = read(
            """@BlockSentence("Act")
            fun act(a: Float = 1_000.5f, b: String = "Hi\n" + "\u00e9", c: Float = SPEED, d: String = "Hi ${'$'}name", e: Boolean = true, // Why not
                f: Int = 3 /* tries */) {}""",
        ).single()
        assertEquals(
            listOf(PropertyDefinition.Number("a", 1000.5f), PropertyDefinition.Text("b", "Hi\n\u00e9"), PropertyDefinition.Number("c"), PropertyDefinition.Text("d"), PropertyDefinition.Toggle("e", true), PropertyDefinition.Number("f", 3f)),
            word.parameters.map { it.definition },
        )
        assertEquals(listOf("c", "d"), "abcdef".map { it.toString() }.filter(word::hasOwnDefaultFor))
    }

    @Test
    fun escapesInTheAnnotationAreRead() {
        val word = read("@BlockSentence(\"Caf\\u00e9\", description = \"Walks on.\\nStops.\")\nfun act() {}").single()
        assertEquals("Caf\u00e9" to "Walks on. Stops.", word.sentence to word.description)
    }

    @Test
    fun aLongStringElsewhereInTheFileIsNoProblem() =
        assertEquals(listOf("Act"), sentencesOf("val level = \"${"#".repeat(200_000)}\"\n\n@BlockSentence(\"Act\")\nfun act() {}"))

    @Test
    fun aClassOfTheGamesOwnIsNotTakenForALibrarysOfSimilarName() {
        assertEquals(emptyList(), sentencesOf("import androidx.compose.ui.graphics.ColorFilter\n\n@BlockSentence(\"Paint\")\nfun paint(color: Color) {}"))
        assertEquals(listOf("Paint"), sentencesOf("import androidx.compose.ui.graphics.Color\n\n@BlockSentence(\"Paint\")\nfun paint(color: Color) {}"))
    }

    @Test
    fun whatStandsBeforeTheAnnotationCountsToo() {
        listOf("@Composable", "private", "@Composable\n@OptIn(\n    Some::class,\n)", "@androidx.compose.runtime.Composable internal").forEach {
            assertEquals(emptyList(), sentencesOf("fun other() = Unit\n\n$it\n@BlockSentence(\"Act\")\nfun act() {}"), it)
        }
        assertEquals(listOf("Act"), sentencesOf("private fun other(private: Int) = Unit\n\n@Suppress(\"unused\")\n@BlockSentence(\"Act\")\nfun act() {}"))
    }

    @Test
    fun aPropertyIsReadWhenItsDeclaredTypeIsAResult() {
        val words = KotlinWordReader.read(KotlinSource(EveryKotlinWord.text), EveryKotlinWord.PATH).filter { it.isProperty }
        assertEquals(
            listOf(Triple("WIND", null, CustomBlockResult.NUMBER), Triple("isHighUp", "Positionable", CustomBlockResult.TOGGLE), Triple("rain", null, CustomBlockResult.NUMBER), Triple("isWornOut", null, CustomBlockResult.TOGGLE)),
            words.map { Triple(it.functionName, it.receiver, it.result) },
        )
        listOf("var a: Float = 1f", "val a: String\n    get() = \"\"", "internal val a: Boolean by lazy { true }", "lateinit var a: String").forEach {
            assertEquals(listOf("A"), sentencesOf("@BlockSentence(\"A\")\n$it"), it)
        }
        listOf("val a = 1f", "val a: Float? = null", "val a: Int = 1", "val a: Float.() -> Unit = {}", "private val a: Float = 1f", "val a: String @Composable get() = \"\"", "val a: String\n    @Composable\n    get() = \"\"", "@get:Composable val a: String get() = \"\"", "val <T> T.a: Float get() = 1f").forEach {
            assertEquals(emptyList(), sentencesOf("@BlockSentence(\"A\")\n$it"), it)
        }
    }

    @Test
    fun accentedNamesAndNestedAnnotationsAreRead() {
        val word = read("@BlockSentence(\"S\u00e9ta\")\n@Deprecated(\"Old\", ReplaceWith(\"walk()\"))\nfun s\u00e9ta(t\u00e1v: Float) {}").single()
        assertEquals("s\u00e9ta" to listOf("t\u00e1v"), word.functionName to word.parameters.map { it.definition.name })
        assertEquals(emptyList(), sentencesOf("@get:Composable\n@BlockSentence(\"A\")\nval a: String get() = \"\""))
    }

    @Test
    fun anActorMayBeAnyOrOfAGeneratedClass() {
        fun typesIn(imports: String, parameter: String) =
            KotlinWordReader.read(KotlinSource("package game\n\n$imports\n\n@BlockSentence(\"Act\")\nfun act($parameter) {}"), "Words.kt", KotlinSurroundings(generatedPackage = "game.generated", classNames = KotlinSurroundings.classNamesIn(KotlinSource("package game\n\ninternal class Orc")))).singleOrNull()?.parameters?.map { it.definition to it.kotlinType }
        fun actor(kotlinType: String) = listOf(PropertyDefinition.Actor("who") to kotlinType)
        assertEquals(actor("Positionable"), typesIn("import com.pandulapeter.kubriko.actor.traits.Positionable", "who: Positionable"))
        assertEquals(actor("Goblin"), typesIn("import game.generated.Goblin", "who: Goblin"))
        assertEquals(actor("Goblin"), typesIn("import game.generated.*", "who: Goblin"))
        assertEquals(actor("Goblin"), typesIn("", "who: game.generated.Goblin"))
        listOf("import game.other.Goblin\nimport game.generated.*", "import game.generated.GoblinBase", "").forEach { assertEquals(null, typesIn(it, "who: Goblin"), it) }
        assertEquals(null, typesIn("import game.generated.*", "who: Goblin?"))
        assertEquals(null, typesIn("import game.generated.*", "who: Orc"), "The file's own package comes first.")
    }

    @Test
    fun aFunctionBlocksCannotCallIsLeftOut() {
        listOf(
            "private fun act() {}",
            "suspend fun act() {}",
            "fun <T> act() {}",
            "fun act(values: Map<String, Int>) {}",
            "fun act(key: Key) {}",
            "fun Actor.act() {}",
        ).forEach { assertEquals(emptyList(), sentencesOf("@BlockSentence(\"Act\")\n$it"), it) }
        listOf("object Walker {\n    $1\n}", "class Walker {\n    class Leg {\n        $1\n    }\n}", "class Other\n\nfun walk() {\n    $1\n}").forEach {
            assertEquals(emptyList(), sentencesOf(it.replace("$1", "@BlockSentence(\"Act\") fun act() {}")), it)
        }
        assertEquals(emptyList(), sentencesOf("// @BlockSentence(\"Act\")\nfun act() {}"))
        assertEquals(emptyList(), sentencesOf("@BlockSentence(\"Act\""))
    }

    @Test
    fun aPropertyOfTheConstructorIsAMember() =
        assertEquals(listOf("game.Walker.pace"), read("open class Walker(\n    @BlockSentence(\"its pace\") val pace: Float = 1f,\n) : Actor").map { it.qualifiedName })

    @Test
    fun aMemberKnowsItsClass() {
        val members = read("abstract class Walker(\n    val pace: Float = 1f,\n) : Actor {\n    @BlockSentence(\"Act\")\n    protected open fun act() {}\n\n    @BlockSentence(\"Wave\")\n    fun Actor.wave() {}\n}\n\nfun interface Talker {\n    @BlockSentence(\"Talk\")\n    fun talk()\n}")
        assertEquals(listOf<Pair<String, String?>>("game.Walker.act" to "game.Walker", "game.Talker.talk" to "game.Talker"), members.map { it.qualifiedName to it.owner })
    }

    @Test
    fun anEventIsAMemberWithoutAResultWhoseParametersBlocksCanAllRead() {
        fun eventsOf(function: String) = read("open class Walker : Actor {\n    @EventSentence(\"When it is hit\", \"Ouch\")\n    open $function\n}").map { it.asCustomEvent }
        assertEquals(
            listOf(CustomEventDefinition("game.Walker.onHit", description = "Ouch", parameters = listOf(PropertyDefinition.Number("power")), hasSender = true)),
            eventsOf("fun onHit(by: com.pandulapeter.kubriko.actor.Actor, power: Int) {}"),
        )
        listOf("fun onHit(): Unit = act()", "fun onHit() = Unit", "fun onHit()\n\n    val x = 3").forEach { assertEquals(1, eventsOf(it).size, it) }
        listOf(
            "fun onHit() = act()",
            "fun onHit(): Boolean = true",
            "fun onHit(where: Place) {}",
            "fun onHit(where: Place = Place()) {}",
            "fun onHit(body: Float) {}",
            "fun onHit(a: com.pandulapeter.kubriko.actor.Actor, b: com.pandulapeter.kubriko.actor.Actor) {}",
            "val hit: Boolean get() = true",
        ).forEach { assertEquals(emptyList(), eventsOf(it), it) }
        assertEquals(emptyList(), read("@EventSentence(\"When it is hit\")\nfun onHit() {}"))
    }

    private fun read(code: String) = KotlinWordReader.read(KotlinSource("package game\n\n$code"), "Words.kt")

    private fun sentencesOf(code: String) = read(code).map { it.sentence }
}
