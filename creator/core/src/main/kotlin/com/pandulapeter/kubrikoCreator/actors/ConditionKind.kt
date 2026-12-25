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
 * The kinds of condition an if Block can check, in the order the editor offers them.
 */
public enum class ConditionKind(
    public val createDefault: () -> ConditionDefinition,
    internal val needsActor: Boolean = false,
    /** Whether a Manager type's text can be shown only while one holds ([ScreenTextDefinition.isShownWhenAllowed]). */
    public val isAvailableForTexts: Boolean = false,
) {
    NUMBER({ ConditionDefinition.Number() }, isAvailableForTexts = true),
    TEXT({ ConditionDefinition.Text() }, isAvailableForTexts = true),
    TOGGLE({ ConditionDefinition.Toggle() }, isAvailableForTexts = true),
    NUMBER_LIST({ ConditionDefinition.NumberList() }, isAvailableForTexts = true),
    TEXT_LIST({ ConditionDefinition.TextList() }, isAvailableForTexts = true),
    LIST_COUNT({ ConditionDefinition.ListCount() }, isAvailableForTexts = true),
    KEY_HELD({ ConditionDefinition.KeyHeld() }),
    VELOCITY({ ConditionDefinition.Velocity() }, needsActor = true),
    ACTOR_COUNT({ ConditionDefinition.ActorCount() }),
    DISTANCE({ ConditionDefinition.Distance() }, needsActor = true),
    CAN_SEE({ ConditionDefinition.CanSee() }, needsActor = true),
    COMPARE({ ConditionDefinition.Compare() }),
    CHANCE({ ConditionDefinition.Chance() }),
    PAUSED({ ConditionDefinition.Paused() }),
    LOST_ACTOR({ ConditionDefinition.LostActor() }, needsActor = true),
    RESULT({ ConditionDefinition.Result() }),
    IN_STATE({ ConditionDefinition.InState() }, needsActor = true),
    CAST_MEMBER({ ConditionDefinition.CastMember() }),
    CONVERSATION({ ConditionDefinition.Conversation() }),
    BEAT({ ConditionDefinition.Beat() }),
    SAVED_GAME({ ConditionDefinition.SavedGame() }),
    COMBINED({ ConditionDefinition.Combined() }, isAvailableForTexts = true);

    public fun isAvailableIn(kind: BlockTypeKind): Boolean = !needsActor || kind == BlockTypeKind.ACTOR

    public companion object {

        public fun of(condition: ConditionDefinition): ConditionKind = when (condition) {
            is ConditionDefinition.Number -> NUMBER
            is ConditionDefinition.Text -> TEXT
            is ConditionDefinition.Toggle -> TOGGLE
            is ConditionDefinition.NumberList -> NUMBER_LIST
            is ConditionDefinition.TextList -> TEXT_LIST
            is ConditionDefinition.ListCount -> LIST_COUNT
            is ConditionDefinition.KeyHeld -> KEY_HELD
            is ConditionDefinition.Velocity -> VELOCITY
            is ConditionDefinition.ActorCount -> ACTOR_COUNT
            is ConditionDefinition.Distance -> DISTANCE
            is ConditionDefinition.CanSee -> CAN_SEE
            is ConditionDefinition.Compare -> COMPARE
            is ConditionDefinition.Chance -> CHANCE
            is ConditionDefinition.Paused -> PAUSED
            is ConditionDefinition.LostActor -> LOST_ACTOR
            is ConditionDefinition.Result -> RESULT
            is ConditionDefinition.InState -> IN_STATE
            is ConditionDefinition.CastMember -> CAST_MEMBER
            is ConditionDefinition.Conversation -> CONVERSATION
            is ConditionDefinition.Beat -> BEAT
            is ConditionDefinition.SavedGame -> SAVED_GAME
            is ConditionDefinition.Combined -> COMBINED
        }
    }
}
