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

import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class KotlinPlaceTest {
    private fun kotlin(path: String, kotlinPackage: String) = ProjectResource(ResourceGroup.KOTLIN, File(path), path, kotlinPackage)

    private val files = listOf(
        kotlin("src/commonMain/kotlin/com/game/Game.kt", "com.game"),
        kotlin("src/commonMain/kotlin/com/game/ui/feature/Menu.kt", "com.game.ui.feature"),
        kotlin("src/commonMain/kotlin/com/game/ui/feature/state/MenuState.kt", "com.game.ui.feature.state"),
        kotlin("src/desktopMain/kotlin/com/game/Main.kt", "com.game"),
        kotlin("src/desktopMain/kotlin/com/game/window/Frame.kt", "com.game.window"),
    )

    private fun placeOf(folderKey: String?, files: List<ProjectResource> = this.files) = kotlinPlaceOf(folderKey, files, rootPackageOf(files))

    @Test
    fun aNewFileGoesBesideTheFilesOfTheRowItIsMadeAt() {
        assertEquals(KotlinPlace("src/commonMain/kotlin/com/game", "com.game"), placeOf(null))
        assertEquals(KotlinPlace("src/commonMain/kotlin/com/game/ui/feature", "com.game.ui.feature"), placeOf("shared/ui.feature"))
        assertEquals(KotlinPlace("src/commonMain/kotlin/com/game/ui/feature/state", "com.game.ui.feature.state"), placeOf("shared/ui.feature.state"))
        assertEquals(KotlinPlace("src/desktopMain/kotlin/com/game", "com.game"), placeOf("container:DESKTOP"))
        assertEquals(KotlinPlace("src/desktopMain/kotlin/com/game/window", "com.game.window"), placeOf("container:DESKTOP/window"))
        assertNull(placeOf("shared/gone"))
        assertNull(placeOf(null, files = emptyList()))
    }

    @Test
    fun whereNoFileIsDirectlyInThePackageTheFoldersBelowItTellItsFolder() {
        val folders = listOf(kotlin("src/main/kotlin/a/One.kt", "com.game.a"), kotlin("src/main/kotlin/b/deep/Two.kt", "com.game.b.deep"))
        assertEquals(KotlinPlace("src/main/kotlin", "com.game"), placeOf(null, folders), "Its folders leave the root package out.")
        val flat = listOf(kotlin("src/main/kotlin/One.kt", "com.game.a"), kotlin("src/main/kotlin/Two.kt", "com.game.b"))
        assertEquals(KotlinPlace("src/main/kotlin", "com.game"), placeOf(null, flat), "Its folders say nothing of the packages.")
    }

    @Test
    fun aPlatformsOwnSourceSetComesBeforeThoseOfItsTargets() {
        val ios = listOf(kotlin("src/iosArm64Main/kotlin/com/game/Main.kt", "com.game"), kotlin("src/iosMain/kotlin/com/game/ui/Haptics.kt", "com.game.ui"), kotlin("src/commonMain/kotlin/com/game/Game.kt", "com.game"))
        assertEquals(KotlinPlace("src/iosMain/kotlin/com/game", "com.game"), placeOf("container:IOS", ios))
        assertEquals(KotlinPlace("src/iosArm64Main/kotlin/com/game", "com.game"), kotlinPlaceBeside(ios.first()))
    }

    @Test
    fun aModuleWithOnlyPlatformFilesMakesThemThere() =
        assertEquals(KotlinPlace("src/desktopMain/kotlin/com/game", "com.game"), placeOf(null, files.filter { "desktopMain" in it.relativePath }))
}
