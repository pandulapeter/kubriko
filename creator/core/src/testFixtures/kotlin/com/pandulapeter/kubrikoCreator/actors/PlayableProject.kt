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

import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import java.io.File

/**
 * The project of [PlayableTypes], which the behavior tests play (`:creator:fixture-playable` compiles it, and
 * `:creator:scene-runtime`'s tests tick its classes): unlike [EveryBlockProject]'s, each of its types does one thing a
 * test can tell happened, its Scenes
 * ([ScenesTypes.scenes], [StayingTypes.scenes], [CastTypes.scenes], [ConversationTypes.scenes], [SavingTypes.scenes]) are where a game reads them, and it has a hand-written file ([PlayableKotlin]).
 */
object PlayableProject {
    const val PACKAGE_NAME = "com.example.playable"

    /**
     * Creates the project in [directory], which holds no project yet, and generates its code.
     */
    fun create(directory: File): BlockTypeStore {
        val store = FixtureProjectWriter.openProject(directory, PACKAGE_NAME)
        (ScenesTypes.scenes + StorylineTypes.scenes + StayingTypes.scenes + CastTypes.scenes + ConversationTypes.scenes + SavingTypes.scenes + OrderTypes.scenes + SceneEndTypes.scenes).forEach { (name, actors) ->
            File(directory, "src/commonMain/composeResources/${ScenesCodeGenerator.SCENE_DIRECTORY}/$name.json").apply { parentFile.mkdirs() }.writeText(SceneDocument.format(actors))
        }
        File(directory, PlayableKotlin.PATH).apply { parentFile.mkdirs() }.writeText(PlayableKotlin.text)
        PlayableTypes.all.forEach(store::save)
        PlayableTypes.customEvents.forEach { store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, it) }
        (CastTypes.cast + StayingTypes.cast + SavingTypes.cast).forEach { store.saveDefinition(DefinitionKinds.CAST, it) }
        ConversationTypes.conversations.forEach { store.saveDefinition(DefinitionKinds.CONVERSATIONS, it) }
        TakingTimeTypes.projectBlocks.forEach { store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, it) }
        FixtureProjectWriter.generate(store)
        return store
    }
}
