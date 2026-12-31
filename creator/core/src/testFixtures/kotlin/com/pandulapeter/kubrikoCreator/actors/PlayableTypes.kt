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
 * The types of the project the behavior tests play ([PlayableProject]), each subject's in an object of its own, named for
 * the subject. A type takes what makes it act from its Properties, which a test sets on the Actor between frames, and
 * shows what it did by its state, its place, and the Properties its Blocks change.
 */
object PlayableTypes {

    /**
     * Every type of every subject, as the project has them: Actor and Manager types share one namespace, so no two
     * subjects name a type alike.
     */
    val all: List<BlockTypeDefinition> = StatesAndRulesTypes.all + FrameTimeTypes.all + ScenesTypes.all + TakingTimeTypes.all + WatchingTypes.all +
        MovingSensingAndInteractingTypes.all + EventsAndValuesTypes.all + SolidTypes.all + GoingAroundTypes.all + SleepingTypes.all + GivenOtherTypes.all + StayingTypes.all + CreatedTypes.all + CastTypes.all + ConversationTypes.all + StorylineTypes.all + SavingTypes.all + OrderTypes.all + SceneEndTypes.all

    /**
     * Every custom Event of every subject.
     */
    val customEvents: List<CustomEventDefinition> = ScenesTypes.customEvents + MovingSensingAndInteractingTypes.customEvents + EventsAndValuesTypes.customEvents + SleepingTypes.customEvents + CastTypes.customEvents + StorylineTypes.customEvents + OrderTypes.customEvents + SceneEndTypes.customEvents
}
