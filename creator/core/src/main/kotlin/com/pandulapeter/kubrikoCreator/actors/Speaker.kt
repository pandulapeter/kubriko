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

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Who says a line of a conversation ([ConversationBlock.Say]). It is saved as one word: the name of a member of the cast, which
 * starts with an uppercase letter, or a lowercase word for the others.
 */
@Serializable(with = SpeakerSerializer::class)
public sealed interface Speaker {

    /**
     * Nobody of the game: the line has no name beside it.
     */
    public data object Narrator : Speaker

    /**
     * Whoever plays the game.
     */
    public data object Player : Speaker

    /**
     * The Actor the conversation is held with, its other Actor.
     */
    public data object Other : Speaker

    /**
     * The member of the cast called [name], empty while none is chosen.
     */
    public data class Member(public val name: String) : Speaker
}

/**
 * What a [Speaker] is saved as.
 */
public val Speaker.word: String
    get() = when (this) {
        Speaker.Narrator -> "narrator"
        Speaker.Player -> "player"
        Speaker.Other -> "other"
        is Speaker.Member -> name
    }

internal object SpeakerSerializer : KSerializer<Speaker> {
    private val words = listOf(Speaker.Narrator, Speaker.Player, Speaker.Other).associateBy { it.word }

    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("Speaker", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Speaker) = encoder.encodeString(value.word)

    override fun deserialize(decoder: Decoder): Speaker = decoder.decodeString().let { words[it] ?: Speaker.Member(it) }
}
