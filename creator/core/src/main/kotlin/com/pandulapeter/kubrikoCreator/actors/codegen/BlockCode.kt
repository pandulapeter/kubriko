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

/**
 * The statements of Blocks, and what the class they are generated into has to declare and import for them.
 *
 * @param imports The fully qualified names the [lines] use directly.
 * @param managers The other Manager types whose fields the [lines] use.
 */
internal data class BlockCode(
    val lines: List<String>,
    val needs: Set<BlockNeed> = emptySet(),
    val imports: Set<String> = emptySet(),
    val managers: Set<String> = emptySet(),
) {
    operator fun plus(other: BlockCode) = BlockCode(
        lines = lines + other.lines,
        needs = needs + other.needs,
        imports = imports + other.imports,
        managers = managers + other.managers,
    )

    fun indented(depth: Int) = if (depth == 0) this else copy(lines = lines.map { BlockCodeGenerator.INDENT.repeat(depth) + it })

    companion object {

        val NONE = BlockCode(emptyList())
    }
}

/**
 * A member the class Blocks are generated into has to declare for them. How it is declared differs per kind of class, so
 * each generator declares them itself.
 */
internal enum class BlockNeed {
    /** The velocity field, and the `Dynamic` Trait that moves the Actor by it. */
    MOVEMENT,
    ACTOR_MANAGER,
    VIEWPORT_MANAGER,
    KEYBOARD_INPUT_MANAGER,
    STATE_MANAGER,

    /** The generated Manager that keeps the Actors of each class Blocks look for ([ActorListsCode]). */
    ACTOR_LISTS,

    /** The generated Manager that knows which Actor is which member of the cast ([CastCode]). */
    CAST,

    /** The generated Manager that holds the conversations ([ConversationsCode]). */
    CONVERSATIONS,

    /** The generated Manager that saves and loads the game ([SavingCode]). */
    PROGRESS,

    /** The function narrowing the Scene's Actors to those of a type called by a name ([ActorTypeValueCode]). */
    ACTORS_OF_TYPE,

    /** The generated Manager that loads Scenes. */
    SCENES,

    /** The generated Manager that plays sounds and music. */
    AUDIO,

    /** The function that turns a number into text without its ".0". */
    NUMBER_TEXT,

    /** The function that bounces the Actor off another one. */
    BOUNCE_OFF,

    /** The edges the Actor's last move reached past ([SceneBoundsCode]), for Blocks outside its edge Event, which is handed them. */
    TOUCHED_EDGES,

    /** The function that turns a direction and a speed into a velocity. */
    DIRECTION,

    /** The function that turns the arrow keys or WASD held into a velocity. */
    STEERING,

    /** What plays the frames of the Actor's sprite, which [ActorTypeFeatures.isAnimated] declares. */
    ANIMATION,

    /** The function that shows a frame of the Actor's sprite. */
    FRAME,

    /**
     * What an Actor using the camera Blocks tells `GeneratedScenes` ([CameraCode]): the Scene it was added in, which it
     * moves the camera only while it is shown, and once it is removed, which stops the camera following it.
     */
    CAMERA,

    /** What plays the Animate Blocks of the scale ([AnimateCode]). */
    SCALE_TWEEN,

    /** The function that sets the Actor's size, keeping its pivot in place ([SizeCode]). */
    SIZE,

    /** The function that sets the Actor's scale ([SizeCode]). */
    SCALE,

    /** What plays the Animate Blocks of the opacity ([AnimateCode]). */
    OPACITY_TWEEN,

    /** What plays the Animate Blocks of the color ([AnimateCode]). */
    COLOR_TWEEN,

    /** What plays the Animate Blocks of the position ([AnimateCode]). */
    POSITION_TWEEN,

    /** What tells if Blocks when to check their conditions again ([CheckCadenceCode]). */
    CHECK_CLOCK,

    /** The functions measuring from the Actor to other Actors ([SensingCode]). */
    SENSING,

    /** The movement step the Blocks walking the Actor to a place share ([MovingCode]). */
    WALKING,

    /** The movement step the Blocks keeping the Actor at a distance from a place share ([MovingCode]). */
    KEEPING_DISTANCE,

    /** The step turning the Actor towards a place ([MovingCode]). */
    TURNING,

    /** Where the Actor was when it was added ([MovingCode]). */
    START_PLACE,

    /** Whether the last moving Block going after an Actor ended because the Actor was gone ([MovingCode]). */
    LOST_ACTOR,

    /** The Scene the Actor was added in, which the custom Events it queues are stamped with ([CustomEventDelivery]). */
    SCENE_STAMP,
}
