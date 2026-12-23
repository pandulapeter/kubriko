/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.runtime.Immutable
import org.jetbrains.compose.resources.DrawableResource

/**
 * One entry of a [RightClickMenu]: its [label], with an optional [description] under it, and its [icon], drawn in the
 * error color when [isDestructive]. One that [isChecked] (true or false) is a choice that stays on or off, shown by a
 * check mark in place of the icon; one that [isCurrent] is the choice made now, marked by a check at its end. A line
 * sets it apart from the entries above it when [isSeparated]. One with [children] opens a menu of them beside it, when it
 * is pointed at or clicked, rather than doing something itself. One that isn't [isEnabled] is shown faded and can't be
 * chosen, and the [shortcut] doing the same is written at its end. An open menu whose entries change tells which is which
 * by their [identity], needed where two of them may have the same label.
 */
@Immutable
public class ContextAction(
    public val label: String,
    public val icon: DrawableResource? = null,
    public val isDestructive: Boolean = false,
    public val description: String? = null,
    public val isChecked: Boolean? = null,
    public val isCurrent: Boolean = false,
    public val isSeparated: Boolean = false,
    public val children: List<ContextAction> = emptyList(),
    public val isEnabled: Boolean = true,
    public val shortcut: String? = null,
    public val identity: Any = label,
    public val onClick: () -> Unit = {},
)
