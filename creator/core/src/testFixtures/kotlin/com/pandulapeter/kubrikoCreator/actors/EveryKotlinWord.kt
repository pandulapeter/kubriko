/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * A Kotlin file of a game whose package is `com.example.integration`, with functions and properties of every shape Blocks can call, and
 * calls of each.
 */
object EveryKotlinWord {
    const val PATH = "src/commonMain/kotlin/com/example/integration/words/Words.kt"
    private const val PACKAGE = "com.example.integration.words"

    /**
     * A class of the file that Actor types can have as their parent.
     */
    const val PARENT = "$PACKAGE.Walker"

    /**
     * Another one, which keeps its body, draws itself, and has its own collision mask.
     */
    private const val DRAWING_PARENT = "$PACKAGE.Statue"

    val text = """
        package $PACKAGE

        import androidx.compose.foundation.layout.WindowInsets
        import androidx.compose.runtime.Composable
        import androidx.compose.ui.geometry.Offset
        import androidx.compose.ui.graphics.Color
        import androidx.compose.ui.graphics.drawscope.DrawScope
        import androidx.compose.ui.input.key.Key
        import androidx.compose.ui.input.pointer.PointerId
        import com.example.integration.generated.EveryBlock
        import com.example.integration.generated.EveryGrandchild
        import com.example.integration.generated.EveryParentBase
        import com.pandulapeter.kubriko.Kubriko
        import com.pandulapeter.kubriko.actor.Actor
        import com.pandulapeter.kubriko.actor.body.BoxBody
        import com.pandulapeter.kubriko.actor.traits.Dynamic
        import com.pandulapeter.kubriko.actor.traits.Group
        import com.pandulapeter.kubriko.actor.traits.Positionable
        import com.pandulapeter.kubriko.actor.traits.Visible
        import com.pandulapeter.kubriko.collision.Collidable
        import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
        import com.pandulapeter.kubriko.creator.BlockSentence
        import com.pandulapeter.kubriko.creator.EventSentence
        import com.pandulapeter.kubriko.gamepadInput.GamepadButton
        import com.pandulapeter.kubriko.gamepadInput.GamepadInputAware
        import com.pandulapeter.kubriko.gamepadInput.GamepadState
        import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware
        import com.pandulapeter.kubriko.manager.Manager
        import com.pandulapeter.kubriko.pointerInput.PointerButton
        import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
        import com.pandulapeter.kubriko.pointerInput.PointerInputAware
        import com.pandulapeter.kubriko.types.SceneOffset
        import com.pandulapeter.kubriko.types.SceneUnit
        import kotlinx.collections.immutable.ImmutableSet
        import kotlinx.collections.immutable.PersistentMap

        @BlockSentence("Walk {distance} at {speed}", category = "Motion", icon = "moveTowards", description = "Walks on.")
        fun Positionable.walk(distance: SceneUnit, speed: Float = 2f, steps: Int = 1, onDone: () -> Unit = {}) {
            repeat(steps) { body.position += com.pandulapeter.kubriko.types.SceneOffset(distance * speed, distance) }
            onDone()
        }

        @BlockSentence("Paint it {tint} with {key} for {reason}, loudly: {isLoud}")
        fun paint(tint: Color, key: Key, reason: String, isLoud: Boolean = true) = println("${'$'}tint ${'$'}key ${'$'}reason ${'$'}isLoud")

        @BlockSentence("the size of the crowd")
        fun crowdSize(): Float = 3f

        @BlockSentence("the name of the town")
        fun townName(): String = "Village"

        @BlockSentence("it is night")
        fun isNight(): Boolean = false

        @BlockSentence("Say hello")
        fun Manager.greet() = println(this)

        @BlockSentence("Boast")
        fun EveryBlock.boast() = println(this)

        @BlockSentence("Scold")
        fun EveryParentBase.scold() = println(this)

        enum class Gait(val speed: Float) { WALK(1f), RUN(2f) }

        @BlockSentence("Move on at a {gait}, then a {next}")
        fun moveOn(gait: Gait, next: Gait = Gait.RUN, last: Gait? = null) = println("${'$'}gait ${'$'}next ${'$'}last")

        @BlockSentence("the wind")
        const val WIND: Float = 4f

        @BlockSentence("it is high up")
        val Positionable.isHighUp: Boolean get() = body.position.y < SceneUnit.Zero

        @BlockSentence("Follow {leader}")
        fun Positionable.follow(leader: Positionable, closely: EveryBlock? = null) = println("${'$'}this ${'$'}leader ${'$'}closely")

        @BlockSentence("Look at {place}")
        fun lookAt(place: SceneOffset, from: SceneOffset = SceneOffset.Zero) = println("${'$'}place ${'$'}from")

        @BlockSentence("Adopt {who}")
        fun adopt(who: EveryGrandchild, from: EveryParentBase) = println("${'$'}who ${'$'}from")

        @BlockSentence("the distance from {first} to {second}")
        fun distanceBetween(first: Positionable, second: EveryParentBase): Float = (second.body.position.x - first.body.position.x).raw

        @BlockSentence("{who} is tired")
        fun isTired(who: EveryBlock): Boolean = who.isRemoved

        @BlockSentence("it sees a way out", isExpensive = true)
        fun seesWayOut(): Boolean = true

        class Weather : Manager() {
            @BlockSentence("the rain")
            var rain: Float = 0f
                private set

            @BlockSentence("it is raining")
            fun isRaining(): Boolean = rain > 0f

            @BlockSentence("Make it rain {amount} on {who}")
            fun pour(amount: Float, who: Positionable? = null) {
                rain = amount
                println(who)
            }

            @BlockSentence("Wait for the rain to stop", step = "isStillRaining")
            fun waitForDryWeather() = Unit

            fun isStillRaining(deltaTimeInMilliseconds: Int): Boolean = rain > 0f && deltaTimeInMilliseconds >= 0
        }

        @BlockSentence("Keep watching {who}", step = "watching")
        fun watch(who: EveryBlock) = println(who)

        fun watching(deltaTimeInMilliseconds: Int): Boolean = deltaTimeInMilliseconds < 0

        abstract class Record : Manager() {
            private val weather by manager<Weather>()
            abstract var pages: Float
            val state = "open"

            @BlockSentence("Write down {what}")
            protected fun write(what: String) = println("${'$'}what ${'$'}{weather.rain}")
        }

        abstract class Chronicle : Record() {
            abstract val ink: Color

            @BlockSentence("it is full")
            fun isFull(): Boolean = pages > 9f

            @EventSentence("When {who} finishes page {page}")
            protected open fun onPageFinished(who: Positionable, page: Int) {
                println("${'$'}who ${'$'}page ${'$'}ink ${'$'}state")
            }

            override fun onInitialize(kubriko: Kubriko) = write("${'$'}kubriko")

            fun onGameStarted(kubriko: Kubriko) = println(kubriko)

            fun onEveryReaderAdded() = Unit

            override fun onUpdate(deltaTimeInMilliseconds: Int) {
                pages += 1f
            }

            @Composable
            override fun Composable(windowInsets: WindowInsets) = println(windowInsets)
        }

        abstract class Rider : KeyboardInputAware, PointerInputAware, GamepadInputAware {
            override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) = println(activeKeys)

            override fun onKeyPressed(key: Key) = println(key)

            override fun onKeyReleased(key: Key) = println(key)

            override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) = println(pointers)

            override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) = println(button)

            override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) = println(button)

            override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) = println(screenOffset)

            override fun onPointerDrag(screenOffset: Offset) = println(screenOffset)

            override fun onPointerZoom(position: Offset, factor: Float) = println(factor)

            override fun onPointerEnteringTheViewport() = println("in")

            override fun onPointerLeavingTheViewport() = println("out")

            override fun handleGamepadState(gamepad: GamepadState) = println(gamepad)

            override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) = println(button)

            override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) = println(button)

            override fun onGamepadConnected(gamepad: GamepadState) = println(gamepad)

            override fun onGamepadDisconnected(gamepad: GamepadState) = println(gamepad)
        }

        abstract class Creature(private val pace: Int = 1) : Positionable {
            private var age = 0

            fun ageInFrames() = age

            @BlockSentence("Rest for {duration}")
            protected open fun rest(duration: Float, isDeep: Boolean = false) = println("${'$'}duration ${'$'}isDeep")

            @EventSentence("When it is struck by {attacker} with a power of {power}", description = "Something hit it.")
            protected open fun onStruck(attacker: Positionable, power: Int, reach: SceneUnit, gait: Gait, shade: Color, hotkey: Key, isFatal: Boolean, cause: String) {
                println("${'$'}attacker ${'$'}power ${'$'}reach ${'$'}gait ${'$'}shade ${'$'}hotkey ${'$'}isFatal ${'$'}cause")
            }

            protected fun grow() {
                age += pace
            }
        }

        abstract class Walker : Creature(pace = 2), Dynamic {
            abstract var score: Float
            abstract val stamina: Float

            @BlockSentence("it is worn out")
            val isWornOut: Boolean get() = stamina < 1f

            @EventSentence("When it meets {who}")
            open fun onMet(who: EveryParentBase) = Unit

            override fun onAdded(kubriko: Kubriko) = println("${'$'}kubriko ${'$'}stamina")

            override fun update(deltaTimeInMilliseconds: Int) {
                grow()
                score += stamina
                if (isWornOut) onStruck(this, 1, SceneUnit.Zero, Gait.WALK, Color.Red, Key.A, isFatal = false, cause = "Age")
            }
        }

        abstract class Monument(protected val height: Float, override val body: BoxBody) : Visible

        abstract class Statue(place: BoxBody) : Monument(height = 2f, body = place), Collidable, Dynamic, Group {
            abstract val color: Color
            abstract val opacity: Float
            override val collisionMask = CircleCollisionMask(initialPosition = place.position)
            override val actors = emptyList<Actor>()

            override fun update(deltaTimeInMilliseconds: Int) {
                collisionMask.position = body.position
            }

            override fun DrawScope.draw() = drawRect(color.copy(alpha = opacity), size = body.size.raw / height)
        }
    """.trimIndent() + "\n"

