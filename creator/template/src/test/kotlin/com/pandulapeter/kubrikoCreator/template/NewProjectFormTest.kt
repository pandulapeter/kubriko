/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.template

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class NewProjectFormTest {
    private val parentDirectory = File("/home/me")
    private val emptyForm = NewProjectForm(parentDirectory = parentDirectory)

    @Test
    fun anEmptyFormShowsNoErrorsButCantBeSubmitted() {
        assertNull(emptyForm.nameError)
        assertNull(emptyForm.packageNameError)
        assertNull(emptyForm.request)
    }

    @Test
    fun thePackageFollowsTheNameUntilItIsEdited() {
        val named = emptyForm.withName("My Game")
        assertEquals("com.example.mygame", named.packageName)
        val edited = named.withPackageName("io.github.me.game")
        assertEquals("io.github.me.game", edited.withName("Another Game").packageName)
    }

    @Test
    fun aValidFormBecomesARequestWithATrimmedName() {
        assertEquals(
            NewProjectRequest(name = "My Game", packageName = "com.example.mygame", parentDirectory = parentDirectory),
            emptyForm.withName(" My Game ").request,
        )
    }

    @Test
    fun aNameWithAccentsMakesAProjectOfFoldedIdentifiers() {
        val form = emptyForm.withName("Kalandjáték")
        assertNull(form.nameError)
        assertEquals("com.example.kalandjatek", form.packageName)
        assertEquals(File(parentDirectory, "kalandjatek"), form.request?.directory)
    }

    @Test
    fun invalidFieldsShowTheirErrorsAndBlockTheRequest() {
        val invalidName = emptyForm.withName("2048")
        assertEquals(TemplateProblem.NAME_FIRST_CHARACTER, invalidName.nameError)
        assertNull(invalidName.request)
        val invalidPackage = emptyForm.withName("Game").withPackageName("Game")
        assertEquals(TemplateProblem.PACKAGE_NAME_FIRST_CHARACTER, invalidPackage.packageNameError)
        assertNull(invalidPackage.request)
    }

    @Test
    fun versionControlIsOnUnlessTurnedOff() {
        assertEquals(true, emptyForm.withName("Game").request?.isUnderVersionControl)
        assertEquals(false, emptyForm.withName("Game").copy(isUnderVersionControl = false).request?.isUnderVersionControl)
    }

    @Test
    fun aProjectFromAnIdeaNeedsTheIdeaAndStartsFromTheBlankTemplate() {
        val named = emptyForm.withName("My Game").copy(template = ProjectTemplate.STARTER, pitch = "  ")
        assertNull(named.request)
        val request = assertNotNull(named.copy(pitch = " A cat who herds sheep. ").request)
        assertEquals(ProjectTemplate.BLANK, request.template)
        assertEquals("A cat who herds sheep.", request.pitch)
        assertEquals(ProjectTemplate.STARTER to null, named.copy(pitch = null).request?.let { it.template to it.pitch })
    }

    @Test
    fun theTargetsAreTheTemplatesUntilChosenAndTheDesktopStaysOn() {
        val named = emptyForm.withName("My Game")
        assertNull(named.request?.targets)
        assertEquals(setOf(GameTarget.DESKTOP, GameTarget.WEB), named.shownTargets)
        val chosen = named.withTarget(GameTarget.WEB, isOn = false).withTarget(GameTarget.ANDROID, isOn = true).withTarget(GameTarget.DESKTOP, isOn = false)
        assertEquals(setOf(GameTarget.DESKTOP, GameTarget.ANDROID), chosen.shownTargets)
        assertEquals(setOf(GameTarget.ANDROID), chosen.request?.targets)
    }

    @Test
    fun theLocationFollowsTheDefaultFolderUntilItIsChosen() {
        val changedDefault = File("/changed")
        val chosen = File("/chosen")
        assertEquals(changedDefault, emptyForm.withName("My Game").followingDefaultFolder(changedDefault).parentDirectory)
        assertEquals(chosen, emptyForm.withLocation(chosen).followingDefaultFolder(changedDefault).parentDirectory)
    }
}
