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

import com.pandulapeter.kubrikoCreator.actors.GeneratedNames

/**
 * How the Actors of a Scene stand still once another was asked for, until that is there or couldn't be read. Its file is read beside the
 * frames, and Kubriko replaces the Actors on a thread of its own, so an Event that goes to a Scene as something is touched would run on
 * each frame until then, and cost a life each time.
 *
 * `GeneratedScenes` alone knows it, as the game's time when the Scene was asked for, and until when the Actors were added who leave,
 * since Kubriko tells them that they left only after those of the next Scene may have started. A class asks in whatever runs
 * on every frame: its update, its collisions, where it doesn't matter which of the two is held, so that one that stays when the Scene
 * changes isn't hit again either, what it offers one that interacts, and the keys, pointers, and gamepads a hand-written parent is told of.
 * Nothing is asked inside an Event, so all that began on that frame ends, those of other Actors included, and whatever isn't an update or
 * a collision is heard: keys, custom Events, the end of a conversation, being removed. An Actor of a Scene that couldn't be read is where
 * it was, as after a pause.
 *
 * It is a file of its own, as those of older versions that were changed by hand know nothing of it.
 */
internal object SceneHoldCode {
    const val NAME = GeneratedNames.SCENE_HOLD
    private const val FIELD = "_sceneHold"
    private const val IS_HELD_FUNCTION = "isHeld"
    private const val HELD_AT_FIELD = "_heldAt"
    private const val HELD_FOR_FIELD = "_heldForInNanoseconds"
    private const val LAST_FRAME_FIELD = "_lastHeldFrame"
    private const val FRAME_OVER_FIELD = "_isAskingFrameOver"
    private const val HELD_BEFORE_FIELD = "_heldBefore"

    /**
     * What a class whose Actors are held has, and does as they are added, updated, and touched by `other`.
     */
    const val FIELD_LINE = "    private var $FIELD: $NAME? = null"
    const val LOOKUP_LINE = "        $FIELD = $NAME.of(kubriko)"
    const val IS_HELD = "$FIELD?.$IS_HELD_FUNCTION(this) == true"
    const val UPDATE_GUARD = "        if (${StartsCode.IDLE_FIELD} || $IS_HELD) return"
    const val IS_COLLISION_HELD = "$FIELD?.$IS_HELD_FUNCTION(this, other) == true"

    /**
     * What `GeneratedScenes` runs as a Scene other than the first is asked for, and again as it takes the place of the last.
     */
    const val HOLD_FUNCTION = "_holdScene"

    /**
     * What it sets once a Scene couldn't be read, so that the Actors go on together, between two frames, by [RELEASE_CALL].
     */
    const val OVER_FIELD = "_isHoldOver"
    const val RELEASE_CALL = "if ($HELD_AT_FIELD >= 0) _releaseScene()"

    /**
     * What it runs once the next Scene takes the place of the last, after [HOLD_FUNCTION], since that one may not have been held.
     */
    const val ARRIVED_LINE = "$HELD_BEFORE_FIELD = metadataManager.totalRuntimeInMilliseconds"

    /**
     * What has another Actor restarting the Scene on the same frame be too late, even if it was read since.
     */
    const val IS_ASKED_NOW = "(!$OVER_FIELD && $HELD_AT_FIELD == metadataManager.totalRuntimeInMilliseconds)"

    /**
     * What it sets as a saved game's Scene is asked for, in which nobody stays.
     */
    const val NOBODY_STAYS_FIELD = "_isHoldingAll"
    private const val COLLIDABLE = "com.pandulapeter.kubriko.collision.Collidable"
    private const val LIMIT = "LONGEST_HOLD_IN_NANOSECONDS"
    private const val FRAME_LIMIT = "LONGEST_HELD_FRAME_IN_NANOSECONDS"

    /**
     * How long a Scene is held at most, in real time. A download that hangs can take minutes to fail, and the game goes on beside it. No
     * frame counts for more than a tenth of a second, nor any while the game is paused, as the time the
     * game spends in the background isn't the download's.
     */
    const val LIMIT_LINES = "        private const val $LIMIT = 10_000_000_000L\n        private const val $FRAME_LIMIT = 100_000_000L"

    fun generate(packageName: String) = GeneratedFile.withHeader(
        "",
        """
        |package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}
        |
        |import com.pandulapeter.kubriko.Kubriko
        |import com.pandulapeter.kubriko.actor.Actor
        |import com.pandulapeter.kubriko.helpers.extensions.get
        |
        |/**
        | * What has the Actors of a Scene stand still while the next one is on its way.
        | */
        |interface $NAME {
        |
        |    /**
        |     * Whether [actor], or the [other] one it touches, stands still now, so that it isn't updated and doesn't collide.
        |     */
        |    fun $IS_HELD_FUNCTION(actor: Actor, other: Actor? = null): Boolean
        |
        |    companion object {
        |
        |        /**
        |         * What holds the Actors of [kubriko], or null where nothing does: in a game wired by hand without what loads the Scenes, or where
        |         * that was changed by hand before it did.
        |         */
        |        fun of(kubriko: Kubriko): $NAME? = try {
        |            kubriko.get<${ScenesCodeGenerator.SCENES_NAME}>() as? $NAME
        |        } catch (_: IllegalStateException) {
        |            null
        |        }
        |    }
        |}
        |
        """.trimMargin(),
    )

