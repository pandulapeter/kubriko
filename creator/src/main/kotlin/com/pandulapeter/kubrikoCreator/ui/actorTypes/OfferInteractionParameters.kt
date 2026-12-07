/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.OfferInteraction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_offer_interaction_reach
import kubriko.creator.generated.resources.block_units_unit

/**
 * What an Offer Block offers: its prompt, and how near the Actor that interacts has to be.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfferInteractionParameters(
    block: OfferInteraction,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    TextValueField(block.prompt, scope, fieldWidth = 180.dp) { onBlockChange(block.copy(prompt = it)) }
    NumberValueField(
        label = Res.string.block_offer_interaction_reach,
        value = block.reach,
        scope = scope,
        onValueChange = { onBlockChange(block.copy(reach = it)) },
        offersEdges = false,
        limits = NumberLimits.NON_NEGATIVE,
    )
    UnitText(Res.string.block_units_unit)
}
