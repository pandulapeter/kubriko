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

import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet

/**
 * Block-built types that together use every Event, Block, and condition, with odd values (quotes, dollar signs, missing
 * names) wherever a field takes text: the project the integration test compiles and the generated code golden files pin.
 */
public object EveryBlockTypes {

    /**
     * The font file a text of the Manager types is drawn in, which every project using these types needs for it to look
     * as meant (the game still builds and draws the text without it).
     */
    const val FONT_FILE = "font/every-block.ttf"

    /**
     * The hand-written Composable the Hud shows, which every project using these types needs, in a game whose package is
     * `com.example.integration`, as the integration test makes it.
     */
    const val COMPOSABLE = "com.example.integration.ui.HudUi"

    /**
     * The color Property every type has.
     */
    val colorProperty: PropertyDefinition = PropertyDefinition.Color("tint", 0x803366CC)

    /**
     * The Actor type reference Property every type has.
     */
    val actorTypeProperty: PropertyDefinition = PropertyDefinition.ActorType("enemyType", "EveryParent")

    /**
     * The sound and music Properties every type has.
     */
    val audioProperties: List<PropertyDefinition> = listOf(PropertyDefinition.Sound("hitSound", "files/sounds/hit.wav"), PropertyDefinition.Music("theme"))

    private val properties = listOf(
        PropertyDefinition.Number("score", 2.5f),
        PropertyDefinition.Text("title", "Say \"\$hi\" \\ to\neveryone"),
        PropertyDefinition.Toggle("isShielded", true),
        colorProperty,
        actorTypeProperty,
    ) + audioProperties