    /**
     * `GeneratedScenes`' members.
     *
     * @param isSaving Whether the game saves its progress ([SavingCode]).
     * @param hasStaying Whether Actors may stay when the Scene changes ([SceneStayingCode]), who aren't held.
     * @param hasCollidingStaying Whether any of those collides, who is: moving on, it would go through what it no longer touches.
     */
    fun scenesMembers(isSaving: Boolean, hasStaying: Boolean, hasCollidingStaying: Boolean) = """
            |
            |
            |    /**
            |     * The game's time as the next Scene was asked for, or -1 while nobody is held, and how long they have been, up to the last frame.
            |     */
            |    @Volatile
            |    private var $HELD_AT_FIELD = -1L
            |    private var $HELD_FOR_FIELD = 0L
            |    private var $LAST_FRAME_FIELD = kotlin.time.TimeSource.Monotonic.markNow()
            |
            |    /**
            |     * Whether the frame it was asked for on is over, which the game's time doesn't tell where the next one takes no time.
            |     */
            |    @Volatile
            |    private var $FRAME_OVER_FIELD = false
            |
            |    /**
            |     * Those held were added before this time of the game's: anybody until that Scene is there, and then those of the last one, whom
            |     * Kubriko may only be about to tell that they left.
            |     */
            |    @Volatile
            |    private var $HELD_BEFORE_FIELD = Long.MAX_VALUE
            |
            |    /**
            |     * Whether the Scene on its way couldn't be read, so that the one shown goes on from the next frame.
            |     */
            |    @Volatile
            |    private var $OVER_FIELD = false
            |${if (isSaving && hasStaying) nobodyStaysMember() else ""}
            |    /**
            |     * Whether [actor] or [other] stands still, another Scene having been asked for on an earlier frame.
            |     */
            |    override fun $IS_HELD_FUNCTION(actor: Actor, other: Actor?): Boolean {
            |        // Another thread may end it meanwhile.
            |        val heldAt = $HELD_AT_FIELD
            |        return heldAt >= 0 && ($FRAME_OVER_FIELD || metadataManager.totalRuntimeInMilliseconds != heldAt) && (_standsStill(actor) || (other != null && _standsStill(other)))
            |    }
            |
            |    /**
            |     * Whether [actor] leaves with its Scene${if (hasCollidingStaying) ", or stays and collides, and so waits until the next one is settled" else ""}.
            |     */
            |    private fun _standsStill(actor: Actor): Boolean {
            |${if (hasStaying) "        if (${if (isSaving) "!$NOBODY_STAYS_FIELD && " else ""}${SceneStayingCode.stays("actor")}) return ${if (hasCollidingStaying) "actor is $COLLIDABLE" else "false"}\n" else ""}        return if (actor is ${StartsCode.INTERFACE}) actor.${StartsCode.ADDED_AT_FIELD} < $HELD_BEFORE_FIELD else $HELD_BEFORE_FIELD == Long.MAX_VALUE
            |    }
            |
            |    /**
            |     * Holds the Scene shown from the next frame on, unless it is held.
            |     */
            |    private fun $HOLD_FUNCTION() {
            |        if ($HELD_AT_FIELD >= 0 && $HELD_BEFORE_FIELD == Long.MAX_VALUE) return
            |        $HELD_BEFORE_FIELD = Long.MAX_VALUE
            |        $HELD_FOR_FIELD = 0L
            |        $LAST_FRAME_FIELD = kotlin.time.TimeSource.Monotonic.markNow()
            |        $FRAME_OVER_FIELD = false
            |        $HELD_AT_FIELD = metadataManager.totalRuntimeInMilliseconds
            |    }
            |
            |    /**
            |     * Runs on every frame of that, after the Actors, and ends it once nobody of the last Scene is left, or lets it go on if the next one couldn't be read, or isn't after so long.
            |     */
            |    private fun _releaseScene() = _withLoadLock {
            |        val isOver = $OVER_FIELD || ($HELD_BEFORE_FIELD != Long.MAX_VALUE && ${SceneLoadingCode.SCENE_SETTLED_FIELD})
            |        if (stateManager.isRunning.value) $HELD_FOR_FIELD += $LAST_FRAME_FIELD.elapsedNow().inWholeNanoseconds.coerceAtMost($FRAME_LIMIT)
            |        $LAST_FRAME_FIELD = kotlin.time.TimeSource.Monotonic.markNow()
            |        $FRAME_OVER_FIELD = true
            |        if (isOver || $HELD_FOR_FIELD >= $LIMIT) $HELD_AT_FIELD = -1L
            |        $OVER_FIELD = false
            |    }
    """.trimMargin()

    private fun nobodyStaysMember() = """
            |
            |    /**
            |     * Whether the Scene on its way is a saved game's, in which nobody stays.
            |     */
            |    @Volatile
            |    private var $NOBODY_STAYS_FIELD = false
            |
    """.trimMargin()
}
