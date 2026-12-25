/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

/**
 * Something said in a conversation, a choice, or what a storyline's journal says, with who says it, or null for a narrator, a choice, and the journal.
 *
 * @param text What is said as it was written, which [GeneratedSpeech.textOf] has in the player's language.
 * @param key The string resource it is translated in, showing [values], or null for none.
 */
class GeneratedLine(val text: String, val speaker: GeneratedLineSpeaker? = null, val key: String? = null, val values: List<Any> = emptyList())

/**
 * What a speaker is called, and the name of its portrait among the game's `Res.allDrawableResources`, or null for none.
 *
 * @param name As it was written, which [GeneratedSpeech.nameOf] has in the player's language.
 * @param key The string resource it is translated in, or null for none.
 */
class GeneratedLineSpeaker(val name: String, val portrait: String? = null, val key: String? = null)
