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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/**
 * A block-built Actor type, as stored in `.kubriko/actors/<name>.json`. Kubriko Creator generates a Kotlin class from it.
 *
 * What its Actors look like is null where it takes its parent's, or the [ActorAppearance] every type starts with:
 * [ActorTypeFamily.appearanceOf] works out the whole of it. So is whether they are solid ([ActorTypeFamily.isSolid]),
 * sleep ([ActorTypeFamily.sleepsFarAway]), and stay when the Scene changes ([ActorTypeFamily.staysBetweenScenes]).
 *
 * @param name The Actor type's name, which is also its Kotlin class name and its Scene type ID.
 * @param color The Actor's color as `0xAARRGGBB`, stored as `"#RRGGBB"` ([HexColorSerializer]).
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@Description("A block-built Actor type: how its Actors look, and the Events they react to with Blocks.")
public data class ActorTypeDefinition(
    @Description("The name of the Actor type, and of its generated Kotlin class: an uppercase letter, then letters and numbers.")
    @SerialName("name") override val name: String,
    @Description("What the Actor type is for in the game, in one short line (\"the ball the player bounces off the paddle\"), or none.")
    @SerialName("description") override val description: String? = null,
    @Description("The Actor type it inherits from, like GameMaker's parent objects: it gets the parent's Properties and Events (an Event of its own of the same kind replaces the parent's), and the parent stands for it in collision Events and other Blocks. Or one of the project's own Kotlin classes, by its full name (game.Walker), which the generated class extends. None for no parent.")
    @SerialName("parent") override val parent: String? = null,
    @Description("Whether it is only there for other Actor types to inherit from, with no Actors of its own.")
    @SerialName("isOnlyParent") val isOnlyParent: Boolean = false,
    @Description("The shape its Actors are drawn as, and of their collision mask. Like the sprite, color, tint, and size, the parent's when left out.")
    @SerialName("shape") val shape: ActorShape? = null,
    @Description("The image its Actors are drawn as instead of the shape, by its path from composeResources (drawable/ball.png), or an empty text to draw the shape. The shape is still the collision mask's.")
    @SerialName("sprite") val sprite: String? = null,
    @Description("The color its Actors are drawn with, as #RRGGBB, or #AARRGGBB when it isn't opaque.")
    @SerialName("color") @Serializable(with = HexColorSerializer::class) val color: Long? = null,
    @Description("Whether its sprite is drawn tinted with its color (multiplied by it, so white leaves it as it is). Its shape is always drawn in its color.")
    @SerialName("tintsSprite") val tintsSprite: Boolean? = null,
    @Description("The width of a newly placed Actor, in scene units.")
    @SerialName("width") val width: Float? = null,
    @Description("The height of a newly placed Actor, in scene units.")
    @SerialName("height") val height: Float? = null,
    @Description(STAYS_INSIDE_SCENE_DESCRIPTION)
    @SerialName("staysInsideScene") val staysInsideScene: Boolean = false,
    @Description(IS_SOLID_DESCRIPTION)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("isSolid") val isSolid: Boolean? = null,
    @Description(SLEEPS_FAR_AWAY_DESCRIPTION)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("sleepsFarAway") val sleepsFarAway: Boolean? = null,
    @Description(STAYS_BETWEEN_SCENES_DESCRIPTION)
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("staysBetweenScenes") val staysBetweenScenes: Boolean? = null,
    @Description("The values each of its Actors keeps, like a score, which Blocks can change.")
    @SerialName("properties") override val properties: List<PropertyDefinition> = emptyList(),
    @Description("The states its Actors can be in, one at a time, each a name like fleeing (a letter, then letters and digits, starting lowercase), in order: an Actor starts in the first of its family line's, its parent's coming before its own. Events can be limited to one, a switchState Block changes it, and an inState condition checks it.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("states") val states: List<String> = emptyList(),
    @Description("The Actors its states carry, at most one per state.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("carriedActors") val carriedActors: List<CarriedActor> = emptyList(),
    @Description("Set to make it the Actor type that interacts with what Actors offer (offerInteraction); left out otherwise.")
    @EncodeDefault(EncodeDefault.Mode.NEVER)
    @SerialName("interacts") val interacts: Interactor? = null,
    @Description("The Events its Actors react to, in order. Each runs its Blocks in order.")
    @SerialName("events") override val events: List<EventDefinition> = emptyList(),
    @Transient override val folder: String = "",
) : BlockTypeDefinition {
    override val kind: BlockTypeKind get() = BlockTypeKind.ACTOR

    override fun withName(name: String): ActorTypeDefinition = copy(name = name)

    override fun withDescription(description: String?): ActorTypeDefinition = copy(description = description)

    override fun withFolder(folder: String): ActorTypeDefinition = copy(folder = folder)

    override fun withParent(parent: String?): ActorTypeDefinition = copy(parent = parent)

    /**
     * The Actor type it inherits from, rather than a hand-written class.
     */
    public val parentType: String? get() = parent?.takeUnless(KotlinParent::isNamedBy)

    /**
     * This type drawn as its shape, whatever its parent is drawn as.
     */
    public fun withoutSprite(): ActorTypeDefinition = copy(sprite = if (parentType == null) null else "")

    override fun withProperties(properties: List<PropertyDefinition>): ActorTypeDefinition = copy(properties = properties)

    override fun withEvents(events: List<EventDefinition>): ActorTypeDefinition = copy(events = events)

    public companion object {

        /**
         * What [staysInsideScene] means, for every tool schema that sets it.
         */
        public const val STAYS_INSIDE_SCENE_DESCRIPTION: String = "Whether its Actors are pushed back inside the Scene's bounds whenever they reach past an edge, rather than moving on past it."

        /**
         * What [isSolid] means, for every tool schema that sets it.
         */
        public const val IS_SOLID_DESCRIPTION: String = "Whether its Actors and those of other solid types never move into each other: a moving one stops at the others and slides along them, running both collision Events, and those that overlap anyway are pushed apart. Types that aren't solid pass through. The parent's when left out, and off without one."

        /**
         * What [sleepsFarAway] means, for every tool schema that sets it.
         */
        public const val SLEEPS_FAR_AWAY_DESCRIPTION: String = "Whether its Actors sleep while they are more than half a screen away from what the camera shows, for games with many Actors in large Scenes. Asleep, one does nothing (no movement, Events, rules, routines, or Timers) except for the custom Events it is sent, and is offered to no one. It goes on from where it stopped once it is near again, the time it slept not counting. Other Actors still find, count, and collide with it. The parent's when left out, and off without one."

        /**
         * What [staysBetweenScenes] means, for every tool schema that sets it.
         */
        public const val STAYS_BETWEEN_SCENES_DESCRIPTION: String = "Whether its Actors stay when the game goes to another Scene or restarts one, like GameMaker's persistent objects: they keep their place, Properties, state, routines, and Timers, and the camera keeps following them. A Scene's own Actors of the type are left out while one stays, but for other members of the cast, so every Scene can place the player. One that is solid, in a collision Event on either side, or extends a Kotlin class with a collision mask of its own, or is of the family of one that is, stands still while that Scene is read. A remove Block still removes them. A loaded game has only those that are members of the cast. The parent's when left out, and off without one."
    }
}
