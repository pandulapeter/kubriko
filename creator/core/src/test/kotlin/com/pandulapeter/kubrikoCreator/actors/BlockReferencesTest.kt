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

import kotlin.test.Test
import kotlin.test.assertEquals

class BlockReferencesTest {
    private fun naming(typeName: String) = listOf(BlockArgument.ActorType("type", ActorTypeValue.Fixed(typeName)))

    @Test
    fun aWithActorsSectionNamesAndRenamesTheActorTypeItsNameReadsAResultFor() {
        val section = BlockDefinition.WithActors("Orc", WhichActors.NAMED, TextValue.Result("game.nameOf", arguments = naming("Goblin")))
        assertEquals(listOf("Orc", "Goblin"), section.nameUses.filter { it.kind == NamedKind.TYPE }.map { it.name })
        assertEquals(
            BlockDefinition.WithActors("Orc", WhichActors.NAMED, TextValue.Result("game.nameOf", arguments = naming("Troll"))),
            section.withNames(renaming(NamedKind.TYPE, "Goblin", "Troll")),
        )
    }

    @Test
    fun anIfBlockNamesTheActorTypeItsConditionGivesACustomBlock() {
        val check = BlockDefinition.If(ConditionDefinition.Result("game.isAround", arguments = naming("Goblin")))
        assertEquals(listOf("Goblin"), check.nameUses.filter { it.kind == NamedKind.TYPE }.map { it.name })
    }
}
