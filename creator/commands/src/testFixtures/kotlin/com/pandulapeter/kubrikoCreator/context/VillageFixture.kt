/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BeatCheck
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.CastCheck
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetCarriedActor
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetInteracts
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetMovement
import com.pandulapeter.kubrikoCreator.commands.cast.CreateCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberValue
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.CreateManagerType
import com.pandulapeter.kubrikoCreator.commands.managerTypes.SetManagerSaved
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActors
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorsValues
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.commands.storylines.SetBeatTexts

/**
 * A small top-down game that uses what gameplay in words has together: villagers working by day and sleeping at home by
 * night, around the houses in between, a guard on patrol chasing the player it sees, a sheep keeping its distance, a cat at the heels of the baker, who is
 * one of the villagers, has a name of its own in the cast, and talks with the player, a door to open and close, a barn to go to and come back from, and the time of day. Each Actor type is a plain shape of a color of its own, so that a screenshot says what is where.
 */
public object VillageFixture {

    val player = ActorTypeDefinition(
        name = "Player",
        description = "who the player walks around with the arrow keys",
        shape = ActorShape.CIRCLE,
        color = 0xFF3070F0,
        width = SIZE,
        height = SIZE,
        staysInsideScene = true,
        isSolid = true,
        staysBetweenScenes = true,
        interacts = Interactor(),
        events = listOf(
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.MoveWithKeys(speed = NumberValue.Fixed(300f)), BlockDefinition.SetText("prompt", TextValue.Offered, manager = "Village")),
            ),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(ConversationBlock.AdvanceConversation)),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("L"), blocks = listOf(BlockDefinition.If(ConditionDefinition.SavedGame()), SavingBlock.LoadGame, BlockDefinition.End)),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("B"), blocks = listOf(BlockDefinition.GoToScene(BARN))),
            EventDefinition(EventType.KEY_PRESSED, key = KeyChoice("V"), blocks = listOf(BlockDefinition.GoToScene(SCENE))),
        ),
    )

    /**
     * Its home is where it is placed, and its `workplace` the name of a Marker.
     */
    val villager = ActorTypeDefinition(
        name = "Villager",
        description = "works by day, and sleeps at home by night",
        shape = ActorShape.CIRCLE,
        color = 0xFFF0A030,
        width = SIZE,
        height = SIZE,
        sleepsFarAway = true,
        isSolid = true,
        properties = listOf(PropertyDefinition.Text("workplace")),
        states = listOf("working", "goingHome", "sleeping"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Toggle("isNight", isOn = ToggleValue.Fixed(false), manager = "Village")),
                    BlockDefinition.SwitchState("working"),
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("goingHome"),
                ),
            ),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "working",
                blocks = listOf(
                    TimeBlock.RepeatForever,
                    MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Property("workplace")), NumberValue.Fixed(400f)),
                    TimeBlock.Wait(NumberValue.Fixed(0.5f)),
                    MovingBlock.Wander(PlaceValue.Marker(TextValue.Property("workplace")), NumberValue.Fixed(WORK_DISTANCE), NumberValue.Fixed(100f), NumberValue.Fixed(0.25f)),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "goingHome",
                blocks = listOf(MovingBlock.WalkTo(PlaceValue.Start, NumberValue.Fixed(400f)), BlockDefinition.SwitchState("sleeping")),
            ),
            EventDefinition(
                EventType.OFFER_INTERACTION,
                blocks = listOf(
                    BlockDefinition.If(
                        ConditionDefinition.Combined(
                            listOf(ConditionDefinition.CastMember("Baker", CastCheck.THIS_ACTOR), ConditionDefinition.InState("working"), ConditionDefinition.Conversation(isSo = false)),
                            isAll = true,
                        ),
                    ),
                    OfferInteraction(TextValue.Fixed("Talk to the baker"), NumberValue.Fixed(80f)),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(EventType.INTERACTED_WITH, blocks = listOf(ConversationBlock.StartConversation("Bread", ConversationPartner.THIS))),
            EventDefinition(EventType.STATE_STARTED, state = "sleeping", blocks = listOf(BlockDefinition.SetOpacity(NumberValue.Fixed(50f)))),
            EventDefinition(EventType.STATE_ENDED, state = "sleeping", blocks = listOf(BlockDefinition.SetOpacity(NumberValue.Fixed(100f)))),
        ),
    )

    val guard = ActorTypeDefinition(
        name = "Guard",
        description = "patrols the gates, and chases the player it sees",
        shape = ActorShape.CIRCLE,
        color = 0xFFD03030,
        width = SIZE,
        height = SIZE,
        sleepsFarAway = true,
        isSolid = true,
        states = listOf("patrolling", "chasing"),
        carriedActors = listOf(CarriedActor(state = "chasing", name = "intruder", actorType = "Player")),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.CanSee("Player", NumberValue.Fixed(SIGHT_DISTANCE), blockedBy = listOf("Wall"))),
                    BlockDefinition.WithActors("Player", which = WhichActors.NEAREST),
                    BlockDefinition.SwitchState("chasing", minimumSeconds = NumberValue.Fixed(0.5f)),
                    BlockDefinition.End,
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("patrolling"),
                ),
            ),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "patrolling",
                blocks = listOf(MovingBlock.Patrol(listOf(PlaceValue.Marker(TextValue.Fixed(NORTH_GATE)), PlaceValue.Marker(TextValue.Fixed(SOUTH_GATE))), NumberValue.Fixed(200f))),
            ),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "chasing",
                blocks = listOf(MovingBlock.Follow(PlaceValue.Other, NumberValue.Fixed(SIZE), NumberValue.Fixed(250f))),
            ),
        ),
    )

    val sheep = ActorTypeDefinition(
        name = "Sheep",
        description = "grazes, and keeps away from the player",
        shape = ActorShape.CIRCLE,
        color = 0xFFF8F0F8,
        width = SIZE,
        height = SIZE,
        sleepsFarAway = true,
        staysInsideScene = true,
        states = listOf("grazing", "fleeing"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Player"), Comparison.LESS, NumberValue.Fixed(SCARE_DISTANCE))),
                    BlockDefinition.SwitchState("fleeing", minimumSeconds = NumberValue.Fixed(1f)),
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("grazing"),
                ),
            ),
            EventDefinition(EventType.STATE_ROUTINE, state = "grazing", blocks = listOf(MovingBlock.Wander(distance = NumberValue.Fixed(40f), speed = NumberValue.Fixed(50f)))),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "fleeing",
                blocks = listOf(MovingBlock.KeepAway(PlaceValue.Nearest("Player"), NumberValue.Fixed(SAFE_DISTANCE), NumberValue.Fixed(350f))),
            ),
        ),
    )

    val cat = ActorTypeDefinition(
        name = "Cat",
        description = "keeps to the baker, and to no other villager",
        shape = ActorShape.CIRCLE,
        color = 0xFF202020,
        width = 20f,
        height = 20f,
        states = listOf("following", "lost"),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.CastMember("Baker")),
                    BlockDefinition.SwitchState("following"),
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("lost"),
                ),
            ),
            EventDefinition(
                EventType.STATE_ROUTINE,
                state = "following",
                blocks = listOf(MovingBlock.Follow(PlaceValue.Nearest("Baker"), NumberValue.Fixed(SIZE), NumberValue.Fixed(500f))),
            ),
        ),
    )

    val door = ActorTypeDefinition(
        name = "Door",
        description = "opens and closes when the player uses it",
        shape = ActorShape.RECTANGLE,
        color = CLOSED_COLOR,
        width = 80f,
        height = 20f,
        states = listOf("closed", "open"),
        events = listOf(
            EventDefinition(
                EventType.OFFER_INTERACTION,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.InState("closed")),
                    OfferInteraction(TextValue.Fixed("Open the door"), NumberValue.Fixed(80f)),
                    BlockDefinition.End,
                    OfferInteraction(TextValue.Fixed("Close the door"), NumberValue.Fixed(80f)),
                ),
            ),
            EventDefinition(EventType.INTERACTED_WITH, state = "closed", blocks = listOf(BlockDefinition.SwitchState("open"))),
            EventDefinition(EventType.INTERACTED_WITH, state = "open", blocks = listOf(BlockDefinition.SwitchState("closed"))),
            EventDefinition(EventType.STATE_STARTED, state = "closed", blocks = listOf(BlockDefinition.SetColor(listOf(ColorValue.Fixed(CLOSED_COLOR))))),
            EventDefinition(EventType.STATE_STARTED, state = "open", blocks = listOf(BlockDefinition.SetColor(listOf(ColorValue.Fixed(OPEN_COLOR))))),
        ),
    )

    val wall = ActorTypeDefinition(name = "Wall", description = "what the guard can't see through, and nobody walks through", shape = ActorShape.RECTANGLE, color = 0xFF505050, width = 40f, height = 300f, isSolid = true)

    val house = ActorTypeDefinition(name = "House", description = "stands between a villager's home and its work, and is walked around", shape = ActorShape.RECTANGLE, color = 0xFF8060A0, width = 120f, height = 100f, isSolid = true)

    val village = ManagerTypeDefinition(
        name = "Village",
        isSaved = true,
        description = "the time of day, and what the player can do",
        properties = listOf(PropertyDefinition.Number("hour", initialValue = 8f), PropertyDefinition.Toggle("isNight"), PropertyDefinition.Number("nights"), PropertyDefinition.Number("loaves"), PropertyDefinition.Text("prompt")),
        events = listOf(
            EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.StartTimer("nextHour", NumberValue.Fixed(HOUR_SECONDS), isRepeating = true))),
            EventDefinition(
                EventType.TIMER_FINISHED,
                timer = "nextHour",
                blocks = listOf(
                    BlockDefinition.ChangeNumber("hour"),
                    BlockDefinition.If(ConditionDefinition.Number("hour", Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(24f))),
                    BlockDefinition.SetNumber("hour"),
                    BlockDefinition.End,
                    BlockDefinition.If(
                        ConditionDefinition.Combined(
                            listOf(
                                ConditionDefinition.Number("hour", Comparison.GREATER_OR_EQUAL, NumberValue.Fixed(20f)),
                                ConditionDefinition.Number("hour", Comparison.LESS, NumberValue.Fixed(6f)),
                            ),
                            isAll = false,
                        ),
                    ),
                    BlockDefinition.SetToggle("isNight"),
                    BlockDefinition.Else,
                    BlockDefinition.SetToggle("isNight", ToggleValue.Fixed(false)),
                    BlockDefinition.End,
                ),
            ),
            EventDefinition(
                EventType.EVERY_FRAME,
                blocks = listOf(BlockDefinition.If(ConditionDefinition.Toggle("isNight"), whenBecomesTrue = true), BlockDefinition.ChangeNumber("nights"), BlockDefinition.End),
            ),
        ),
        texts = listOf(
            ScreenTextDefinition("{hour}:00", color = TEXT_COLOR),
            ScreenTextDefinition("Night {nights}", position = ScreenPosition.TOP_RIGHT, color = TEXT_COLOR, shownWhen = ConditionDefinition.Toggle("isNight")),
            ScreenTextDefinition("Loaves: {loaves}", position = ScreenPosition.BOTTOM_RIGHT, color = TEXT_COLOR, shownWhen = ConditionDefinition.Number("loaves")),
            ScreenTextDefinition("{prompt}", position = ScreenPosition.BOTTOM, color = TEXT_COLOR),
        ),
    )

    /**
     * What the player is about: a loaf from the baker, and to be home with it by night.
     */
    val story = ManagerTypeDefinition(
        name = "Story",
        description = "what the player is about",
        events = listOf(
            EventDefinition(
                EventType.BEAT,
                name = "GetBread",
                description = "The baker gives the player a loaf",
                journal = "Ask the baker for a loaf of bread.",
                blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Number("loaves", Comparison.GREATER, manager = "Village"))),
            ),
            EventDefinition(
                EventType.BEAT,
                name = "BeHomeByNight",
                journal = "It is {Village.hour} o'clock. Be home before the night.",
                blocks = listOf(TimeBlock.WaitUntil(ConditionDefinition.Toggle("isNight", manager = "Village"))),
            ),
        ),
    )

    val types: List<BlockTypeDefinition> = listOf(player, villager, guard, sheep, cat, door, wall, house, village, story)

    val baker = CastMemberDefinition("Baker", "Villager", title = "The baker", description = "bakes by the well, with a cat in tow", values = listOf(PropertyDefinition.Text("workplace", "well")))

    val bread = EventDefinition(
        EventType.CONVERSATION,
        name = "Bread",
        otherActorType = "Villager",
        description = "The baker offers a loaf",
        blocks = listOf(
            BlockDefinition.If(ConditionDefinition.Beat("GetBread", BeatCheck.FINISHED)),
            ConversationBlock.Say(Speaker.Member("Baker"), "Back so soon?"),
            BlockDefinition.End,
            ConversationBlock.Say(Speaker.Member("Baker"), "Fresh bread! You have {Village.loaves} already."),
            ConversationBlock.Say(Speaker.Member("Baker"), "Would you like one?"),
            ConversationBlock.Choice("Yes, please"),
            BlockDefinition.ChangeNumber("loaves", manager = "Village"),
            ConversationBlock.Say(Speaker.Player, "It smells wonderful."),
            BlockDefinition.End,
            ConversationBlock.Choice("Not today"),
            ConversationBlock.Say(Speaker.Player, "I had breakfast."),
            BlockDefinition.End,
            ConversationBlock.Say(Speaker.Other, "I close at night.", seconds = NumberValue.Fixed(1f)),
        ),
    )

    /**
     * What makes the game out of an empty project, as the user's clicks would: the Scene its Blocks go to, the types, what they keep, the baker, the story and what is said in it, then their Events, which
     * name all of them, and at last the Scene the project already has.
     */
    fun changes(): List<Invocation<*>> = listOf<Invocation<*>>(Invocation(CreateScene, CreateScene.Input(BARN))) + types.map(::creating) + types.flatMap(::describing) + casting + behaving(story) + talking + (types - story).flatMap(::behaving) + placing

    /**
     * Makes [type] with its name and look alone.
     */
    private fun creating(type: BlockTypeDefinition): Invocation<*> = when (type) {
        is ActorTypeDefinition -> Invocation(
            CreateActorType,
            ActorTypeDefinition(name = type.name, description = type.description, shape = type.shape, color = type.color, width = type.width, height = type.height),
        )
        is ManagerTypeDefinition -> Invocation(CreateManagerType, ManagerTypeDefinition(name = type.name, description = type.description))
        else -> error("The Village has no ${type.name}.")
    }

    private fun describing(type: BlockTypeDefinition): List<Invocation<*>> = type.properties.map { Invocation(AddProperty, AddProperty.Input(type.name, it)) } +
        listOfNotNull(Invocation(SetManagerSaved, SetManagerSaved.Input(type.name, isSaved = true)).takeIf { (type as? ManagerTypeDefinition)?.isSaved == true }) + if (type is ActorTypeDefinition) {
        type.states.map { Invocation(AddState, AddState.Input(type.name, it)) } +
            type.carriedActors.map { Invocation(SetCarriedActor, SetCarriedActor.Input(type.name, it.state, it.name, it.actorType)) } +
            listOfNotNull(
                type.interacts?.let { Invocation(SetInteracts, SetInteracts.Input(type.name, interacts = true)) },
                Invocation(SetMovement, SetMovement.Input(type.name, staysInsideScene = type.staysInsideScene, isSolid = type.isSolid, sleepsFarAway = type.sleepsFarAway, staysBetweenScenes = type.staysBetweenScenes)).takeIf {
                    type.staysInsideScene || type.isSolid != null || type.sleepsFarAway != null || type.staysBetweenScenes != null
                },
            )
    } else {
        emptyList()
    }

    private val casting: List<Invocation<*>>
        get() = listOf(Invocation(CreateCastMember, CreateCastMember.Input(baker.name, baker.actorType, baker.title, baker.description))) +
            baker.values.map { Invocation(SetCastMemberValue, SetCastMemberValue.Input(baker.name, it.name, it)) }

    private val talking: Invocation<*>
        get() = Invocation(AddEvent, AddEvent.Input(Conversations.TYPE_NAME, bread.type, name = bread.name, otherActorType = bread.otherActorType, description = bread.description, blocks = bread.blocks))

    private fun behaving(type: BlockTypeDefinition): List<Invocation<*>> = type.events.flatMap { event ->
        listOfNotNull(
            Invocation(AddEvent, AddEvent.Input(type.name, event.type, key = event.key, timer = event.timer, state = event.state, name = event.name, blocks = event.blocks)),
            event.journal?.let { Invocation(SetBeatTexts, SetBeatTexts.Input(event.name.orEmpty(), event.description.orEmpty(), it)) },
        )
    } + (type as? ManagerTypeDefinition)?.texts.orEmpty().map { Invocation(AddText, AddText.Input(type.name, it)) }

    private val placing: List<Invocation<*>>
        get() = listOf(
            Invocation(SetSceneSettings, SetSceneSettings.Input(SCENE, x = 0f, y = 0f, width = WIDTH, height = HEIGHT, backgroundColor = 0xFF204030, fitsView = true)),
            Invocation(PlaceActors, PlaceActors.Input(SCENE, placements.map { (id, type, x, y) -> PlaceActors.Placement(type, x, y, id) })),
            Invocation(SetSceneSettings, SetSceneSettings.Input(BARN, x = 0f, y = 0f, width = WIDTH, height = HEIGHT, backgroundColor = 0xFF403020, fitsView = true)),
            Invocation(PlaceActors, PlaceActors.Input(BARN, listOf(PlaceActors.Placement("Sheep", 0f, -300f, "lamb"), PlaceActors.Placement("Player", 0f, 300f, "player")))),
            Invocation(
                SetActorsValues,
                SetActorsValues.Input(
                    SCENE,
                    placements.filter { it.type == MARKER }.map { ActorValueChanges(it.id, name = it.id) } +
                        placements.filter { it.workplace != null }.map { ActorValueChanges(it.id, properties = listOf(ActorValueChanges.PropertyValue("workplace", text = it.workplace))) },
                ),
            ),
        )

    /**
     * An Actor of the Scene, a Marker being named by its [id].
     */
    private data class Placed(val id: String, val type: String, val x: Float, val y: Float, val workplace: String? = null)

    private val placements = listOf(
        Placed("field", MARKER, -250f, -300f),
        Placed("well", MARKER, -250f, -100f),
        Placed(NORTH_GATE, MARKER, 600f, -300f),
        Placed(SOUTH_GATE, MARKER, 600f, 100f),
        Placed("wall", "Wall", 400f, -100f),
        Placed("farmhouse", "House", -450f, -300f),
        Placed("bakery", "House", -450f, -100f),
        Placed("door", "Door", 0f, 0f),
        Placed("farmer", "Villager", -650f, -300f, workplace = "field"),
        Placed("baker", "Baker", -650f, -100f),
        Placed("guard", "Guard", 600f, -300f),
        Placed("sheep", "Sheep", -400f, 300f),
        Placed("cat", "Cat", -600f, 0f),
        Placed("player", "Player", 0f, 300f),
    )

    /**
     * The Scene, which a project made from the template starts with, and its size.
     */
    const val SCENE = "main"

    /**
     * Where the player goes with B, and back from with V, as it is.
     */
    const val BARN = "barn"
    const val WIDTH = 1600f
    const val HEIGHT = 900f

    const val SIZE = 40f

    /**
     * How long an hour takes, long enough for every [villager] to be asleep at home for a while each night.
     */
    const val HOUR_SECONDS = 0.4f

    /**
     * How far from its workplace a [villager] works, how far the [guard] sees, how near the player scares the [sheep], and how
     * far off it then stays.
     */
    const val WORK_DISTANCE = 40f
    const val SIGHT_DISTANCE = 300f
    const val SCARE_DISTANCE = 150f
    const val SAFE_DISTANCE = 250f

    const val NORTH_GATE = "northGate"
    const val SOUTH_GATE = "southGate"

    const val CLOSED_COLOR = 0xFF8B4513
    const val OPEN_COLOR = 0xFF40C040
    private const val TEXT_COLOR = 0xFFF0F0F0
    private const val MARKER = "SceneMarker"
}
