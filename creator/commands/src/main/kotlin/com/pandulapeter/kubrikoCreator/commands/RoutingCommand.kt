/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * A tool that makes the change of another command, chosen by its input, so that one verb is one tool while undo, the change
 * log, and the user interface name the change it made. It is routed once the change lock is held, to the project as it is
 * then.
 */
public interface RoutingCommand<I> : EditorCommand<I> {

    public fun route(context: CommandContext, input: I): Route

    override fun target(context: CommandContext, input: I): CommandTarget? = (route(context, input) as? Route.To)?.invocation?.target(context)
}

/**
 * Where a [RoutingCommand] leads.
 */
public sealed interface Route {

    /**
     * To [invocation], validated and made as if it had been called itself.
     */
    public data class To(val invocation: Invocation<*>) : Route

    /**
     * Nowhere, because of [rejection].
     */
    public data class Refused(val rejection: Rejection) : Route
}
