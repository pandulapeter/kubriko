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
 * The storylines of the project: each is the beats ([EventType.BEAT]) of one Manager type, in their order, whose Properties are the
 * facts its story remembers. Beats are named once in the whole project, so a condition names one without its storyline.
 */
public object Storylines {

    /**
     * The names of the beats of [definition] whose code is generated, in their order, each beat's place being its number.
     */
    public fun beatNamesOf(definition: BlockTypeDefinition): List<String> =
        if (definition is ManagerTypeDefinition) definition.events.mapNotNull { event -> event.trigger.beat?.takeIf(BeatNaming::isValid) }.distinct() else emptyList()

    /**
     * The names of every beat of [types], the storylines one after another.
     */
    public fun beatNamesOf(types: List<BlockTypeDefinition>): List<String> = types.flatMap(::beatNamesOf)

    /**
     * The names of the beats of each storyline among [types], by the storyline's.
     */
    public fun beatNamesByStoryline(types: List<BlockTypeDefinition>): Map<String, List<String>> = types.associate { it.name to beatNamesOf(it) }.filterValues { it.isNotEmpty() }

    /**
     * The Manager type among [managerTypes] whose beat is called [beat], or null if there is none.
     */
    public fun storylineOf(beat: String, managerTypes: List<ManagerTypeDefinition>): String? = managerTypes.firstOrNull { beat in beatNamesOf(it) }?.name
}
