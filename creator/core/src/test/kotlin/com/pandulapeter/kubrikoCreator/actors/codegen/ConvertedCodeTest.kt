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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ConvertedCodeTest {
    private val generated = GeneratedFile.withHeader(
        " from .kubriko/actors/Spark.json",
        """
        |package com.example.game.generated
        |
        |import com.pandulapeter.kubriko.actor.Actor
        |import com.pandulapeter.kubriko.manager.ActorManager
        |
        |class Spark : Actor {
        |    private lateinit var generatedScenes: GeneratedScenes
        |    private lateinit var hud: Hud
        |    // GeneratedSpritesheet is no class of the generated code.
        |}
        |
        """.trimMargin(),
    )

    @Test
    fun theClassMovesIntoThePackageImportingTheGeneratedClassesItNamesAndNothingElse() {
        assertEquals(
            """
            |package com.example.game
            |
            |import com.example.game.generated.GeneratedScenes
            |import com.example.game.generated.Hud
            |import com.pandulapeter.kubriko.actor.Actor
            |import com.pandulapeter.kubriko.manager.ActorManager
            |
            |class Spark : Actor {
            |    private lateinit var generatedScenes: GeneratedScenes
            |    private lateinit var hud: Hud
            |    // GeneratedSpritesheet is no class of the generated code.
            |}
            |
            """.trimMargin(),
            ConvertedCode.of(generated, "Spark", "com.example.game", setOf("Spark", "GeneratedScenes", "GeneratedSprites", "Hud", "KubrikoWiring")),
        )
    }

    @Test
    fun namesInCommentsAndPlainStringsOrImportedFromElsewhereAreNotImported() {
        val code = """
            |package com.example.game.generated
            |
            |import com.example.other.Score
            |
            |class Spark {
            |    val label = "Hud: Score"
            |    val counted = "${'$'}{Counter.value} sparks"
            |    /* Hud draws it. */
            |    val score = Score()
            |}
            |
        """.trimMargin()
        val converted = ConvertedCode.of(code, "Spark", "com.example.game", setOf("Hud", "Score", "Counter"))
        assertEquals(
            listOf("import com.example.game.generated.Counter", "import com.example.other.Score"),
            converted.lines().filter { it.startsWith("import ") },
        )
    }

    @Test
    fun aClassNamedBetweenStringsThatHoldOthersIsImported() {
        val code = "package com.example.game.generated\n\nclass Spark {\n    val label = \"${'$'}{names[\"Score\"]}\" + Hud.NAME + \"b\"\n}\n"
        val converted = ConvertedCode.of(code, "Spark", "com.example.game", setOf("Hud", "Score"))
        assertEquals(listOf("import com.example.game.generated.Hud"), converted.lines().filter { it.startsWith("import ") })
    }

    @Test
    fun windowsLineBreaksAreKept() {
        val converted = ConvertedCode.of(generated.replace("\n", "\r\n"), "Spark", "com.example.game", setOf("Hud"))
        assertEquals(converted.replace("\r\n", "\n"), ConvertedCode.of(generated, "Spark", "com.example.game", setOf("Hud")))
        assertEquals(converted.count { it == '\n' }, converted.split("\r\n").size - 1)
    }

    @Test
    fun aClassWithoutImportsGetsTheOnesItNeeds() {
        assertEquals(
            "package com.example.game\n\nimport com.example.game.generated.Hud\n\nclass Spark(val hud: Hud)\n",
            ConvertedCode.of("package com.example.game.generated\n\nclass Spark(val hud: Hud)\n", "Spark", "com.example.game", setOf("Hud")),
        )
    }

    @Test
    fun aClassOutsideTheGeneratedPackageIsRefused() {
        assertFailsWith<IllegalArgumentException> { ConvertedCode.of("package com.example.other\n\nclass Spark\n", "Spark", "com.example.game", emptySet()) }
    }
}
