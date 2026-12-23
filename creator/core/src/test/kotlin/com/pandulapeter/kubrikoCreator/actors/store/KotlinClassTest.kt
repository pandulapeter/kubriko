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

import com.pandulapeter.kubrikoCreator.actors.EveryKotlinWord
import com.pandulapeter.kubrikoCreator.actors.KotlinParent
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.InputTrait
import kotlin.test.Test
import kotlin.test.assertEquals

class KotlinClassTest {

    @Test
    fun aParentHasWhatItsWholeLineDeclares() = assertEquals(
        listOf(
            KotlinParent(
                qualifiedName = "com.example.integration.words.Rider",
                path = EveryKotlinWord.PATH,
                memberNames = InputTrait.entries.flatMapTo(HashSet()) { it.functionNames },
                overrides = InputTrait.entries.flatMapTo(HashSet()) { it.functionNames } - setOf("onPointerPressed", "onPointerReleased") +
                    setOf("onPointerPressed(button)", "onPointerReleased(button)"),
                inputTraits = setOf("KeyboardInputAware", "PointerInputAware", "GamepadInputAware"),
            ),
            KotlinParent("com.example.integration.words.Creature", EveryKotlinWord.PATH, memberNames = setOf("ageInFrames", "grow", "rest", "onStruck")),
            KotlinParent(
                qualifiedName = EveryKotlinWord.PARENT,
                path = EveryKotlinWord.PATH,
                properties = listOf(PropertyDefinition.Number("score"), PropertyDefinition.Number("stamina")),
                memberNames = setOf("ageInFrames", "grow", "rest", "onStruck", "isWornOut", "onMet"),
                overrides = setOf("onAdded", "update"),
                types = setOf(EveryKotlinWord.PARENT, "com.example.integration.words.Creature"),
            ),
            KotlinParent(
                qualifiedName = "com.example.integration.words.Statue",
                path = EveryKotlinWord.PATH,
                memberNames = setOf("height", "body", "collisionMask", "actors", "draw"),
                overrides = setOf("update"),
                types = setOf("com.example.integration.words.Statue", "com.example.integration.words.Monument"),
                bodyParameter = "place",
                hasBody = true,
                isDrawn = true,
                hasCollisionMask = true,
                appearance = setOf("color", "opacity"),
            ),
        ),
        parentsIn(EveryKotlinWord.text),
    )

    @Test
    fun aClassTheGeneratedOnesCannotExtendIsNoParent() {
        assertEquals(listOf("Walker"), namesIn("abstract class Walker : Positionable"))
        assertEquals(listOf("Walker"), namesIn("open class Walker(\n    val pace: Float = 1f,\n) : Actor,\n    Disposable {\n    override fun dispose() = Unit\n}\n\nclass Other(val pace: Float)"))
        listOf(
            "class Walker : Actor",
            "internal abstract class Walker : Actor",
            "abstract class Walker",
            "abstract class Walker<T> : Actor",
            "abstract class Walker(val pace: Float) : Actor",
            "abstract class Walker private constructor() : Actor",
            "abstract class Walker : Somewhere()",
            "abstract class Walker : Dynamic",
            "abstract class Walker : KeyboardInputAware",
            "abstract class Walker : Positionable {\n    override val body = PointBody()\n}",
            "abstract class Walker : Actor {\n    abstract fun walk()\n}",
            "abstract class Walker : Actor {\n    abstract var place: SceneOffset\n}",
            "abstract class Walker : Actor {\n    protected abstract var pace: Float\n}",
            "abstract class Walker : Actor {\n    var velocity = 1f\n}",
            "abstract class Walker : Actor {\n    open fun onEveryFrame(deltaTimeInMilliseconds: Int) = Unit\n}",
            "abstract class Walker : Dynamic {\n    final override fun update(deltaTimeInMilliseconds: Int) = Unit\n}",
            "abstract class Walker(body: BoxBody, pace: Float) : Actor",
            "abstract class Walker(override val body: PointBody) : Positionable",
            "abstract class Walker : Positionable {\n    override val body: BoxBody = BoxBody()\n}",
            "abstract class Walker : Actor {\n    fun DrawScope.draw() = Unit\n}",
            "abstract class Walker : Visible, Batched {\n    override fun DrawScope.draw() = Unit\n}",
            "abstract class Walker : Collidable",
            "abstract class Walker : Visible {\n    fun draw(amount: Float) = Unit\n}",
            "abstract class Walker : Visible {\n    override val shouldClip = false\n}",
            "abstract class Walker(protected val body: BoxBody) : Actor",
            "abstract class Walker(vararg parts: BoxBody) : Actor",
            "abstract class Walker : Actor {\n    protected abstract val opacity: Float\n}",
            "abstract class Walker : Group",
            "abstract class Walker : Actor {\n    abstract val color: Float\n}",
            "interface Damageable {\n    fun damage(amount: Float)\n}\n\nabstract class Walker : Actor, Damageable",
            "open class Walker : Actor {\n    constructor(pace: Float) {\n        println(pace)\n    }\n}",
            "open class Walker : Actor {\n    fun isRemoved(): Boolean = false\n}",
            "open class Walker : Actor {\n    fun isVisible(): Boolean = false\n}",
            "open class Walker : Actor {\n    fun getVelocity(): Float = 1f\n}",
        ).forEach { assertEquals(emptyList(), namesIn(it), it) }
    }

