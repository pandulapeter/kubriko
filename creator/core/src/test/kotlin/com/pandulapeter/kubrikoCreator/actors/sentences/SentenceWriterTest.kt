/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.AnimationEasing
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ListChange
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.SoundValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.foundation.english
import kotlin.test.Test
import kotlin.test.assertEquals

class SentenceWriterTest {
    private val scope = BlockScope(
        typeName = "Villager",
        customBlocks = listOf(
            CustomBlockSignature("Villager", "shake", listOf(PropertyDefinition.Number("strength", 3f), PropertyDefinition.Number("seconds", 1f)), null, sentence = "Shake by {strength}, hard"),
            CustomBlockSignature("Villager", "greet", listOf(PropertyDefinition.Text("line", "Hi")), null),
            CustomBlockSignature("Villager", "isNight", emptyList(), null, sentence = "It is night", result = CustomBlockResult.TOGGLE),
            CustomBlockSignature("Villager", "isSafe", emptyList(), null, result = CustomBlockResult.TOGGLE),
        ),
        audioFiles = AudioFiles(sounds = listOf("files/sounds/pop.wav", "files/a/hit.wav", "files/b/hit.wav")),
    )
    private val writer = SentenceWriter(scope)
    private val two = NumberValue.Fixed(2f)

    /**
     * The sentence of every kind of Block, each kind's ways of reading differently one after another.
     */
    private val sentences: List<Pair<BlockDefinition, String>> = listOf(
        BlockDefinition.SetVelocity(two, NumberValue.Fixed(-1.5f)) to "Set the velocity to x 2, y -1.5",
        BlockDefinition.SetVelocity(two, onOther = true) to "Set the velocity to x 2, y 0, for the other Actor",
        BlockDefinition.AddToVelocity(two, NumberValue.Property("speed", "Hud")) to "Add x 2, y speed of Hud to the velocity",
        BlockDefinition.MoveInDirection(NumberValue.DirectionTo("Goblin"), two) to "Move in the direction to the nearest Actor of Goblin at a speed of 2",
        BlockDefinition.MoveInDirection(two, two) to "Move in the direction 2 at a speed of 2",
        BlockDefinition.MoveWithKeys() to "Move with the arrow keys, diagonally too, at a speed of 200",
        BlockDefinition.MoveWithKeys(movesDiagonally = false) to "Move with the arrow keys at a speed of 200",
        BlockDefinition.Stop() to "Stop",
        BlockDefinition.RunParentEvent to "Run the parent's Event",
        BlockDefinition.JumpTo(NumberValue.Edge(SceneEdge.LEFT, 50f), two) to "Jump to x the left edge + 50, y 2",
        BlockDefinition.BounceOffEdge to "Bounce off the edge",
        BlockDefinition.RemoveSelf to "Remove this Actor",
        BlockDefinition.BounceOffOther to "Bounce off the other Actor",
        BlockDefinition.RemoveOther to "Remove the other Actor",
        BlockDefinition.SetNumber("hp", NumberValue.Random(1f, 6f, isWhole = true)) to "Set hp to a random whole number from 1 to 6",
        BlockDefinition.ChangeNumber("hp", NumberValue.Fixed(-1f)) to "Change hp by -1",
        BlockDefinition.SetText("line", TextValue.Fixed("Say ”hi”\nor \\ so")) to "Set line to “Say \\”hi\\”\\nor \\\\ so”",
        BlockDefinition.SetToggle("isOpen") to "Turn isOpen on",
        BlockDefinition.SetToggle("isOpen", ToggleValue.Fixed(false)) to "Turn isOpen off",
        BlockDefinition.SetToggle("isOpen", ToggleValue.Property("isDay", "Clock")) to "Turn isOpen on or off as isDay of Clock is",
        BlockDefinition.SetColorProperty("tint", ColorValue.Fixed(0x80FF0000)) to "Set tint to #80FF0000",
        ListBlock.ChangeNumberList("scores", value = two) to "Add 2 to the list scores",
        ListBlock.ChangeTextList("items", ListChange.REMOVE, TextValue.Fixed("key")) to "Remove “key” from the list items",
        ListBlock.ChangeTextList("items", ListChange.REMOVE_FIRST) to "Remove the first item of the list items",
        ListBlock.ChangeTextList("items", ListChange.REMOVE_LAST) to "Remove the last item of the list items",
        ListBlock.ChangeTextList("items", ListChange.CLEAR) to "Remove every item of the list items",
        BlockDefinition.AddActor(ActorTypeValue.Fixed("Coin"), two, arguments = listOf(BlockArgument.Number("worth", two), BlockArgument.Toggle("isBig", ToggleValue.Fixed(true)))) to
            "Add an Actor of Coin at x 2, y 0 from this Actor, with worth set to 2 and isBig set to on",
        BlockDefinition.AddActor(isRelative = false) to "Add an Actor of … at x 0, y 0",
        BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Coin"), two) to "Move towards the nearest Actor of Coin at a speed of 2",
        BlockDefinition.MoveTowardsOther(two) to "Move towards the other Actor at a speed of 2",
        MovingBlock.WalkTo(PlaceValue.Point(two, two)) to "Walk to the point x 2, y 2 at a speed of 150",
        MovingBlock.Follow(PlaceValue.Other) to "Follow the other Actor within 50 units at a speed of 150",
        MovingBlock.KeepAway(PlaceValue.Nearest("Goblin")) to "Keep away from the nearest Actor of Goblin by at least 200 units at a speed of 150",
        MovingBlock.Wander(PlaceValue.Marker(TextValue.Fixed("well"))) to "Wander around the Marker named “well” within 100 units at a speed of 100, pausing 1 second",
        MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Other, PlaceValue.Point())) to "Patrol through where it started, the other Actor, and the point x 0, y 0 at a speed of 100",
        MovingBlock.Patrol(emptyList()) to "Patrol through no place at a speed of 100",
        MovingBlock.TurnTowards(PlaceValue.Start) to "Turn towards where it started at 180 degrees per second",
        MovingBlock.SlowToStop() to "Slow to a stop, losing 300 units per second each second",
        TimeBlock.Wait(two) to "Wait 2 seconds",
        TimeBlock.Wait(NumberValue.Fixed(1f)) to "Wait 1 second",
        TimeBlock.WaitUntil(ConditionDefinition.Paused()) to "Wait until the game is paused",
        BlockDefinition.StartTimer("spawn", two) to "Start the Timer spawn for 2 seconds",
        BlockDefinition.StartTimer("spawn", two, isRepeating = true) to "Start the Timer spawn every 2 seconds",
        BlockDefinition.StopTimer("spawn") to "Stop the Timer spawn",
        BlockDefinition.SwitchState("fleeing") to "Switch to fleeing",
        BlockDefinition.SwitchState("fleeing", two) to "Switch to fleeing for at least 2 seconds",
        RoutineBlock.StartRoutine("patrol") to "Start the routine patrol",
        RoutineBlock.StartRoutine("patrol", restarts = true) to "Start the routine patrol, from the start if it is running",
        RoutineBlock.StopRoutine() to "Stop the routine …",
        OfferInteraction() to "Offer “Interact” within 100 units",
        BlockDefinition.GoToScene("Level 1") to "Go to the Scene “Level 1”",
        BlockDefinition.RestartScene to "Restart the Scene",
        BlockDefinition.PauseGame(PauseAction.PAUSE) to "Pause the game",
        BlockDefinition.PauseGame(PauseAction.RESUME) to "Resume the game",
        BlockDefinition.PauseGame() to "Pause or resume the game",
        BlockDefinition.PlaySound(SoundValue.Fixed("files/sounds/pop.wav")) to "Play the sound “pop.wav”",
        BlockDefinition.PlaySound(SoundValue.Fixed("files/a/hit.wav"), two) to "Play the sound “files/a/hit.wav” at a volume of 2 percent",
        BlockDefinition.PlayMusic(MusicValue.Property("theme")) to "Play the music theme",
        BlockDefinition.PlayMusic(isLooping = false) to "Play the music … once",
        BlockDefinition.StopMusic to "Stop the music",
        CameraBlock.FollowWithCamera to "Follow with the camera",
        CameraBlock.MoveCamera(two) to "Move the camera to x 2, y 0",
        CameraBlock.ShakeCamera(two, two) to "Shake the camera by 2 units for 2 milliseconds",
        CameraBlock.ZoomCamera(two) to "Zoom the camera to 2 percent",
        BlockDefinition.SetFrame(two) to "Set the frame to 2",
        BlockDefinition.SetAnimation(two) to "Set the animation to a speed of 2, looping",
        BlockDefinition.SetAnimation(two, isLooping = false) to "Set the animation to a speed of 2, without looping",
        BlockDefinition.SetColor(listOf(ColorValue.Fixed(0xFFFF0000), ColorValue.Property("tint"))) to "Set the color to #FF0000 or tint",
        BlockDefinition.SetOpacity() to "Set the opacity to 50 percent",
        BlockDefinition.ChangeOpacity() to "Change the opacity by -10 percent",
        BlockDefinition.SetSize(two, two) to "Set the size to a width of 2 and a height of 2",
        BlockDefinition.SetScale() to "Set the scale to 2",
        BlockDefinition.ChangeScale() to "Change the scale by 0.1",
        BlockDefinition.Animate() to "Animate the scale from 1 to 2 for 0.5 seconds, ending slowly",
        BlockDefinition.Animate(AnimatedValue.Position(), two, AnimationEasing.LINEAR, removesActor = true) to
            "Animate the position by x 0, y -100 for 2 seconds, evenly, then remove this Actor",
        BlockDefinition.If(ConditionDefinition.Number("hp", Comparison.LESS, two)) to "If hp is less than 2",
        BlockDefinition.If(ConditionDefinition.Paused(), checkedEvery = two, whenBecomesTrue = true) to "When the game is paused, checked every 2 seconds",
        BlockDefinition.If(ConditionDefinition.Result("isNight")) to "If it is night",
        BlockDefinition.If(ConditionDefinition.Result("isNight", isOn = false)) to "If it isn't so that it is night",
        BlockDefinition.If(ConditionDefinition.Result("isSafe", isOn = false)) to "If the result of isSafe is off",
        BlockDefinition.Else to "Otherwise",
        BlockDefinition.Repeat(two) to "Repeat 2 times",
        TimeBlock.RepeatForever to "Repeat forever",
        BlockDefinition.WithActors("Goblin") to "With every Actor of Goblin",
        BlockDefinition.WithActors("Goblin", WhichActors.NEAREST) to "With the nearest Actor of Goblin",
        BlockDefinition.WithActors("Goblin", WhichActors.RANDOM) to "With a random Actor of Goblin",
        BlockDefinition.WithActors("Goblin", WhichActors.NAMED, TextValue.Fixed("Grub")) to "With the Actors of Goblin called “Grub”",
        BlockDefinition.End to "End",
        BlockDefinition.CallBlock("shake") to "Shake by 3, hard",
        BlockDefinition.CallBlock("shake", arguments = listOf(BlockArgument.Number("strength", two), BlockArgument.Number("seconds", two))) to "Shake by 2, hard, with seconds set to 2",
        BlockDefinition.CallBlock("greet", arguments = listOf(BlockArgument.Text("line", TextValue.Fixed("Ho")))) to "Run greet, with line set to “Ho”",
        BlockDefinition.CallBlock("update", manager = "Hud") to "Run update of Hud",
        BlockDefinition.SendEvent("Hit") to "Send Hit to everyone",
        BlockDefinition.SendEvent("Hit", EventReceivers.ACTORS_OF_TYPE, "Goblin", listOf(BlockArgument.Number("power", two))) to "Send Hit to every Actor of Goblin, with power set to 2",
        BlockDefinition.SendEvent("Hit", EventReceivers.OTHER) to "Send Hit to the other Actor",
        BlockDefinition.SendEvent("Hit", EventReceivers.THIS) to "Send Hit to this Actor",
        BlockDefinition.ResultNumber(two) to "Work out 2",
        BlockDefinition.ResultText(TextValue.Fixed("a")) to "Work out “a”",
        BlockDefinition.ResultToggle(ToggleValue.Fixed(false)) to "Work out off",
        NoteBlock("Greet the player") to "Note: “Greet the player”",
        BlockDefinition.Log("hp: {hp}") to "Write “hp: {hp}” to the console",
        BlockDefinition.Kotlin("a()\nb()") to "Run the Kotlin code “a()\\nb()”",
    )

    @Test
    fun everyKindOfBlockReadsAsASentence() {
        sentences.forEach { (block, sentence) -> assertEquals(sentence, writer.sentenceOf(block).english) }
        assertEquals(BlockKind.entries.toSet(), sentences.map { BlockKind.of(it.first) }.toSet())
    }

    @Test
    fun aManagerTypesNewActorsAreNeverPlacedFromIt() =
        assertEquals("Add an Actor of Coin at x 0, y 0", SentenceWriter(BlockScope("Hud", BlockTypeKind.MANAGER)).sentenceOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Coin"))).english)

    @Test
    fun everyEventHasAHeading() {
        val headings = mapOf(
            EventDefinition(EventType.GAME_STARTED) to "When the game starts",
            EventDefinition(EventType.ADDED_TO_SCENE) to "When added to the Scene",
            EventDefinition(EventType.EVERY_FRAME) to "Every frame",
            EventDefinition(EventType.EVERY_FRAME, state = "fleeing") to "Every frame, while fleeing",
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE) to "When Spacebar is pressed",
            EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE) to "When Spacebar is released",
            EventDefinition(EventType.KEY_HELD, key = KeyChoice.SPACE) to "While Spacebar is held",
            EventDefinition(EventType.EDGE_TOUCHED) to "When it reaches an edge of the Scene",
            EventDefinition(EventType.LEFT_SCENE) to "When it leaves the Scene",
            EventDefinition(EventType.REMOVED_FROM_SCENE) to "When it is removed from the Scene",
            EventDefinition(EventType.COLLISION, otherActorType = "Goblin") to "When it collides with Goblin",
            EventDefinition(EventType.TIMER_FINISHED, timer = "spawn") to "When the Timer spawn finishes",
            EventDefinition(EventType.ACTOR_ADDED, otherActorType = "Goblin") to "When an Actor of Goblin is added",
            EventDefinition(EventType.ACTOR_REMOVED) to "When an Actor of … is removed",
            EventDefinition(EventType.CUSTOM_BLOCK, name = "greet") to "Custom Block greet",
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit") to "When it receives Hit",
            EventDefinition(EventType.STATE_STARTED, state = "fleeing") to "When the state fleeing starts",
            EventDefinition(EventType.STATE_ENDED, state = "fleeing") to "When the state fleeing ends",
            EventDefinition(EventType.DECIDE_STATE) to "Decide the state",
            EventDefinition(EventType.DECIDE_STATE, group = "danger") to "Decide the state, group danger",
            EventDefinition(EventType.STATE_ROUTINE, state = "fleeing") to "While in the state fleeing, as a routine",
            EventDefinition(EventType.ROUTINE, routine = "patrol") to "Routine patrol",
            EventDefinition(EventType.OFFER_INTERACTION) to "Offer an interaction",
            EventDefinition(EventType.IN_REACH) to "When it comes into reach",
            EventDefinition(EventType.OUT_OF_REACH) to "When it leaves reach",
            EventDefinition(EventType.INTERACTED_WITH) to "When it is interacted with",
        )
        headings.forEach { (event, heading) -> assertEquals(heading, writer.headingOf(event).english) }
        assertEquals(EventType.entries.toSet(), headings.keys.map { it.type }.toSet())
    }
}
