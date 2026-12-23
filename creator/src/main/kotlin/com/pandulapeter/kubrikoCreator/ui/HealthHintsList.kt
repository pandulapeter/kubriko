/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion

/**
 * What about the subject of the editor at [place] is wrong or worth a look ([LocalHealthHints]), as one line that opens it
 * ([HealthHintsLine]); nothing when there is nothing to say.
 */
@Composable
internal fun HealthHintsList(
    place: HealthFindingPlace,
    modifier: Modifier = Modifier,
) = key(place) {
    val findings = LocalHealthHints.current.ofPlace(place)
    val summary = remember(findings) { findings.summary() }
    val opening = LocalPlaceOpening.current
    val shown = rememberLast(summary.takeUnless { it.isEmpty })
    AnimatedVisibility(
        visible = !summary.isEmpty,
        enter = expandVertically(CreatorMotion.medium()) + fadeIn(CreatorMotion.medium()),
        exit = shrinkVertically(CreatorMotion.medium()) + fadeOut(CreatorMotion.medium()),
    ) {
        shown?.let { HealthHintsLine(summary = it, onOpen = { finding -> opening.open(finding) }, modifier = modifier) }
    }
}
