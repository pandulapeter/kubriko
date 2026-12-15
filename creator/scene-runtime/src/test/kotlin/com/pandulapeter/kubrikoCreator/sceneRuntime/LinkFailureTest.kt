/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime

import java.lang.reflect.InvocationTargetException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LinkFailureTest {

    @Test
    fun aMissingMethodOrClassIsALinkFailureHoweverItIsWrapped() {
        assertTrue(NoSuchMethodError().isLinkFailure())
        assertTrue(NoClassDefFoundError().isLinkFailure())
        assertTrue(InvocationTargetException(NoSuchFieldError()).isLinkFailure())
        assertTrue(ExceptionInInitializerError(AbstractMethodError()).isLinkFailure())
    }

    @Test
    fun whatTheProjectsCodeThrowsItselfIsntOne() {
        assertFalse(IllegalStateException("Broken.").isLinkFailure())
        assertFalse(NotImplementedError().isLinkFailure())
        assertFalse(ExceptionInInitializerError(IllegalStateException("Broken.")).isLinkFailure())
    }

    @Test
    fun aChainOfCausesThatLeadsBackToItselfEnds() {
        val first = IllegalStateException("First.")
        first.initCause(IllegalStateException("Second.", first))
        assertFalse(first.isLinkFailure())
    }
}
