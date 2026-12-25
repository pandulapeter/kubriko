/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * A part of opting a project in that its files leave to the user, with the file it is about as the argument of the message.
 */
public enum class OptInStep(override val english: String) : DomainText {
    ADD_MANAGERS("In %1\$s, pass GameSerialization.createSerializationManager() and *KubrikoWiring.createManagers().toTypedArray() to Kubriko.newInstance, before the Managers it has."),
    APPLY_COMPOSE_COMPILER_PLUGIN("Apply the Gradle plugin org.jetbrains.kotlin.plugin.compose in %1\$s."),
    APPLY_COMPOSE_PLUGIN("Apply the Gradle plugin org.jetbrains.compose in %1\$s."),
    APPLY_SERIALIZATION_PLUGIN("Apply the Gradle plugin org.jetbrains.kotlin.plugin.serialization in %1\$s."),
    CHECK_SERIALIZATION("If one of the Managers handed to the Kubriko instance in %1\$s is a SerializationManager, it takes the place of GameSerialization's: add *GeneratedActorTypes.metadata.toTypedArray() to the Actor types it knows."),
    COMPLETE_ENTRY_POINT("The entry point named in %1\$s stays the project's own: have it create its SerializationManager with *GeneratedActorTypes.metadata.toTypedArray() too, and return KubrikoWiring.createManagers(isInSceneEditor = true) from createCustomManagers and KubrikoWiring.runningInstances from getRunningInstances."),
    COMPLETE_SERIALIZATION("The Kubriko instance in %1\$s has a SerializationManager of its own: add *GeneratedActorTypes.metadata.toTypedArray() to the Actor types it knows."),
}
