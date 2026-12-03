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
 * The palette of Blocks, in the order the editor offers them, with every fact that is the same for each Block of a kind.
 *
 * @param managerTypeProblem Why a Manager type can't have the Block, if it moves or removes the Actor (or runs its parent's
 *   Event), which a Manager type doesn't have; set exactly when the Block [needsActor].
 * @param onlyIn The only Event the Block works in, if it needs what only that Event knows: which edge was touched.
 * @param needsOther Whether the Block works only where there is another Actor ([BlockScope.otherActor]), which the Event or
 *   a With Actors section around the Block gives it.
 * @param misplacedComment The comment the Block's code becomes anywhere else; set exactly when [onlyIn] or [needsOther] is.
 * @param otherEventProblem Why the Block can't be anywhere else; set exactly when [onlyIn] or [needsOther] is.
 */
public enum class BlockKind(
    public val createDefault: () -> BlockDefinition,
    public val managerTypeProblem: PlacementProblem? = null,
    public val onlyIn: EventType? = null,
    public val needsOther: Boolean = false,
    internal val misplacedComment: String? = null,
    public val otherEventProblem: PlacementProblem? = null,
) {

    SET_VELOCITY({ BlockDefinition.SetVelocity(x = NumberValue.Fixed(200f)) }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
    ADD_TO_VELOCITY({ BlockDefinition.AddToVelocity(x = NumberValue.Fixed(50f)) }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
    MOVE_IN_DIRECTION({ BlockDefinition.MoveInDirection() }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
    MOVE_WITH_KEYS({ BlockDefinition.MoveWithKeys() }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE, onlyIn = EventType.EVERY_FRAME, misplacedComment = "// Move with keys only works in an every frame Event.", otherEventProblem = PlacementProblem.BLOCK_MOVE_WITH_KEYS_OUTSIDE_EVERY_FRAME),
    STOP({ BlockDefinition.Stop }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
    RUN_PARENT_EVENT({ BlockDefinition.RunParentEvent }, managerTypeProblem = PlacementProblem.BLOCK_RUN_PARENT_EVENT_IN_MANAGER_TYPE),
    JUMP_TO({ BlockDefinition.JumpTo() }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
    BOUNCE_OFF_EDGE({ BlockDefinition.BounceOffEdge }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE, onlyIn = EventType.EDGE_TOUCHED, misplacedComment = "// Bounce off the edge only works in an edge Event.", otherEventProblem = PlacementProblem.BLOCK_BOUNCE_OFF_EDGE_OUTSIDE_EDGE_TOUCHED),
    REMOVE_SELF({ BlockDefinition.RemoveSelf }, managerTypeProblem = PlacementProblem.BLOCK_REMOVE_SELF_IN_MANAGER_TYPE),
    BOUNCE_OFF_OTHER({ BlockDefinition.BounceOffOther }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE, needsOther = true, misplacedComment = "// Bounce off it only works where there is another Actor.", otherEventProblem = PlacementProblem.BLOCK_BOUNCE_OFF_OTHER_WITHOUT_OTHER),
    REMOVE_OTHER({ BlockDefinition.RemoveOther }, needsOther = true, misplacedComment = "// Remove the other Actor only works where there is another Actor.", otherEventProblem = PlacementProblem.BLOCK_REMOVE_OTHER_WITHOUT_OTHER),
    SET_NUMBER({ BlockDefinition.SetNumber() }),
    CHANGE_NUMBER({ BlockDefinition.ChangeNumber() }),
    SET_TEXT({ BlockDefinition.SetText() }),
    SET_TOGGLE({ BlockDefinition.SetToggle() }),
    SET_COLOR_PROPERTY({ BlockDefinition.SetColorProperty() }),
    ADD_ACTOR({ BlockDefinition.AddActor() }),
    MOVE_TOWARDS_NEAREST({ BlockDefinition.MoveTowardsNearest() }, managerTypeProblem = PlacementProblem.BLOCK_MOVEMENT_IN_MANAGER_TYPE),
    START_TIMER({ BlockDefinition.StartTimer() }),
    STOP_TIMER({ BlockDefinition.StopTimer() }),
    GO_TO_SCENE({ BlockDefinition.GoToScene() }),
    RESTART_SCENE({ BlockDefinition.RestartScene }),
    PAUSE_GAME({ BlockDefinition.PauseGame() }),
    PLAY_SOUND({ BlockDefinition.PlaySound() }),
    PLAY_MUSIC({ BlockDefinition.PlayMusic() }),
    STOP_MUSIC({ BlockDefinition.StopMusic }),
    FOLLOW_WITH_CAMERA({ BlockDefinition.FollowWithCamera }, managerTypeProblem = PlacementProblem.BLOCK_FOLLOW_WITH_CAMERA_IN_MANAGER_TYPE),
    MOVE_CAMERA({ BlockDefinition.MoveCamera() }),
    SHAKE_CAMERA({ BlockDefinition.ShakeCamera() }),
    ZOOM_CAMERA({ BlockDefinition.ZoomCamera() }),
    SET_FRAME({ BlockDefinition.SetFrame() }, managerTypeProblem = PlacementProblem.BLOCK_ANIMATION_IN_MANAGER_TYPE),
    SET_ANIMATION({ BlockDefinition.SetAnimation() }, managerTypeProblem = PlacementProblem.BLOCK_ANIMATION_IN_MANAGER_TYPE),
    SET_COLOR({ BlockDefinition.SetColor() }, managerTypeProblem = PlacementProblem.BLOCK_APPEARANCE_IN_MANAGER_TYPE),
    SET_OPACITY({ BlockDefinition.SetOpacity() }, managerTypeProblem = PlacementProblem.BLOCK_APPEARANCE_IN_MANAGER_TYPE),
    CHANGE_OPACITY({ BlockDefinition.ChangeOpacity() }, managerTypeProblem = PlacementProblem.BLOCK_APPEARANCE_IN_MANAGER_TYPE),
    SET_SIZE({ BlockDefinition.SetSize() }, managerTypeProblem = PlacementProblem.BLOCK_SIZE_IN_MANAGER_TYPE),
    SET_SCALE({ BlockDefinition.SetScale() }, managerTypeProblem = PlacementProblem.BLOCK_SIZE_IN_MANAGER_TYPE),
    CHANGE_SCALE({ BlockDefinition.ChangeScale() }, managerTypeProblem = PlacementProblem.BLOCK_SIZE_IN_MANAGER_TYPE),
    ANIMATE({ BlockDefinition.Animate() }, managerTypeProblem = PlacementProblem.BLOCK_ANIMATE_IN_MANAGER_TYPE),
    IF({ BlockDefinition.If() }),
    ELSE({ BlockDefinition.Else }),
    REPEAT({ BlockDefinition.Repeat() }),
    WITH_ACTORS({ BlockDefinition.WithActors() }),
    END({ BlockDefinition.End }),
    CALL_BLOCK({ BlockDefinition.CallBlock() }),
    SEND_EVENT({ BlockDefinition.SendEvent() }),
    RESULT_NUMBER({ BlockDefinition.ResultNumber() }, onlyIn = EventType.CUSTOM_BLOCK, misplacedComment = RESULT_OUTSIDE_CUSTOM_BLOCK, otherEventProblem = PlacementProblem.BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK),
    RESULT_TEXT({ BlockDefinition.ResultText() }, onlyIn = EventType.CUSTOM_BLOCK, misplacedComment = RESULT_OUTSIDE_CUSTOM_BLOCK, otherEventProblem = PlacementProblem.BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK),
    RESULT_TOGGLE({ BlockDefinition.ResultToggle() }, onlyIn = EventType.CUSTOM_BLOCK, misplacedComment = RESULT_OUTSIDE_CUSTOM_BLOCK, otherEventProblem = PlacementProblem.BLOCK_RESULT_OUTSIDE_CUSTOM_BLOCK),
    LOG({ BlockDefinition.Log() }),
    KOTLIN({ BlockDefinition.Kotlin() });

    /**
     * Whether the Block needs the Actor, which a Manager type doesn't have.
     */
    public val needsActor: Boolean get() = managerTypeProblem != null

    init {
        val worksEverywhere = onlyIn == null && !needsOther
        require(worksEverywhere == (misplacedComment == null) && worksEverywhere == (otherEventProblem == null)) {
            "$name needs misplacedComment and otherEventProblem with onlyIn or needsOther, or none of them."
        }
    }

    /**
     * Whether an Event of [eventType] of a type of [kind] can have this Block, one that [needsOther] only where the Event
     * [hasOther]: an Event without another Actor has one only in its With Actors sections. Some Blocks need what only one
     * Event knows: which edge was touched. Those that move or remove the Actor need one, so a Manager doesn't have them.
     */
    public fun isAvailableIn(eventType: EventType, kind: BlockTypeKind, hasOther: Boolean): Boolean =
        !(needsActor && kind != BlockTypeKind.ACTOR) && (onlyIn == null || onlyIn == eventType) && (!needsOther || hasOther)

    public companion object {

        public fun of(block: BlockDefinition): BlockKind = when (block) {
            is BlockDefinition.SetVelocity -> SET_VELOCITY
            is BlockDefinition.AddToVelocity -> ADD_TO_VELOCITY
            is BlockDefinition.MoveInDirection -> MOVE_IN_DIRECTION
            is BlockDefinition.MoveWithKeys -> MOVE_WITH_KEYS
            BlockDefinition.Stop -> STOP
            BlockDefinition.RunParentEvent -> RUN_PARENT_EVENT
            is BlockDefinition.JumpTo -> JUMP_TO
            BlockDefinition.BounceOffEdge -> BOUNCE_OFF_EDGE
            BlockDefinition.RemoveSelf -> REMOVE_SELF
            BlockDefinition.BounceOffOther -> BOUNCE_OFF_OTHER
            BlockDefinition.RemoveOther -> REMOVE_OTHER
            is BlockDefinition.SetNumber -> SET_NUMBER
            is BlockDefinition.ChangeNumber -> CHANGE_NUMBER
            is BlockDefinition.SetText -> SET_TEXT
            is BlockDefinition.SetToggle -> SET_TOGGLE
            is BlockDefinition.SetColorProperty -> SET_COLOR_PROPERTY
            is BlockDefinition.AddActor -> ADD_ACTOR
            is BlockDefinition.MoveTowardsNearest -> MOVE_TOWARDS_NEAREST
            is BlockDefinition.StartTimer -> START_TIMER
            is BlockDefinition.StopTimer -> STOP_TIMER
            is BlockDefinition.GoToScene -> GO_TO_SCENE
            BlockDefinition.RestartScene -> RESTART_SCENE
            is BlockDefinition.PauseGame -> PAUSE_GAME
            is BlockDefinition.PlaySound -> PLAY_SOUND
            is BlockDefinition.PlayMusic -> PLAY_MUSIC
            BlockDefinition.StopMusic -> STOP_MUSIC
            BlockDefinition.FollowWithCamera -> FOLLOW_WITH_CAMERA
            is BlockDefinition.MoveCamera -> MOVE_CAMERA
            is BlockDefinition.ShakeCamera -> SHAKE_CAMERA
            is BlockDefinition.ZoomCamera -> ZOOM_CAMERA
            is BlockDefinition.SetFrame -> SET_FRAME
            is BlockDefinition.SetAnimation -> SET_ANIMATION
            is BlockDefinition.SetColor -> SET_COLOR
            is BlockDefinition.SetOpacity -> SET_OPACITY
            is BlockDefinition.ChangeOpacity -> CHANGE_OPACITY
            is BlockDefinition.SetSize -> SET_SIZE
            is BlockDefinition.SetScale -> SET_SCALE
            is BlockDefinition.ChangeScale -> CHANGE_SCALE
            is BlockDefinition.Animate -> ANIMATE
            is BlockDefinition.If -> IF
            BlockDefinition.Else -> ELSE
            is BlockDefinition.Repeat -> REPEAT
            is BlockDefinition.WithActors -> WITH_ACTORS
            BlockDefinition.End -> END
            is BlockDefinition.CallBlock -> CALL_BLOCK
            is BlockDefinition.SendEvent -> SEND_EVENT
            is BlockDefinition.ResultNumber -> RESULT_NUMBER
            is BlockDefinition.ResultText -> RESULT_TEXT
            is BlockDefinition.ResultToggle -> RESULT_TOGGLE
            is BlockDefinition.Log -> LOG
            is BlockDefinition.Kotlin -> KOTLIN
        }
    }
}

private const val RESULT_OUTSIDE_CUSTOM_BLOCK = "// A Result Block only works in a custom Block with a result of its kind."