    @Test
    fun aParentMayDoPartOfWhatTypesDo() {
        fun parent(declaration: String) = parentsIn("$HEADER$declaration\n").single().copy(memberNames = emptySet())
        val walker = KotlinParent("game.Walker", EveryKotlinWord.PATH)
        assertEquals(walker.copy(bodyParameter = "place"), parent("abstract class Walker(place: PointBody, pace: Float = 1f) : Actor"))
        assertEquals(walker.copy(isDrawn = true), parent("abstract class Walker : Visible {\n    override fun DrawScope.draw() = Unit\n}"))
        assertEquals(walker.copy(isDrawn = true), parent("abstract class Walker : Batched {\n    override val look = RectangleLook(Color.Red)\n}"))
        assertEquals(walker.copy(isDrawn = true), parent("abstract class Walker : Batched {\n    override val look = RectangleLook(Color.Red)\n    override fun DrawScope.draw() = Unit\n}"))
        assertEquals(walker, parent("abstract class Walker : Batched"))
        assertEquals(walker.copy(hasCollisionMask = true), parent("abstract class Walker : Collidable {\n    override val collisionMask = CircleCollisionMask()\n}"))
    }

    @Test
    fun aParentsPointerCallbacksAreKnownByTheOverloadTheyOverride() {
        fun overridesOf(members: String) = parentsIn(
            "package game\n\nimport androidx.compose.ui.geometry.Offset\nimport androidx.compose.ui.input.pointer.PointerId\n" +
                "import com.pandulapeter.kubriko.pointerInput.PointerButton\nimport com.pandulapeter.kubriko.pointerInput.PointerButtonSet\n" +
                "import com.pandulapeter.kubriko.pointerInput.PointerInputAware\n\nopen class Walker : PointerInputAware {\n$members}\n",
        ).single().overrides

        val legacy = "    override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset) = Unit\n"
        val withButton = "    override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) = Unit\n"
        assertEquals(setOf("onPointerPressed"), overridesOf(legacy))
        assertEquals(setOf("onPointerPressed(button)"), overridesOf(withButton))
        assertEquals(setOf("onPointerPressed", "onPointerPressed(button)"), overridesOf(legacy + withButton))
    }

    @Test
    fun aParametersTypeArgumentsAndItsDefaultValueKeepTheParametersApart() {
        val text = "package game\n\nimport com.pandulapeter.kubriko.actor.body.BoxBody\nimport com.pandulapeter.kubriko.actor.traits.Visible\n\n" +
            "abstract class Walker(val label: String = \"hp<10\", val limit: Boolean = 1<2, body: BoxBody) : Visible {\n" +
            "    abstract val tags: Map<String, Int>\n}\n"

        assertEquals(listOf(KotlinClass.Parameter("body", "BoxBody")), KotlinClass.allIn(KotlinSource(text), "Walker.kt").single().needs)
    }

    @Test
    fun aFunctionMayShareItsNameWithAGeneratedProperty() =
        assertEquals(listOf("Walker"), namesIn("open class Walker : Actor {\n    fun isTouchingGround() = true\n    fun color() = 1\n    fun findManager() = 1\n}"))

    @Test
    fun theInterfaceExtendingAnotherSaysWhatItDoes() =
        assertEquals(listOf("Walker"), namesIn("interface Mortal {\n    fun die()\n}\n\ninterface Damageable : Mortal {\n    override fun die() = Unit\n}\n\nopen class Walker : Actor, Mortal, Damageable"))

    @Test
    fun whatItsInterfacesDeclareIsItsOwnToo() {
        val text = "package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\ninterface Damageable : Actor {\n    var hp: Float\n    fun damage(amount: Float)\n    fun heal() = Unit\n}\n\n" +
            "abstract class Walker : Damageable {\n    var age = 0\n        private set\n\n    override fun damage(amount: Float) = Unit\n    fun getScore() = 1f\n}\n"
        val walker = parentsIn(text).single()
        assertEquals(listOf<PropertyDefinition>(PropertyDefinition.Number("hp")), walker.properties)
        assertEquals(setOf("age", "damage", "heal", "getScore", "score", "isScore"), walker.memberNames)
    }

    @Test
    fun onlyWhatAClassDeclaresItselfIsItsMember() = assertEquals(
        setOf("pace", "walk", "label"),
        parentsIn("package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\nopen class Walker(val pace: Float = 1f) : Actor {\n    fun walk(speed: Float) {\n        val local = speed\n    }\n\n    private val hidden = 1\n    val label get() = \"val text\"\n}\n").single().memberNames,
    )

    @Test
    fun aParentLeavesTheFieldsManagersAreLookedUpInFree() {
        fun parents(member: String) = parentsIn("package game\n\nimport com.pandulapeter.kubriko.actor.Actor\n\nopen class Walker : Actor {\n    $member\n}\n").size
        assertEquals(listOf(0, 1, 1), listOf("protected val _weatherManager = 1", "private val _weatherManager = 1", "protected val _weather = 1").map(::parents))
    }

    private fun parentsIn(text: String) = KotlinClass.allIn(KotlinSource(text), EveryKotlinWord.PATH).associateBy { it.qualifiedName }.let { classes -> classes.values.mapNotNull { it.parentIn(classes) } }

    private fun namesIn(declaration: String) =
        parentsIn("$HEADER$declaration\n").map { it.qualifiedName.substringAfterLast('.') }

    private companion object {
        const val HEADER = "package game\n\nimport com.pandulapeter.kubriko.actor.Actor\nimport com.pandulapeter.kubriko.actor.body.*\nimport com.pandulapeter.kubriko.actor.traits.*\nimport com.pandulapeter.kubriko.collision.Collidable\n\n"
    }
}
