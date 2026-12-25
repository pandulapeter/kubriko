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
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A Block about the one saved game, all on the next frame. A saved game keeps the Scene, where each storyline is, the Properties of
 * the storylines and of the Manager types that are saved ([ManagerTypeDefinition.isSaved]), and the cast.
 */
@Serializable
public sealed interface SavingBlock : BlockDefinition {

    @Serializable
    @SerialName("saveGame")
    @Description("Saves the game over the last saved one: the Scene, how far each storyline is, the Properties of storylines and of Manager types whose isSaved is true, and of each member of the cast whether it is gone for good, where it is, and its Properties. No other Actor is saved, so a player whose place matters is a member of the cast. A game with a loadGame Block also saves by itself whenever a beat is over.")
    public data object SaveGame : SavingBlock

    @Serializable
    @SerialName("loadGame")
    @Description("Goes back to the saved game, with its Scene as it is placed but for the cast. Every storyline starts the beat it was at over. Does nothing without a saved game.")
    public data object LoadGame : SavingBlock

    @Serializable
    @SerialName("startNewGame")
    @Description("Starts the game over in a Scene: storylines are before their first beat, nobody of the cast is gone, and the Properties a saved game keeps are at their initial values. The saved game stays until the next one is saved over it.")
    public data class StartNewGame(
        @Description("The Scene.")
        @SerialName("scene") val scene: SceneValue = SceneValue.Fixed(""),
    ) : SavingBlock
}
