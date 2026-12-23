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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EveryKotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinManagerClassTest {
    @Test
    fun aManagerHasWhatItsWholeLineDeclares() = assertEquals(
        listOf(
            KotlinParent(
                qualifiedName = "com.example.integration.words.Record",
                path = EveryKotlinWord.PATH,
                kind = BlockTypeKind.MANAGER,
                properties = listOf(PropertyDefinition.Number("pages")),
                memberNames = setOf("state", "write"),
            ),
            KotlinParent(
                qualifiedName = "com.example.integration.words.Chronicle",
                path = EveryKotlinWord.PATH,
                kind = BlockTypeKind.MANAGER,
                properties = listOf(PropertyDefinition.Color("ink"), PropertyDefinition.Number("pages")),
                memberNames = setOf("isFull", "onPageFinished", "onGameStarted", "onEveryReaderAdded", "state", "write"),
                overrides = setOf("onInitialize", "onUpdate", "Composable"),
                types = setOf("com.example.integration.words.Chronicle", "com.example.integration.words.Record"),
            ),
        ),
        parentsIn(EveryKotlinWord.text),
    )

    @Test
    fun aManagerMayHaveAnyMemberTheGeneratedOnesDoNotDeclare() = listOf(
        "abstract class Score : Manager()",
        "abstract class Score(private val start: Float = 0f) : Manager() {\n    override fun onDispose() = Unit\n}",
        "abstract class Score : Manager() {\n    val state = 1\n    fun update(amount: Float) = Unit\n    fun onWaveFinished(wave: Int) = Unit\n    fun onCoinAdded() = Unit\n    fun onEveryFrame(deltaTimeInMilliseconds: Int) = Unit\n    private val _points = 1\n}",
        "interface Counter {\n    fun count()\n}\n\nabstract class Score : Manager(), Counter {\n    override fun count() = Unit\n}",
    ).forEach { assertEquals(listOf("Score"), namesIn(it), it) }

    @Test
    fun aClassTheGeneratedManagersCannotExtendIsNoParent() = listOf(
        "class Score : Manager()",
        "open class Score : Manager()",
        "interface Score",
        "internal abstract class Score : Manager()",
        "abstract class Score",
        "abstract class Score : Somewhere()",
        "abstract class Score(val start: Float) : Manager()",
        "abstract class Score : Manager(), KeyboardInputAware",
        "abstract class Score : Manager(), Dynamic",
        "abstract class Score : Manager() {\n    abstract fun count()\n}",
        "abstract class Score : Manager() {\n    abstract var place: SceneOffset\n}",
        "abstract class Score : Manager() {\n    final override fun onUpdate(deltaTimeInMilliseconds: Int) = Unit\n}",
        "abstract class Score : Manager() {\n    abstract override fun onInitialize(kubriko: Kubriko)\n}",
        "abstract class Score : Manager() {\n    fun onEveryFrame_(deltaTimeInMilliseconds: Int) = Unit\n}",
        "abstract class Score : Manager() {\n    fun onRemoved() = Unit\n}",
        "abstract class Score : Manager() {\n    fun onAdded(kubriko: Kubriko) = Unit\n}",
        "abstract class Score : Manager() {\n    fun onScoreReceived(amount: Float) = Unit\n}",
        "abstract class Score : Manager() {\n    fun count() = 1\n    abstract fun count(by: Int)\n}",
        "open class Points : Manager()\n\nabstract class Score : Points()",
        "abstract class Score : Manager() {\n    fun notifyCoinAdded() = Unit\n}",
        "abstract class Score : Manager() {\n    protected val stateManager by manager<StateManager>()\n}",
        "abstract class Score : Manager() {\n    val _points = 1\n}",
        "abstract class Score : Manager() {\n    fun getActorsAdded() = 1\n}",
    ).forEach { assertEquals(emptyList(), namesIn(it), it) }

    @Test
    fun aFunctionOfTheSameNameHidesNoOverride() {
        val text = "${HEADER}abstract class Score : Manager() {\n    fun onInitialize(force: Boolean) = Unit\n    override fun onInitialize(kubriko: Kubriko) = Unit\n}\n"
        assertEquals(setOf("onInitialize"), parentsIn(text).single().overrides)
    }

    private fun parentsIn(text: String) =
        KotlinClass.allIn(KotlinSource(text), EveryKotlinWord.PATH).associateBy { it.qualifiedName }.let { classes -> classes.values.mapNotNull { KotlinManagerClass.parentOf(it, classes) } }

    private fun namesIn(declaration: String) = parentsIn("$HEADER$declaration\n").map { it.qualifiedName.substringAfterLast('.') }

    private companion object {
        const val HEADER = "package game\n\nimport com.pandulapeter.kubriko.actor.traits.*\nimport com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware\nimport com.pandulapeter.kubriko.manager.Manager\n\n"
    }
}
