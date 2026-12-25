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
 * A Block holding a text in words, whose placeholders show Properties ([PropertyPlaceholders]).
 */
public sealed interface TemplateBlock : BlockDefinition

/**
 * The text of [this] Block.
 */
public val TemplateBlock.template: String
    get() = when (this) {
        is BlockDefinition.Log -> message
        is ConversationBlock.Say -> text
        is ConversationBlock.Choice -> text
        is ConversationBlock.SayAloud -> text
    }

/**
 * [this] Block with [template] as its text.
 */
public fun TemplateBlock.withTemplate(template: String): TemplateBlock = when (this) {
    is BlockDefinition.Log -> copy(message = template)
    is ConversationBlock.Say -> copy(text = template)
    is ConversationBlock.SayAloud -> copy(text = template)
    is ConversationBlock.Choice -> copy(text = template)
}