    val everyBlock = listOf(
        BlockDefinition.SetVelocity(x = NumberValue.Fixed(1.5f), y = NumberValue.Fixed(-2f)),
        BlockDefinition.AddToVelocity(x = NumberValue.Fixed(1e-4f), y = NumberValue.Fixed(3f)),
        BlockDefinition.Stop(),
        BlockDefinition.JumpTo(x = NumberValue.Fixed(-10f), y = NumberValue.Fixed(10f)),
        BlockDefinition.BounceOffEdge,
        BlockDefinition.RemoveSelf,
        BlockDefinition.BounceOffOther,
        BlockDefinition.RemoveOther,
        BlockDefinition.Log(message = "Say \"\$hi\" \\ to\neveryone"),
        NoteBlock("Greet the player\n\nby /* name */ \\u000A"),
        NoteBlock(),
        TimeBlock.Wait(),
        TimeBlock.Wait(NumberValue.Property("score")),
        TimeBlock.WaitUntil(ConditionDefinition.Toggle("isShielded")),
        MovingBlock.WalkTo(PlaceValue.Point(NumberValue.Random(-50f, 50f), NumberValue.Property("score")), speed = NumberValue.Property("score")),
        MovingBlock.WalkTo(PlaceValue.Start),
        MovingBlock.WalkTo(PlaceValue.Nearest("EveryParent"), speed = NumberValue.Fixed(80f)),
        TimeBlock.WaitUntil(ConditionDefinition.LostActor(isLost = false)),
        TimeBlock.WaitUntil(ConditionDefinition.SavedGame(isThere = false)),
        MovingBlock.WalkTo(PlaceValue.Other),
        MovingBlock.WalkTo(PlaceValue.Nearest()),
        MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Fixed("exit"))),
        MovingBlock.WalkTo(PlaceValue.Marker()),
        MovingBlock.Follow(PlaceValue.Nearest("EveryParent"), distance = NumberValue.Property("score")),
        MovingBlock.KeepAway(PlaceValue.Other, speed = NumberValue.Fixed(300f)),
        MovingBlock.Wander(PlaceValue.Nearest("EveryParent"), pauseSeconds = NumberValue.Property("score")),
        MovingBlock.TurnTowards(PlaceValue.Nearest("EveryParent"), speed = NumberValue.Property("score")),
        MovingBlock.SlowToStop(NumberValue.Property("score")),
        MovingBlock.Patrol(listOf(PlaceValue.Point(NumberValue.Random(-50f, 50f)), PlaceValue.Nearest("EveryParent"), PlaceValue.Nearest(), PlaceValue.Start, PlaceValue.Marker(TextValue.Property("title")))),
        BlockDefinition.Kotlin(code = "val speed = velocity.x\nif (speed > 0f.sceneUnit) velocity = SceneOffset.Zero"),
        BlockDefinition.SetNumber(property = "score", value = NumberValue.Fixed(-1f)),
        BlockDefinition.ChangeNumber(property = "score", by = NumberValue.Fixed(0.5f)),
        BlockDefinition.SetText(property = "title", value = TextValue.Fixed("Game \"over\"")),
        BlockDefinition.SetToggle(property = "isShielded", value = ToggleValue.Fixed(false)),
        BlockDefinition.SetNumber(),
        BlockDefinition.ChangeNumber(property = "missing"),
        BlockDefinition.Log(message = "{title}: {score} ({isShielded}) {missing}"),
        BlockDefinition.Kotlin(code = "import kotlin.math.sin\n\nif (isShielded) score += 1f + sin(0f)"),
        BlockDefinition.AddActor(ActorTypeValue.Fixed("EveryBlock"), x = NumberValue.Fixed(10f), y = NumberValue.Fixed(-5f)),
        BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), isRelative = false),
        BlockDefinition.AddActor(ActorTypeValue.Fixed("Missing")),
        BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Ball"), speed = NumberValue.Fixed(120f)),
        BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("EveryBlock")),
        BlockDefinition.MoveTowardsNearest(),
        BlockDefinition.StartTimer(timer = "timer1", seconds = NumberValue.Fixed(0.25f)),
        BlockDefinition.StartTimer(timer = "spawnEnemy", seconds = NumberValue.Fixed(2f), isRepeating = true),
        BlockDefinition.StopTimer(timer = "timer2"),
        BlockDefinition.StartTimer(timer = "Not a name"),
        RoutineBlock.StartRoutine("patrol"),
        RoutineBlock.StartRoutine("idle", restarts = true),
        RoutineBlock.StopRoutine("patrol"),
        RoutineBlock.StopRoutine(),
        BlockDefinition.End,
        BlockDefinition.If(ConditionDefinition.Number("score", Comparison.LESS_OR_EQUAL, NumberValue.Fixed(3f))),
        BlockDefinition.Repeat(times = NumberValue.Fixed(2f)),
        TimeBlock.Wait(NumberValue.Random(0f, 0.1f)),
        BlockDefinition.If(ConditionDefinition.Text("title", TextValue.Fixed("Say \"\$hi\""), isEqual = false)),
        BlockDefinition.If(ConditionDefinition.Toggle("isShielded")),
        BlockDefinition.If(ConditionDefinition.KeyHeld(KeyChoice.SPACE, isHeld = false)),
        BlockDefinition.If(ConditionDefinition.Velocity(Axis.VERTICAL, Comparison.NOT_EQUAL, NumberValue.Fixed(-1.5f))),
        BlockDefinition.If(ConditionDefinition.Chance(NumberValue.Fixed(12.5f))),
        BlockDefinition.If(ConditionDefinition.Paused(isPaused = false)),
        BlockDefinition.If(ConditionDefinition.Number("missing")),
        BlockDefinition.Stop(),
        BlockDefinition.Else,
        BlockDefinition.Else,
        BlockDefinition.RemoveSelf,
        BlockDefinition.End,
        BlockDefinition.ChangeNumber(property = "score", by = NumberValue.Fixed(2f), manager = "EveryManager"),
        BlockDefinition.SetText(property = "title", value = TextValue.Fixed("Hi"), manager = "EveryManager"),
        BlockDefinition.SetToggle(property = "isShielded", manager = "EveryManager"),
        BlockDefinition.SetNumber(property = "score", manager = "Missing"),
        BlockDefinition.SetNumber(manager = "EveryManager"),
        BlockDefinition.If(ConditionDefinition.Number("score", Comparison.GREATER, NumberValue.Fixed(1f), manager = "EveryManager")),
        BlockDefinition.If(ConditionDefinition.Text("title", manager = "EveryManager")),
        BlockDefinition.If(ConditionDefinition.Toggle("isShielded", manager = "EveryManager")),
        BlockDefinition.Log(message = "{EveryManager.score} {EveryManager.title} {EveryManager.isShielded} {Missing.score} {EveryManager.missing}"),
        BlockDefinition.Kotlin(code = "actorManager.allActors.value.size"),
        BlockDefinition.GoToScene("main"),
        BlockDefinition.GoToScene("missing"),
        BlockDefinition.GoToScene(),
        BlockDefinition.RestartScene,
        BlockDefinition.PauseGame(PauseAction.PAUSE),
        BlockDefinition.PauseGame(PauseAction.RESUME),
        BlockDefinition.PauseGame(PauseAction.TOGGLE),
        SavingBlock.SaveGame,
        SavingBlock.LoadGame,
        SavingBlock.StartNewGame(),
        SavingBlock.StartNewGame(SceneValue.Fixed("main")),
        BlockDefinition.If(ConditionDefinition.SavedGame()),
        BlockDefinition.End,
        BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav")),
        BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/say \$hi.wav")),
        BlockDefinition.PlaySound(),
        BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/theme.mp3")),
        BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/win.mp3"), isLooping = false),
        BlockDefinition.PlayMusic(),
        BlockDefinition.StopMusic,
        BlockDefinition.SetFrame(frame = NumberValue.Fixed(2f)),
        BlockDefinition.SetAnimation(speed = NumberValue.Fixed(-0.5f), isLooping = false),
    ) + numberValueBlocks + edgeValueBlocks + directionBlocks + appearanceBlocks + animateBlocks + steeringBlocks + actorCountBlocks + colorPropertyBlocks + actorTypeValueBlocks + combinedConditionBlocks + textAndToggleValueBlocks + distanceBlocks + sensingBlocks + volumeBlocks + audioValueBlocks + cameraBlocks + sizeBlocks

    /**
     * Blocks taking random numbers and Properties' values.
     */
    val numberValueBlocks: List<BlockDefinition>
        get() = listOf(
        BlockDefinition.SetVelocity(x = NumberValue.Random(-50f, 50f), y = NumberValue.Random(3f, 1f, isWhole = true)),
        BlockDefinition.JumpTo(x = NumberValue.Property("score"), y = NumberValue.Property("score", manager = "EveryManager")),
        BlockDefinition.SetNumber(property = "score", value = NumberValue.Random(-1.5f, -1.5f)),
        BlockDefinition.ChangeNumber(property = "score", by = NumberValue.Property("missing")),
        BlockDefinition.StartTimer(timer = "spawnEnemy", seconds = NumberValue.Random(0.5f, 2f)),
        BlockDefinition.StartTimer(timer = "timer1", seconds = NumberValue.Property("score"), isRepeating = true),
        BlockDefinition.Repeat(times = NumberValue.Random(1.5f, 4f)),
        BlockDefinition.SetFrame(frame = NumberValue.Property("score", manager = "EveryManager")),
        BlockDefinition.End,
        BlockDefinition.If(ConditionDefinition.Number("score", Comparison.GREATER, NumberValue.Property("score", manager = "EveryManager"))),
        BlockDefinition.If(ConditionDefinition.Chance(NumberValue.Random(10f, 20f, isWhole = true))),
        BlockDefinition.If(ConditionDefinition.Velocity(Axis.HORIZONTAL, Comparison.LESS, NumberValue.Property(manager = "Missing"))),
        BlockDefinition.End,
        BlockDefinition.End,
        BlockDefinition.End,
        )

    /**
     * Blocks taking where the Scene's edges are.
     */
    val edgeValueBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.AddActor(ActorTypeValue.Fixed("EveryBlock"), x = NumberValue.Edge(SceneEdge.RIGHT, offset = 50f), y = NumberValue.BetweenEdges(SceneEdge.TOP, 10f, SceneEdge.BOTTOM, -10f), isRelative = false),
            BlockDefinition.JumpTo(x = NumberValue.Edge(SceneEdge.LEFT), y = NumberValue.Edge(SceneEdge.BOTTOM, offset = -2.5f)),
            BlockDefinition.ChangeNumber(property = "score", by = NumberValue.Edge(SceneEdge.TOP)),
            BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), x = NumberValue.BetweenEdges(SceneEdge.RIGHT, -5f, SceneEdge.LEFT, 5f), y = NumberValue.Edge(SceneEdge.TOP, 1f)),
            BlockDefinition.If(ConditionDefinition.Number("score", Comparison.LESS, NumberValue.BetweenEdges(SceneEdge.TOP, to = SceneEdge.BOTTOM))),
            BlockDefinition.End,
        )

    /**
     * If Blocks combining conditions, nested and empty.
     */
    val combinedConditionBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.If(ConditionDefinition.Combined(listOf(ConditionDefinition.Number("score"), ConditionDefinition.Toggle("isShielded", manager = "EveryManager")))),
            BlockDefinition.Stop(),
            BlockDefinition.End,
            BlockDefinition.If(
                ConditionDefinition.Combined(
                    listOf(
                        ConditionDefinition.Combined(listOf(ConditionDefinition.Chance(), ConditionDefinition.KeyHeld(), ConditionDefinition.ActorCount("EveryGrandchild")), isAll = true),
                        ConditionDefinition.Text("title"),
                    ),
                    isAll = false,
                ),
            ),
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.Combined(emptyList(), isAll = false)),
            BlockDefinition.End,
        )

    /**
     * A text shown while either of two conditions holds.
     */
    val combinedConditionText = ScreenTextDefinition(
        "Either",
        ScreenPosition.LEFT,
        shownWhen = ConditionDefinition.Combined(listOf(ConditionDefinition.Toggle("isShielded"), ConditionDefinition.Number("score", value = NumberValue.Property("score", manager = "EveryManager"))), isAll = false),
    )

    /**
     * Blocks adding and moving towards the Actor type an Actor type reference Property names.
     */
    val actorTypeValueBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.AddActor(ActorTypeValue.Property("enemyType"), x = NumberValue.Fixed(10f)),
            BlockDefinition.AddActor(ActorTypeValue.Property("enemyType", manager = "EveryManager")),
            BlockDefinition.AddActor(ActorTypeValue.Property("missing")),
            BlockDefinition.MoveTowardsNearest(ActorTypeValue.Property("enemyType"), speed = NumberValue.Property("score")),
            BlockDefinition.MoveTowardsNearest(ActorTypeValue.Property()),
        )

    /**
     * Blocks and conditions taking text and toggle Properties' values: their own and a
     * Manager type's, and one that doesn't exist.
     */
    val textAndToggleValueBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.SetText("title", TextValue.Property("title", manager = "EveryManager")),
            BlockDefinition.SetToggle("isShielded", ToggleValue.Property("isShielded", manager = "EveryManager")),
            BlockDefinition.SetText("title", TextValue.Property("missing")),
            BlockDefinition.If(ConditionDefinition.Text("title", TextValue.Property("title", manager = "EveryManager"))),
            BlockDefinition.If(ConditionDefinition.Toggle("isShielded", ToggleValue.Property("isShielded", manager = "EveryManager"))),
            BlockDefinition.End,
            BlockDefinition.End,
        )

    /**
     * The size and scale Blocks: with fixed values, random ones, and a Property's.
     */
    val sizeBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.SetSize(),
            BlockDefinition.SetSize(width = NumberValue.Random(20f, 40f), height = NumberValue.Property("score", manager = "EveryManager")),
            BlockDefinition.SetScale(),
            BlockDefinition.SetScale(scale = NumberValue.Property("score")),
            BlockDefinition.ChangeScale(),
            BlockDefinition.ChangeScale(by = NumberValue.Fixed(-0.25f)),
        )

    /**
     * The camera Blocks: with fixed values, random ones, and a Property's.
     */
    val cameraBlocks: List<BlockDefinition>
        get() = listOf(
            CameraBlock.FollowWithCamera,
            CameraBlock.MoveCamera(NumberValue.Fixed(120f), NumberValue.Property("score")),
            CameraBlock.ShakeCamera(),
            CameraBlock.ShakeCamera(strength = NumberValue.Random(4f, 12f), durationInMilliseconds = NumberValue.Fixed(500f)),
            CameraBlock.ZoomCamera(NumberValue.Fixed(150f)),
            CameraBlock.ZoomCamera(NumberValue.Property("score")),
        )

    /**
     * Audio Blocks playing what a sound or music Property holds: their own, a Manager
     * type's, and one that doesn't exist.
     */
    val audioValueBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.PlaySound(SoundValue.Property("hitSound"), volume = NumberValue.Fixed(80f)),
            BlockDefinition.PlayMusic(MusicValue.Property("theme", manager = "EveryManager"), isLooping = false),
            BlockDefinition.PlaySound(SoundValue.Property("missing")),
        )

    /**
     * Audio Blocks playing at a volume: fixed, random, and a Property's.
     */
    val volumeBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav"), volume = NumberValue.Fixed(50f)),
            BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/hit.wav"), volume = NumberValue.Random(20f, 80f)),
            BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/theme.mp3"), volume = NumberValue.Property("score")),
        )

    /**
     * Distance conditions: to a type by its name, to the one a Property names, and to none
     * chosen yet.
     */
    val distanceBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("EveryChild"), Comparison.LESS, NumberValue.Fixed(150f))),
            BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Property("enemyType"), Comparison.GREATER, NumberValue.Property("score"))),
            BlockDefinition.If(ConditionDefinition.Distance()),
            BlockDefinition.End,
            BlockDefinition.End,
            BlockDefinition.End,
        )

    /**
     * Numbers sensing the Actors around: the distance and direction to the nearest of a type (one with children too) and
     * to the other Actor, how many are near, inside a value and compared, and of a type that is missing or not chosen; and
     * seeing an Actor of a type, within an angle and past Actors of other types, the Actor's own among them.
     */
    val sensingBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.SetNumber("score", NumberValue.DistanceTo("EveryChild")),
            BlockDefinition.MoveInDirection(direction = NumberValue.DirectionTo("EveryParent")),
            BlockDefinition.SetNumber("score", NumberValue.ActorsWithin("EveryBlock", NumberValue.Property("score"))),
            BlockDefinition.If(ConditionDefinition.Compare(NumberValue.DistanceTo(), Comparison.LESS, NumberValue.DirectionTo())),
            BlockDefinition.Repeat(NumberValue.ActorsWithin("EveryGrandchild")),
            BlockDefinition.End,
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.Compare(NumberValue.ActorsWithin("Missing"), Comparison.GREATER, NumberValue.DistanceTo(""))),
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.CanSee("EveryChild", NumberValue.Property("score"), NumberValue.Fixed(90f), NumberValue.DirectionTo("EveryParent"), blockedBy = listOf("EveryParent", "EveryBlock", "Missing"))),
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.CanSee("EveryGrandchild")),
            BlockDefinition.End,
        )

    /**
     * A text shown while a toggle Property is as another one.
     */
    val textAndToggleValueText = ScreenTextDefinition("Alike", shownWhen = ConditionDefinition.Toggle("isShielded", ToggleValue.Property("isShielded", manager = "EveryManager")))

    /**
     * Blocks setting and reading color Properties.
     */
    val colorPropertyBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.SetColorProperty(),
            BlockDefinition.SetColorProperty("tint", ColorValue.Fixed(0xFF20C060)),
            BlockDefinition.SetColorProperty("tint", ColorValue.Property("tint", manager = "EveryManager")),
            BlockDefinition.SetColorProperty("tint", ColorValue.Property("missing"), manager = "EveryManager"),
            BlockDefinition.SetColor(colors = listOf(ColorValue.Property("tint"), ColorValue.Fixed(0xFF000000))),
            BlockDefinition.Animate(value = AnimatedValue.Color(from = ColorValue.Property("tint", manager = "EveryManager"), to = ColorValue.Property("tint"))),
        )

    /**
     * Blocks setting the color and the opacity.
     */
    val appearanceBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.SetColor(),
            BlockDefinition.SetColor(colors = listOf(0xFF20C060, 0xFFFFFFFF, 0xFF000000).map(ColorValue::Fixed)),
            BlockDefinition.SetOpacity(percent = NumberValue.Fixed(0f)),
            BlockDefinition.SetOpacity(percent = NumberValue.Random(20f, 80f)),
            BlockDefinition.ChangeOpacity(),
            BlockDefinition.ChangeOpacity(by = NumberValue.Property("score", manager = "EveryManager")),
        )

    /**
     * Move with keys Blocks, with every kind of keys.
     */
    val steeringBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.MoveWithKeys(),
            BlockDefinition.MoveWithKeys(keys = SteeringKeys.WASD, movesDiagonally = false, speed = NumberValue.Property("score")),
            BlockDefinition.MoveWithKeys(keys = SteeringKeys.ARROWS_AND_WASD, speed = NumberValue.Fixed(80f)),
        )

    /**
     * If Blocks counting the Actors of a type: one without children, a family's topmost type, one in the middle of it,
     * and types that don't exist.
     */
    val actorCountBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.If(ConditionDefinition.ActorCount("EveryBlock")),
            BlockDefinition.If(ConditionDefinition.ActorCount("EveryParent", Comparison.GREATER, NumberValue.Property("score"))),
            BlockDefinition.If(ConditionDefinition.ActorCount("EveryChild", Comparison.LESS_OR_EQUAL, NumberValue.Random(1f, 3f, isWhole = true))),
            BlockDefinition.If(ConditionDefinition.ActorCount("Missing", Comparison.NOT_EQUAL)),
            BlockDefinition.If(ConditionDefinition.ActorCount()),
            BlockDefinition.End,
            BlockDefinition.End,
            BlockDefinition.End,
            BlockDefinition.End,
            BlockDefinition.End,
        )

    /**
     * Animate Blocks, of every value and easing.
     */
    val animateBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.Animate(),
            BlockDefinition.Animate(
                value = AnimatedValue.Scale(from = NumberValue.Random(0.5f, 1f), to = NumberValue.Property("score")),
                seconds = NumberValue.Property("score", manager = "EveryManager"),
                easing = AnimationEasing.LINEAR,
                removesActor = true,
            ),
            BlockDefinition.Animate(value = AnimatedValue.Opacity(), seconds = NumberValue.Random(1f, 2f), easing = AnimationEasing.EASE_IN, removesActor = true),
            BlockDefinition.Animate(value = AnimatedValue.Color(from = ColorValue.Fixed(0xFF20C060), to = ColorValue.Fixed(0xFF000000)), seconds = NumberValue.Fixed(0f), easing = AnimationEasing.EASE_IN_OUT),
            BlockDefinition.Animate(value = AnimatedValue.Position(x = NumberValue.Fixed(40f), y = NumberValue.Edge(SceneEdge.TOP))),
            BlockDefinition.Animate(value = AnimatedValue.Position(x = NumberValue.Edge(SceneEdge.LEFT), y = NumberValue.Property("score"), isRelative = false), seconds = NumberValue.Fixed(2f)),
        )

    /**
     * Blocks moving in a direction.
     */
    val directionBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.MoveInDirection(direction = NumberValue.Fixed(-45f), speed = NumberValue.Fixed(120f)),
            BlockDefinition.MoveInDirection(direction = NumberValue.Random(0f, 360f), speed = NumberValue.Random(100f, 300f)),
            BlockDefinition.MoveInDirection(direction = NumberValue.Property("score"), speed = NumberValue.Property("score", manager = "EveryManager")),
        )

    /**
     * Kotlin Blocks are inserted verbatim, so the ones about the Actor's velocity are left out of Manager types.
     */
    val everyManagerBlock = everyBlock.filterNot { it is BlockDefinition.Kotlin && "velocity" in it.code }

    /**
     * The Blocks of the key released, key held, and removed from the Scene Events, besides the key held Event of Spacebar, which has every Block.
     */
    val moreEventBlocks: List<BlockDefinition>
        get() = listOf(BlockDefinition.Log("Again"), BlockDefinition.AddActor(ActorTypeValue.Fixed("EveryBlock"))) + callBlocks + resultBlocks + EveryKotlinWord.blocks

    /**
     * The custom Blocks that every type has (an Actor type's child replacing its parent's): one
     * taking a parameter of every kind, which its Blocks read, set, check, and show, and one taking nothing, with no
     * Blocks. Format version 28's reading: a sentence naming two of the parameters, a category of the project's own, and
     * an icon on the first, and one of the palette's categories on the second. The first leaves out the Blocks that take
     * time, which [takingTime] have, so it stays an ordinary function.
     */
    fun customBlocks(blocks: List<BlockDefinition>) = listOf(
        EventDefinition(
            type = EventType.CUSTOM_BLOCK,
            name = "explode",
            description = "Blows it up",
            sentence = "Blow it up by {strength}, saying {label}",
            category = "Combat",
            icon = CustomBlockIcon.SHAKE,
            parameters = listOf(
                PropertyDefinition.Number("strength", initialValue = 3f),
                PropertyDefinition.Text("label", initialValue = "Boom \"\$\""),
                PropertyDefinition.Toggle("isLoud", initialValue = true),
                PropertyDefinition.Color("flash", initialValue = 0xFFFF8000),
            ) + referenceParameters,
            blocks = blocks.filterNot { it is TimeBlock } + listOf(
                BlockDefinition.ChangeNumber("strength", by = NumberValue.Property("score")),
                BlockDefinition.SetText("label", TextValue.Property("title")),
                BlockDefinition.If(ConditionDefinition.Toggle("isLoud")),
                BlockDefinition.Log("{label}: {strength}"),
                BlockDefinition.End,
                BlockDefinition.SetColorProperty("tint", ColorValue.Property("flash")),
                BlockDefinition.Kotlin("if (strength > 10f) return"),
            ) + referenceParameterBlocks,
        ),
        EventDefinition(type = EventType.CUSTOM_BLOCK, name = "doNothing", category = "flow"),
        EventDefinition(type = EventType.CUSTOM_BLOCK, name = "removeIt", otherActorType = "EveryBlock", blocks = listOf(BlockDefinition.RemoveOther)),
    ) + resultCustomBlocks + takingTime

    /**
     * The custom Blocks that take time: one taking a parameter and having a local value its Blocks change across frames,
     * waiting, and calling the other, which waits until something holds.
     */
    val takingTime: List<EventDefinition>
        get() = listOf(
            EventDefinition(
                type = EventType.CUSTOM_BLOCK,
                name = "stroll",
                parameters = listOf(PropertyDefinition.Number("pace", initialValue = 1f)),
                locals = listOf(PropertyDefinition.Number("strides", initialValue = 1f)),
                blocks = listOf(
                    BlockDefinition.ChangeNumber("pace", by = NumberValue.Fixed(0.5f)),
                    BlockDefinition.ChangeNumber("strides", by = NumberValue.Property("pace")),
                    TimeBlock.Wait(NumberValue.Property("pace")),
                    BlockDefinition.CallBlock("amble"),
                    BlockDefinition.Log("{pace} {strides}"),
                ),
            ),
            EventDefinition(type = EventType.CUSTOM_BLOCK, name = "amble", blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Toggle("isShielded")), EveryKotlinWord.timeBlocks.last())),
        )

    /**
     * Parameters of the kinds that refer to something (an Actor type, a sound, and music) and those
     * (a Scene and a key), each starting as one.
     */
    val referenceParameters: List<PropertyDefinition> = listOf(
        PropertyDefinition.ActorType("spawned", initialValue = "EveryBlock"),
        PropertyDefinition.Sound("boomSound", initialValue = "files/sounds/hit.wav"),
        PropertyDefinition.Music("song"),
        PropertyDefinition.Scene("nextScene", initialValue = "main"),
        PropertyDefinition.Key("trigger", initialValue = KeyChoice.ENTER),
    )

    /**
     * Blocks of the custom Block reading those parameters.
     */
    val referenceParameterBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.AddActor(ActorTypeValue.Property("spawned")),
            BlockDefinition.PlaySound(SoundValue.Property("boomSound")),
            BlockDefinition.PlayMusic(MusicValue.Property("song")),
            BlockDefinition.If(ConditionDefinition.KeyHeld(KeyValue.Property("trigger"))),
            BlockDefinition.GoToScene(SceneValue.Property("nextScene")),
            BlockDefinition.End,
        )

    /**
     * What a call gives those parameters: a fixed one, and one of a Property of its kind.
     */
    val referenceArguments: List<BlockArgument>
        get() = listOf(
            BlockArgument.ActorType("spawned", ActorTypeValue.Fixed("EveryParent")),
            BlockArgument.Sound("boomSound", SoundValue.Fixed("files/sounds/hit.wav")),
            BlockArgument.Music("song", MusicValue.Property("theme")),
            BlockArgument.Scene("nextScene", SceneValue.Fixed("main")),
            BlockArgument.Key("trigger", KeyValue.Fixed(KeyChoice.A)),
        )

    /**
     * The custom Blocks that work out a result, of each kind: a number ended inside an if Block and
     * after it, a text, and a toggle, which also holds a Result Block of another kind.
     */
    val resultCustomBlocks: List<EventDefinition>
        get() = listOf(
            EventDefinition(
                type = EventType.CUSTOM_BLOCK,
                name = "measure",
                parameters = listOf(PropertyDefinition.Number("by", initialValue = 2f)),
                result = CustomBlockResult.NUMBER,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Toggle("isShielded")),
                    BlockDefinition.ResultNumber(NumberValue.Property("by")),
                    BlockDefinition.End,
                    BlockDefinition.ResultNumber(NumberValue.Property("score")),
                ),
            ),
            EventDefinition(type = EventType.CUSTOM_BLOCK, name = "label", result = CustomBlockResult.TEXT, blocks = listOf(BlockDefinition.ResultText(TextValue.Property("title")))),
            EventDefinition(
                type = EventType.CUSTOM_BLOCK,
                name = "ready",
                result = CustomBlockResult.TOGGLE,
                blocks = listOf(BlockDefinition.ResultNumber(NumberValue.Fixed(1f)), BlockDefinition.ResultToggle(ToggleValue.Property("isShielded"))),
            ),
        )

    /**
     * The local values, one of each kind, which a removed from the Scene Event has.
     */
    val localValues: List<PropertyDefinition> = listOf(
        PropertyDefinition.Number("count", initialValue = 2f),
        PropertyDefinition.Text("message", initialValue = "Bye \"\$you\""),
        PropertyDefinition.Toggle("isDone"),
    )

    /**
     * Blocks reading, changing, checking, and showing those local values, and Kotlin assigning one.
     */
    val localValueBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.ChangeNumber("count", NumberValue.Property("score")),
            BlockDefinition.SetText("message", TextValue.Property("title")),
            BlockDefinition.SetToggle("isDone", ToggleValue.Property("isShielded")),
            BlockDefinition.If(ConditionDefinition.Toggle("isDone")),
            BlockDefinition.Log("{message}: {count}"),
            BlockDefinition.End,
            BlockDefinition.SetNumber("score", NumberValue.Property("count")),
            BlockDefinition.Kotlin("count += 1f"),
        )

    /**
     * Values and conditions reading those results: one nested in another's argument, a Manager
     * type's, one of a custom Block without that result, one of a custom Block that doesn't exist, and a Result Block
     * outside a custom Block.
     */
    val resultBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.SetNumber(
                property = "score",
                value = NumberValue.Result("measure", arguments = listOf(BlockArgument.Number("by", NumberValue.Result("measure", manager = "EveryManager")))),
            ),
            BlockDefinition.SetText(property = "title", value = TextValue.Result("label")),
            BlockDefinition.If(ConditionDefinition.Result("ready")),
            BlockDefinition.Log("Ready"),
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.Result("ready", manager = "EveryManager", isOn = false)),
            BlockDefinition.End,
            BlockDefinition.SetNumber(property = "score", value = NumberValue.Result("label")),
            BlockDefinition.SetText(property = "title", value = TextValue.Result("missing")),
            BlockDefinition.ResultToggle(),
        )

    /**
     * Calls of the custom Blocks above: giving every parameter a value (of a Property, too), giving one nothing, one
     * naming a Manager type's (its own, in that Manager type), one of a custom Block that doesn't exist, one with none
     * chosen, and of one that takes time, where nothing waits for it, its own and a Manager type's.
     */
    val callBlocks: List<BlockDefinition>
        get() = listOf(
            BlockDefinition.CallBlock(
                block = "explode",
                arguments = listOf(
                    BlockArgument.Number("strength", NumberValue.Property("score")),
                    BlockArgument.Text("label", TextValue.Fixed("Hi")),
                    BlockArgument.Toggle("isLoud", ToggleValue.Property("isShielded")),
                    BlockArgument.Color("flash", ColorValue.Property("tint")),
                ) + referenceArguments,
            ),
            BlockDefinition.CallBlock(block = "doNothing"),
            BlockDefinition.CallBlock(block = "explode", manager = "EveryManager", arguments = listOf(BlockArgument.Number("strength", NumberValue.Random(1f, 2f)))),
            BlockDefinition.CallBlock(block = "missing"),
            BlockDefinition.CallBlock(),
            BlockDefinition.CallBlock(block = "stroll"),
            BlockDefinition.CallBlock(block = "stroll", manager = "EveryManager"),
        )

    /**
     * An Event of each type running [blocks], the routine of [routineState], which none is without one.
     */
    fun everyEvent(blocks: List<BlockDefinition>, routineState: String? = null) = EventType.entries.flatMap { type ->
        when (type) {
            EventType.KEY_PRESSED -> KeyChoice.all.mapIndexed { index, key ->
                // Every key, though only a few with every Block, to keep the project small to compile.
                EventDefinition(
                    type = type,
                    key = key,
                    blocks = if (index < 3) blocks else listOf(BlockDefinition.If(ConditionDefinition.KeyHeld(key)), BlockDefinition.Log("Held"), BlockDefinition.End),
                )
            }
            // Format version 17's: every Block while a key is held, and a few where they are released and as the Actor goes.
            EventType.KEY_HELD -> listOf(EventDefinition(type = type, key = KeyChoice.SPACE, blocks = blocks), EventDefinition(type = type, key = KeyChoice.A, blocks = moreEventBlocks))
            EventType.KEY_RELEASED -> listOf(KeyChoice.SPACE, KeyChoice.A).map { EventDefinition(type = type, key = it, blocks = moreEventBlocks) }
            EventType.REMOVED_FROM_SCENE -> listOf(EventDefinition(type = type, locals = localValues, blocks = moreEventBlocks + BlockDefinition.RemoveSelf + localValueBlocks))
            EventType.COLLISION -> listOf("EveryBlock", "Ball").map { EventDefinition(type = type, otherActorType = it, blocks = blocks + blocks) }
            EventType.TIMER_FINISHED -> listOf("timer1", "spawnEnemy", "timer1").map { EventDefinition(type = type, timer = it, blocks = blocks) }
            // A type without children, a family's topmost type, one inside it, and one that doesn't exist; and one with no Blocks.
            EventType.ACTOR_ADDED -> listOf("EveryBlock", "EveryParent", "EveryChild", "Missing").map { EventDefinition(type = type, otherActorType = it, blocks = blocks) } +
                EventDefinition(type = type, otherActorType = "EveryGrandchild")
            EventType.ACTOR_REMOVED -> listOf("EveryChild", "EveryBlock", "EveryChild").map { EventDefinition(type = type, otherActorType = it, blocks = blocks) }
            EventType.CUSTOM_BLOCK -> customBlocks(blocks)
            // Format version 35's are in customEventEvents, which the types that receive them add.
            EventType.CUSTOM_EVENT -> emptyList()
            // A storyline is a type of its own (EveryStorylineUse).
            EventType.BEAT -> emptyList()
            EventType.STATE_ROUTINE -> listOf(EventDefinition(type = type, state = routineState, locals = localValues, blocks = blocks + localValueBlocks))
            // One waiting for a custom Block, then running every Block, and one with none, whose fields its Start and Stop Blocks still reach.
            EventType.ROUTINE -> listOf(
                EventDefinition(type = type, routine = "patrol", blocks = listOf(BlockDefinition.CallBlock("stroll", arguments = listOf(BlockArgument.Number("pace", NumberValue.Fixed(2f))))) + EveryKotlinWord.timeBlocks + blocks),
                EventDefinition(type = type, routine = "idle"),
            )
            // Rules of what is offered, one reading its prompt and reach from Properties, and a few Blocks as the Actor that interacts comes and goes.
            EventType.OFFER_INTERACTION -> listOf(
                EventDefinition(
                    type = type,
                    blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), OfferInteraction(TextValue.Property("title"), NumberValue.Property("score")), BlockDefinition.End, OfferInteraction()),
                ),
            )
            EventType.IN_REACH, EventType.OUT_OF_REACH, EventType.INTERACTED_WITH -> listOf(EventDefinition(type = type, blocks = moreEventBlocks))
            else -> listOf(EventDefinition(type = type, blocks = blocks))
        }
    }

    /**
     * The project custom Blocks, by name: one that takes time, one taking a parameter, which its Blocks read, and one both call,
     * whose Kotlin uses what only the Actor types calling it have.
     */
    val projectBlocks: List<EventDefinition> = listOf(
        EventDefinition(
            type = EventType.CUSTOM_BLOCK,
            name = "catchBreath",
            parameters = listOf(PropertyDefinition.Number("breaths", initialValue = 3f)),
            blocks = listOf(BlockDefinition.Repeat(NumberValue.Property("breaths")), TimeBlock.Wait(), BlockDefinition.CallBlock("wobble"), BlockDefinition.End),
        ),
        EventDefinition(
            type = EventType.CUSTOM_BLOCK,
            name = "spin",
            description = "Spins it",
            parameters = listOf(PropertyDefinition.Number("turns", initialValue = 2f)),
            blocks = listOf(BlockDefinition.Log("{turns}"), BlockDefinition.CallBlock("wobble")),
        ),
        EventDefinition(
            type = EventType.CUSTOM_BLOCK,
            name = "wobble",
            blocks = listOf(BlockDefinition.Kotlin(code = "if (velocity.x > 0f.sceneUnit) velocity = SceneOffset.Zero")),
        ),
    )

    /**
     * The Events calling [projectBlocks]: those of a type with no family, and of a family's last
     * generation, whose parents don't call them.
     */
    val projectBlockCallEvents: Map<String, List<EventDefinition>> = mapOf(
        "EveryBlock" to listOf(
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.CallBlock("spin", arguments = listOf(BlockArgument.Number("turns", NumberValue.Property("score")))))),
            EventDefinition(EventType.ROUTINE, routine = "rest", blocks = listOf(BlockDefinition.CallBlock("catchBreath", arguments = listOf(BlockArgument.Number("breaths", NumberValue.Property("score")))))),
        ),
        "EveryGrandchild" to listOf(
            EventDefinition(EventType.REMOVED_FROM_SCENE, blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.CallBlock("wobble"))),
            EventDefinition(EventType.ROUTINE, routine = "rest", blocks = listOf(BlockDefinition.CallBlock("catchBreath"))),
        ),
    )

    /**
     * The custom Events: one with a sender and a parameter of every kind, one without, and one
     * nothing receives.
     */
    val customEvents: List<CustomEventDefinition> = listOf(
        CustomEventDefinition(
            name = "Hit",
            description = "Something hit something",
            parameters = listOf(
                PropertyDefinition.Number("damage", initialValue = 1f),
                PropertyDefinition.Text("label", "Ouch"),
                PropertyDefinition.Toggle("isCritical"),
                PropertyDefinition.Color("flash", 0xFFFF0000),
                PropertyDefinition.ActorType("hitType", "EveryBlock"),
                PropertyDefinition.Sound("hitNoise", "files/sounds/hit.wav"),
                PropertyDefinition.Music("song"),
                PropertyDefinition.Scene("level"),
                PropertyDefinition.Key("hotkey", KeyChoice.ENTER),
            ),
            hasSender = true,
        ),
        CustomEventDefinition(name = "LevelUp", parameters = listOf(PropertyDefinition.Number("newLevel"))),
        CustomEventDefinition(name = "Unheard"),
    )

    val cast: List<CastMemberDefinition> = EveryCastUse.cast
    val conversations: List<EventDefinition> = EveryConversationUse.conversations

    /**
     * The Events sending and receiving [customEvents], by the type they are in: sends to everyone (one
     * from an added Event, so queued), to the Actors of a type, to the other Actor, and to the Actor itself, ones that
     * name nothing or nothing that exists, and receiving Events in a type with no family, in a family's topmost type and
     * its last generation, and in a Manager type, one of them receiving what doesn't exist.
     */
    val customEventEvents: Map<String, List<EventDefinition>> = mapOf(
        "EveryBlock" to listOf(
            EventDefinition(
                EventType.ADDED_TO_SCENE,
                blocks = listOf(
                    BlockDefinition.SendEvent("Hit", arguments = listOf(BlockArgument.Number("damage", NumberValue.Property("score")), BlockArgument.Text("label", TextValue.Fixed("Hi")))),
                ),
            ),
            EventDefinition(
                EventType.CUSTOM_EVENT,
                customEvent = "Hit",
                blocks = listOf(
                    BlockDefinition.ChangeNumber("damage", by = NumberValue.Fixed(1f)),
                    BlockDefinition.Log("{damage} {label}"),
                    BlockDefinition.SendEvent("LevelUp", to = EventReceivers.THIS, arguments = listOf(BlockArgument.Number("newLevel", NumberValue.Property("damage")))),
                    BlockDefinition.SendEvent("LevelUp", to = EventReceivers.OTHER),
                    BlockDefinition.SendEvent("Unheard", to = EventReceivers.ACTORS_OF_TYPE, actorType = "EveryChild"),
                ),
            ),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Missing", blocks = listOf(BlockDefinition.Log("Never"))),
            EventDefinition(EventType.COLLISION, otherActorType = "Ball", blocks = listOf(BlockDefinition.SendEvent("Hit", to = EventReceivers.OTHER))),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(
                    BlockDefinition.SendEvent(),
                    BlockDefinition.SendEvent("Missing"),
                    BlockDefinition.SendEvent("Unheard", to = EventReceivers.ACTORS_OF_TYPE),
                    BlockDefinition.SendEvent("Unheard", to = EventReceivers.OTHER),
                ),
            ),
        ),
        "EveryParent" to listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "LevelUp", blocks = listOf(BlockDefinition.Log("{newLevel}")))),
        "EveryGrandchild" to listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.RemoveOther, BlockDefinition.BounceOffOther))),
        "EveryManager" to listOf(
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "LevelUp", blocks = listOf(BlockDefinition.SetNumber("score", NumberValue.Property("newLevel")))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"),
            EventDefinition(
                EventType.GAME_STARTED,
                blocks = listOf(
                    BlockDefinition.SendEvent("LevelUp", to = EventReceivers.ACTORS_OF_TYPE, actorType = "EveryParent", arguments = listOf(BlockArgument.Number("newLevel", NumberValue.Fixed(2f)))),
                    BlockDefinition.SendEvent("Hit"),
                    BlockDefinition.SendEvent("Unheard", to = EventReceivers.THIS),
                ),
            ),
        ),
    )

    /**
     * Blocks reaching the other Actor's Properties, whichever Actor it is.
     */
    private val otherPropertyBlocks = listOf(
        BlockDefinition.ChangeNumber("score", by = NumberValue.Property("extra", manager = "EveryChild"), manager = "EveryParent"),
        BlockDefinition.SetText("title", TextValue.Property("title", manager = "EveryBlock"), manager = "EveryParent"),
        BlockDefinition.SetToggle("isLast", ToggleValue.Property("isShielded", manager = "EveryParent"), manager = "EveryGrandchild"),
        BlockDefinition.SetColorProperty("tint", ColorValue.Property("tint", manager = "EveryParent"), manager = "EveryChild"),
        BlockDefinition.AddActor(ActorTypeValue.Property("enemyType", manager = "EveryParent")),
        BlockDefinition.PlaySound(SoundValue.Property("hitSound", manager = "EveryParent")),
        BlockDefinition.Log("{EveryParent.score} {EveryChild.extra} {EveryBlock.title}"),
        BlockDefinition.If(ConditionDefinition.Number("score", Comparison.GREATER, NumberValue.Property("extra", manager = "EveryChild"), manager = "EveryParent")),
        BlockDefinition.SendEvent("LevelUp", to = EventReceivers.OTHER),
        BlockDefinition.BounceOffOther,
        BlockDefinition.RemoveOther,
        BlockDefinition.End,
    ) + EveryKotlinWord.actorBlocks

    /**
     * Events, by the type they are in: With Actors sections for every, the nearest, and a random
     * Actor, inside each other, of a type that is missing or not chosen, and in a Manager type, and what the Actor that
     * sent a custom Event has.
     */
    val otherActorEvents: Map<String, EventDefinition> = mapOf(
        "EveryBlock" to EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(BlockDefinition.WithActors("EveryParent")) + otherPropertyBlocks +
                listOf(BlockDefinition.WithActors("EveryBlock", WhichActors.NEAREST), BlockDefinition.SetNumber("every", NumberValue.Property("every"), manager = "EveryBlock"), BlockDefinition.End) +
                listOf(BlockDefinition.End, BlockDefinition.WithActors("EveryGrandchild", WhichActors.RANDOM)) + otherPropertyBlocks +
                listOf(BlockDefinition.End, BlockDefinition.WithActors("Missing")) + otherPropertyBlocks +
                listOf(BlockDefinition.End, BlockDefinition.WithActors()),
        ),
        "EveryParent" to EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit", blocks = otherPropertyBlocks + BlockDefinition.WithActors("EveryChild") + otherPropertyBlocks),
        "EveryManager" to EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(WhichActors.EVERY, WhichActors.NEAREST, WhichActors.RANDOM).flatMap { which -> listOf(BlockDefinition.WithActors("EveryParent", which)) + otherPropertyBlocks + BlockDefinition.End },
        ),
    )

    /**
     * Events, by the type they are in: With Actors sections for the Actors of a name, written, read
     * from a Property, or worked out.
     */
    val namedActorEvents: Map<String, EventDefinition> = mapOf(
        "EveryBlock" to EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(BlockDefinition.WithActors("EveryParent", WhichActors.NAMED, TextValue.Fixed("Gate"))) + otherPropertyBlocks +
                listOf(BlockDefinition.End, BlockDefinition.WithActors("EveryBlock", WhichActors.NAMED, TextValue.Property("title"))) + otherPropertyBlocks,
        ),
        "EveryManager" to EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("EveryGrandchild", WhichActors.NAMED)) + otherPropertyBlocks),
    )

    /**
     * Events, by the type they are in: adding an Actor with a value for every kind of Property, its
     * inherited ones too, read from Properties and worked out, and for ones it doesn't have or that are of another kind.
     */
    val newActorValueEvents: Map<String, EventDefinition> = listOf("EveryBlock", "EveryManager").associateWith {
        EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(
                BlockDefinition.AddActor(
                    actorType = ActorTypeValue.Fixed("EveryChild"),
                    arguments = listOf(
                        BlockArgument.Number("extra", NumberValue.Property("score")),
                        BlockArgument.Number("score", NumberValue.Random(1f, 3f)),
                        BlockArgument.Text("title", TextValue.Fixed("New \"\$one\"")),
                        BlockArgument.Toggle("isShielded", ToggleValue.Property("isShielded")),
                        BlockArgument.Color("tint", ColorValue.Fixed(0xFF00FF00)),
                        BlockArgument.ActorType("enemyType", ActorTypeValue.Fixed("EveryBlock")),
                        BlockArgument.Sound("hitSound", SoundValue.Property("hitSound")),
                        BlockArgument.Music("theme", MusicValue.Fixed("")),
                        BlockArgument.Number("missing"),
                        BlockArgument.Text("extra"),
                    ),
                ),
                BlockDefinition.AddActor(ActorTypeValue.Fixed("EveryBlock"), arguments = listOf(BlockArgument.Number("score", NumberValue.Fixed(1f)))),
                BlockDefinition.AddActor(ActorTypeValue.Property("enemyType"), arguments = listOf(BlockArgument.Number("score"))),
            ),
        )
    }

    /**
     * Every Block that can act on the other Actor doing so, each value of a kind of its own.
     */
    private val actingOnOtherBlocks = listOf(
        BlockDefinition.SetVelocity(x = NumberValue.Property("score"), y = NumberValue.Fixed(2f), onOther = true),
        BlockDefinition.AddToVelocity(x = NumberValue.Random(1f, 2f), onOther = true),
        BlockDefinition.MoveInDirection(onOther = true),
        BlockDefinition.Stop(onOther = true),
        BlockDefinition.JumpTo(x = NumberValue.Edge(SceneEdge.LEFT), onOther = true),
        BlockDefinition.SetColor(listOf(ColorValue.Fixed(0xFF00FF00), ColorValue.Property("tint")), onOther = true),
        BlockDefinition.SetColor(listOf(ColorValue.Fixed(0xFF00FF00)), onOther = true),
        BlockDefinition.SetColor(emptyList(), onOther = true),
        BlockDefinition.SetOpacity(NumberValue.Property("score"), onOther = true),
        BlockDefinition.ChangeOpacity(NumberValue.Fixed(-5f), onOther = true),
        BlockDefinition.SetSize(onOther = true),
        BlockDefinition.SetScale(NumberValue.Fixed(2f), onOther = true),
        BlockDefinition.ChangeScale(NumberValue.Fixed(0.5f), onOther = true),
    )

    /**
     * Events, by the type they are in: moving and drawing the other Actor, of a type with a family,
     * of one without, and of any that sent a custom Event, and where there is none.
     */
    val actingOnOtherEvents: Map<String, EventDefinition> = mapOf(
        "EveryBlock" to EventDefinition(
            EventType.EVERY_FRAME,
            blocks = listOf(BlockDefinition.WithActors("EveryParent")) + actingOnOtherBlocks + BlockDefinition.MoveTowardsOther() + BlockDefinition.End +
                actingOnOtherBlocks + BlockDefinition.MoveTowardsOther() + BlockDefinition.WithActors("Missing") + actingOnOtherBlocks,
        ),
        "EveryChild" to EventDefinition(
            EventType.CUSTOM_EVENT,
            customEvent = "Hit",
            blocks = actingOnOtherBlocks + BlockDefinition.MoveTowardsOther(NumberValue.Property("extra")),
        ),
        "EveryManager" to EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("EveryBlock")) + actingOnOtherBlocks),
    )

    val everyBlockInEveryEvent = ActorTypeDefinition(
        name = "EveryBlock",
        parent = EveryKotlinWord.PARENT,
        shape = ActorShape.RECTANGLE,
        sprite = "drawable/every-block.png",
        color = 0xFF6060AA,
        tintsSprite = true,
        width = 80f,
        height = 80f,
        staysInsideScene = true,
        isSolid = true,
        sleepsFarAway = true,
        staysBetweenScenes = true,
        properties = properties + PropertyDefinition.Number("every") + EveryListUse.properties,
        states = EveryStateUse.states,
        carriedActors = EveryStateUse.carriedActors,
        events = everyEvent(everyBlock, routineState = "isAsleep2") + EveryKotlinWord.events + projectBlockCallEvents.getValue("EveryBlock") + customEventEvents.getValue("EveryBlock") + otherActorEvents.getValue("EveryBlock") + namedActorEvents.getValue("EveryBlock") + newActorValueEvents.getValue("EveryBlock") + actingOnOtherEvents.getValue("EveryBlock") + EveryListUse.events.getValue("EveryBlock") +
            EveryStateUse.events + EveryCastUse.events + EveryConversationUse.events + EveryStorylineUse.events,
    )

    /**
     * Three generations of Actor types: every Event in each (so every hook is overridden, running the parent's Event
     * first), a new Property and a changed initial value in the child, collisions with the family by its parent, a
     * sprite in the grandchild, and only the child staying inside the Scene and being
     * solid.
     */
    val family = listOf(
        ActorTypeDefinition(
            name = "EveryParent",
            parent = EveryKotlinWord.PARENT,
            isOnlyParent = true,
            properties = properties + EveryListUse.properties,
            events = everyEvent(everyBlock) + EveryKotlinWord.events + customEventEvents.getValue("EveryParent") + otherActorEvents.getValue("EveryParent"),
        ),
        ActorTypeDefinition(
            name = "EveryChild",
            parent = "EveryParent",
            interacts = Interactor(button = GamepadButtonChoice.SOUTH),
            shape = ActorShape.RECTANGLE,
            staysInsideScene = true,
            isSolid = true,
            properties = listOf(properties.first(), PropertyDefinition.Number("extra", initialValue = 2f), EveryListUse.changedProperty),
            states = EveryStateUse.childStates,
            carriedActors = EveryStateUse.childCarriedActors,
            events = everyEvent(listOf(BlockDefinition.RunParentEvent) + everyBlock + BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("EveryParent"), speed = NumberValue.Fixed(10f)), routineState = "wandering") +
                EventDefinition(EventType.COLLISION, otherActorType = "EveryParent", blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.RemoveOther)) + actingOnOtherEvents.getValue("EveryChild") +
                EveryStateUse.childEvents,
        ),
        ActorTypeDefinition(
            name = "EveryGrandchild",
            parent = "EveryChild",
            sprite = "drawable/every-block.png",
            isSolid = false,
            sleepsFarAway = true,
            staysBetweenScenes = true,
            properties = listOf(PropertyDefinition.Toggle("isLast")),
            states = EveryStateUse.grandchildStates,
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.Stop(), BlockDefinition.SetToggle("isLast", value = ToggleValue.Fixed(true)), BlockDefinition.SetText("title", TextValue.Offered))),
                *projectBlockCallEvents.getValue("EveryGrandchild").toTypedArray(),
                // The parent's Event is about the Actor hit, not the one the section runs for, which it couldn't even take.
                EventDefinition(EventType.COLLISION, otherActorType = "EveryBlock", blocks = listOf(BlockDefinition.WithActors("EveryParent"), BlockDefinition.RunParentEvent, BlockDefinition.End)),
            ) + EveryKotlinWord.inheritingEvent + customEventEvents.getValue("EveryGrandchild") + EveryListUse.events.getValue("EveryGrandchild") + EveryStateUse.grandchildEvents,
        ),
    )

    /**
     * Every font, bold and italic letters, and a text shown only while each kind of condition a text allows holds: on its
     * own Properties, on another Manager type's (against a Property's value too), and on one that doesn't exist.
     */
    val textOptionTexts = TextFont.entries.map { ScreenTextDefinition("{title}", ScreenPosition.BOTTOM, font = it) } + listOf(
        ScreenTextDefinition("Bold", ScreenPosition.CENTER, isBold = true),
        ScreenTextDefinition("Both", ScreenPosition.CENTER, isBold = true, isItalic = true, shownWhen = ConditionDefinition.Toggle("isShielded", isOn = ToggleValue.Fixed(false))),
        ScreenTextDefinition("High", ScreenPosition.TOP_RIGHT, isItalic = true, shownWhen = ConditionDefinition.Number("score", Comparison.GREATER, NumberValue.Property("score", manager = "EveryManager"))),
        ScreenTextDefinition("Low", ScreenPosition.TOP_RIGHT, shownWhen = ConditionDefinition.Number("score", Comparison.LESS_OR_EQUAL, NumberValue.Fixed(-1.5f), manager = "EveryManager")),
        ScreenTextDefinition("Hi", shownWhen = ConditionDefinition.Text("title", TextValue.Fixed("\"\$hi\""), isEqual = false)),
        ScreenTextDefinition("Gone", ScreenPosition.RIGHT, shownWhen = ConditionDefinition.Toggle("missing")),
    )

    /**
     * A text drawn in a font file of the game, falling back on a generic family while the game has no such file.
     */
    val fontFileText = ScreenTextDefinition("Pixel", ScreenPosition.TOP, size = 32f, font = TextFont.MONOSPACE, isBold = true, fontFile = FONT_FILE)

    /**
     * Uses its own Properties both by themselves and by its own name.
     */
    val everyManager = ManagerTypeDefinition(
        name = "EveryManager",
        properties = properties + EveryListUse.properties,
        events = everyEvent(everyManagerBlock) + customEventEvents.getValue("EveryManager") + otherActorEvents.getValue("EveryManager") + namedActorEvents.getValue("EveryManager") + newActorValueEvents.getValue("EveryManager") + actingOnOtherEvents.getValue("EveryManager") + EveryListUse.events.getValue("EveryManager") +
            EveryStateUse.managerEvents + EveryCastUse.managerEvents + EveryConversationUse.managerEvents + EveryStorylineUse.managerEvents,
        texts = ScreenPosition.entries.map { ScreenTextDefinition("{score} {EveryManager.title} \"\$\" {missing}", it, size = 12.5f, color = 0x80FF0000) },
    )

    /**
     * The custom Block written in Kotlin, with a parameter of a kind its file imports and a result,
     * and an Event reading that result.
     */
    val kotlinBodyEvents: List<EventDefinition> = listOf(
        EventDefinition(
            type = EventType.CUSTOM_BLOCK,
            name = "shout",
            description = "Says a word aloud",
            parameters = listOf(PropertyDefinition.Text("word", "Hey"), PropertyDefinition.Key("hotkey", KeyChoice.ENTER)),
            result = CustomBlockResult.TEXT,
            kotlinBody = true,
        ),
        EventDefinition(type = EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetText("title", TextValue.Result("shout", arguments = listOf(BlockArgument.Text("word", TextValue.Fixed("Hi"))))))),
    )

    val hud = ManagerTypeDefinition(
        name = "Hud",
        properties = properties,
        events = everyEvent(everyManagerBlock) + kotlinBodyEvents,
        texts = listOf(ScreenTextDefinition("{EveryManager.score} / {score}"), ScreenTextDefinition()) + textOptionTexts + combinedConditionText + textAndToggleValueText + fontFileText + EveryListUse.text,
        kotlinUi = """
            import androidx.compose.foundation.layout.Column
            import androidx.compose.foundation.layout.windowInsetsPadding
            import androidx.compose.foundation.text.BasicText
            import androidx.compose.runtime.collectAsState
            import androidx.compose.ui.Modifier

            Column(modifier = Modifier.windowInsetsPadding(windowInsets)) {
                if (!stateManager.isRunning.collectAsState().value && !isInSceneEditor) BasicText("Paused: ${'$'}title")
                BasicText("${'$'}{everyManagerManager.score + score} ${'$'}{actorManager.allActors.collectAsState().value.size} ${'$'}{viewportManager.size.collectAsState().value}")
            }
        """.trimIndent(),
        composable = COMPOSABLE,
    )

    /**
     * How the sprite every Actor type above is drawn as is cut into frames, by its name, with an origin across only.
     */
    val spriteSheets: Map<String, SpriteSheet> = mapOf(
        "every-block" to SpriteSheet(frameWidth = 16, frameHeight = 8, frameCount = 3, framesPerRow = 2, framesPerSecond = 12.5f, originX = 4),
    )

    /**
     * Every type above, as a project has them.
     */
    val all: List<BlockTypeDefinition> = listOf(everyBlockInEveryEvent, everyManager, hud) + family + EveryKotlinWord.drawnByParent + EveryKotlinWord.hearingInput + EveryKotlinWord.managersWithParent +
        EveryChangeOfAnother.types + EveryLoneUse.types + EveryLoneUse.manager + EveryStorylineUse.types
}