    /**
     * Calls of the functions taking an Actor, or a place that may be one, which the Event or section they are in may not have.
     */
    val actorBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.CallBlock("$PACKAGE.follow"),
            BlockDefinition.CallBlock("$PACKAGE.follow", arguments = listOf(BlockArgument.Actor("leader", ActorValue.THIS))),
            BlockDefinition.CallBlock("$PACKAGE.adopt"),
            BlockDefinition.Repeat(NumberValue.Result("$PACKAGE.distanceBetween", arguments = listOf(BlockArgument.Actor("second", ActorValue.OTHER)))),
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.isTired", isOn = false)),
            BlockDefinition.End,
            BlockDefinition.CallBlock("$PACKAGE.lookAt"),
            BlockDefinition.CallBlock("$PACKAGE.lookAt", arguments = listOf(BlockArgument.Place("place", PlaceValue.Point(NumberValue.Edge(SceneEdge.LEFT), NumberValue.Property("score"))))),
            BlockDefinition.CallBlock("$PACKAGE.lookAt", arguments = listOf(BlockArgument.Place("place", PlaceValue.Start), BlockArgument.Place("from", PlaceValue.Other))),
            BlockDefinition.CallBlock("$PACKAGE.lookAt", arguments = listOf(BlockArgument.Place("place", PlaceValue.Nearest("EveryParent")), BlockArgument.Place("from", PlaceValue.Nearest()))),
            BlockDefinition.CallBlock("$PACKAGE.lookAt", arguments = listOf(BlockArgument.Place("place", PlaceValue.Marker(TextValue.Fixed("exit"))), BlockArgument.Place("from", PlaceValue.Marker()))),
        )

    /**
     * Events for the functions of [PARENT], one of which reaches the Actor it was given, and one for a function it doesn't have.
     */
    val events: List<EventDefinition> = listOf(
        EventDefinition(
            EventType.CUSTOM_EVENT,
            customEvent = "$PACKAGE.Creature.onStruck",
            blocks = listOf(
                BlockDefinition.ChangeNumber("power", by = NumberValue.Property("reach")),
                BlockDefinition.Log("{power} {gait} {isFatal} {cause}"),
                BlockDefinition.SetColor(listOf(ColorValue.Property("shade"))),
                BlockDefinition.Stop(onOther = true),
            ),
        ),
        EventDefinition(EventType.CUSTOM_EVENT, customEvent = "$PACKAGE.Walker.onMet", blocks = listOf(BlockDefinition.SetNumber("score", NumberValue.Property("score", manager = "EveryParent")), BlockDefinition.RemoveOther)),
        EventDefinition(EventType.CUSTOM_EVENT, customEvent = "$PACKAGE.Walker.onMissing", blocks = listOf(BlockDefinition.Log("Never"))),
    )

    /**
     * Another one, in a type inheriting the parent, which runs its own parent's Event too.
     */
    val inheritingEvent: EventDefinition = EventDefinition(EventType.CUSTOM_EVENT, customEvent = "$PACKAGE.Walker.onMet", blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.BounceOffOther))

    /**
     * Conditions checked only every so often, or watched for becoming true, where they are in an Event running every frame.
     */
    private val checkedRarely: List<BlockDefinition> = listOf(
        BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.seesWayOut")),
        BlockDefinition.If(ConditionDefinition.Chance(), checkedEvery = NumberValue.Random(1f, 2f)),
        BlockDefinition.Else,
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.If(ConditionDefinition.Paused(), whenBecomesTrue = true),
        BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.seesWayOut"), whenBecomesTrue = true),
        BlockDefinition.Else,
        BlockDefinition.End,
        BlockDefinition.End,
    )

    /**
     * Types whose parent does what types otherwise do, one of them with a child: the sprite and the mask they ask for are the parent's to have.
     */
    val drawnByParent: List<ActorTypeDefinition> = listOf(
        ActorTypeDefinition(
            name = "EveryStatue",
            parent = DRAWING_PARENT,
            sprite = "drawable/every-block.png",
            events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "EveryIdol", blocks = listOf(BlockDefinition.SetOpacity(NumberValue.Fixed(50f)), BlockDefinition.RemoveOther))),
        ),
        ActorTypeDefinition(name = "EveryIdol", parent = DRAWING_PARENT, sprite = "drawable/every-block.png", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = checkedRarely))),
        ActorTypeDefinition(
            name = "EveryRelic",
            parent = "EveryIdol",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.SetColor(listOf(ColorValue.Fixed(0xFF112233)))) + checkedRarely)),
        ),
    )

    /**
     * Types whose parent hears input: one hearing a key itself, and one with a child.
     */
    val hearingInput: List<ActorTypeDefinition> = listOf(
        ActorTypeDefinition("EveryJockey", parent = "$PACKAGE.Rider", events = listOf(EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.ENTER, blocks = listOf(BlockDefinition.RemoveSelf)))),
        ActorTypeDefinition("EveryKnight", parent = "$PACKAGE.Rider", events = listOf(EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.ENTER, blocks = listOf(BlockDefinition.RemoveSelf)))),
        ActorTypeDefinition("EverySquire", parent = "EveryKnight"),
        ActorTypeDefinition("EveryCoach", parent = "$PACKAGE.Rider"),
    )

    /**
     * A Manager type extending a hand-written Manager, and types reaching it from everywhere the Scene editor, which doesn't have
     * it, runs their code.
     */
    val managersWithParent: List<BlockTypeDefinition> = listOf(
        ManagerTypeDefinition(
            name = "EveryChronicle",
            parent = "$PACKAGE.Chronicle",
            properties = listOf(PropertyDefinition.Number("pages"), PropertyDefinition.Color("ink"), PropertyDefinition.Text("title")),
            events = listOf(
                EventDefinition(
                    EventType.CUSTOM_EVENT,
                    customEvent = "$PACKAGE.Chronicle.onPageFinished",
                    blocks = listOf(BlockDefinition.ChangeNumber("pages", by = NumberValue.Property("page")), BlockDefinition.RemoveOther),
                ),
                EventDefinition(EventType.CUSTOM_EVENT, customEvent = "LevelUp", blocks = listOf(BlockDefinition.SetNumber("pages", NumberValue.Property("newLevel")))),
                EventDefinition(EventType.ACTOR_ADDED, otherActorType = "EveryReader", blocks = listOf(BlockDefinition.CallBlock("$PACKAGE.Record.write"))),
                EventDefinition(EventType.ACTOR_REMOVED, otherActorType = "EveryReader", blocks = listOf(BlockDefinition.Log("{pages}"))),
                EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.ENTER, blocks = listOf(BlockDefinition.ChangeNumber("pages"))),
                EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.Chronicle.isFull")), BlockDefinition.End)),
            ),
            texts = listOf(ScreenTextDefinition("{pages}")),
        ),
        ManagerTypeDefinition(
            name = "EveryLibrary",
            properties = listOf(PropertyDefinition.Number("books")),
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(BlockDefinition.SetNumber("books", NumberValue.Property("pages", manager = "EveryChronicle")), BlockDefinition.If(ConditionDefinition.Chance(), checkedEvery = NumberValue.Property("books")), BlockDefinition.End) + checkedRarely,
                ),
            ),
            texts = listOf(ScreenTextDefinition("{EveryChronicle.pages}")),
        ),
        ActorTypeDefinition(
            name = "EveryReader",
            events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("pages", by = NumberValue.Fixed(1f), manager = "EveryChronicle")))),
        ),
    )

    /**
     * Calls of the functions that take time, which only a routine, or a custom Block that takes time, can wait for.
     */
    val timeBlocks: List<BlockDefinition> = listOf(
        BlockDefinition.CallBlock("$PACKAGE.watch", arguments = listOf(BlockArgument.Actor("who", ActorValue.THIS))),
        BlockDefinition.CallBlock("$PACKAGE.Weather.waitForDryWeather"),
    )

    /**
     * Calls of the members of a Manager, which every type can make.
     */
    val managerBlocks: List<BlockDefinition> = listOf(
        BlockDefinition.CallBlock("$PACKAGE.Weather.pour", arguments = listOf(BlockArgument.Number("amount", NumberValue.Result("$PACKAGE.Weather.rain")))),
        BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.Weather.isRaining")),
        BlockDefinition.End,
    )

    val blocks: List<BlockDefinition> = listOf(
        BlockDefinition.CallBlock("$PACKAGE.walk", arguments = listOf(BlockArgument.Number("distance", NumberValue.Property("score")), BlockArgument.Number("steps", NumberValue.Fixed(2f)))),
        BlockDefinition.CallBlock("$PACKAGE.paint"),
        BlockDefinition.CallBlock("$PACKAGE.greet"),
        BlockDefinition.CallBlock("$PACKAGE.boast"),
        BlockDefinition.CallBlock("$PACKAGE.scold"),
        BlockDefinition.SetNumber("score", NumberValue.Result("$PACKAGE.crowdSize")),
        BlockDefinition.SetText("title", TextValue.Result("$PACKAGE.townName")),
        BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.isNight")),
        BlockDefinition.End,
        BlockDefinition.CallBlock("$PACKAGE.moveOn"),
        BlockDefinition.CallBlock("$PACKAGE.moveOn", arguments = listOf(BlockArgument.Text("gait", TextValue.Fixed("RUN")), BlockArgument.Text("next", TextValue.Fixed("WALK")))),
        BlockDefinition.SetNumber("score", NumberValue.Result("$PACKAGE.WIND")),
        BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.isHighUp")),
        BlockDefinition.End,
        BlockDefinition.CallBlock("$PACKAGE.Creature.rest", arguments = listOf(BlockArgument.Number("duration", NumberValue.Property("score")))),
        BlockDefinition.If(ConditionDefinition.Result("$PACKAGE.Walker.isWornOut")),
        BlockDefinition.End,
    ) + managerBlocks + actorBlocks
}
