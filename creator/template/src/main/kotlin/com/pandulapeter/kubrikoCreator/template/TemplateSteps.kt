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

import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.VersionCatalog
import com.pandulapeter.kubrikoCreator.template.UpgradedFile.WhenMissing

/**
 * Every template file an upgrade may change, in the order its changes are shown, each with its steps in version order.
 */
internal object TemplateSteps {
    val FILES = listOf(
        UpgradedFile({ it.gamePath }, listOf(SceneWiringUpgrade, PluginManagersUpgrade, RunningInstancesUpgrade.GameStep, GameSettingsUpgrade.GameStep), WhenMissing.BY_HAND),
        UpgradedFile({ it.entryPointPath }, listOf(SceneEditorManagersUpgrade, RunningInstancesUpgrade.EntryPointStep, ActorDescriptionUpgrade, GameDescriptionUpgrade), WhenMissing.BY_HAND),
        UpgradedFile({ it.mainPath }, listOf(LoggingSwitchUpgrade, FirstSceneOverrideUpgrade, GameIdentityUpgrade.MainStep, FirstBeatOverrideUpgrade), WhenMissing.BY_HAND),
        UpgradedFile({ GameIdentity.BUILD_FILE }, listOf(GameIdentityUpgrade.BuildFileStep, GameSettingsUpgrade.BuildFileStep, AndroidCompileSdkUpgrade.BuildFileStep, InstallerNameUpgrade.BuildFileStep), WhenMissing.BY_HAND),
        UpgradedFile({ AndroidCompileSdkUpgrade.ANDROID_APP_BUILD_FILE }, listOf(AndroidCompileSdkUpgrade.BuildFileStep), WhenMissing.SKIP),
        UpgradedFile({ VersionCatalog.FILE }, listOf(AndroidCompileSdkUpgrade.CatalogStep), WhenMissing.SKIP),
        UpgradedFile({ it.webMainPath }, listOf(PlaySwitchesUpgrade.WebStep, WebLocaleUpgrade.WebStep, GameSizeUpgrade.WebStep, FirstBeatOverrideUpgrade), WhenMissing.SKIP),
        UpgradedFile({ it.androidActivityPath }, listOf(PlaySwitchesUpgrade.AndroidStep, GameSizeUpgrade.AndroidStep, FirstBeatOverrideUpgrade), WhenMissing.SKIP),
        UpgradedFile({ it.iosViewControllerPath }, listOf(PlaySwitchesUpgrade.IosStep, FirstBeatOverrideUpgrade), WhenMissing.SKIP),
        UpgradedFile({ it.pagePath }, listOf(GameIdentityUpgrade.PageStep), WhenMissing.SKIP),
        UpgradedFile({ GameIdentity.GRADLE_PROPERTIES_FILE }, listOf(GradleCachesUpgrade, GameIdentityUpgrade.PropertiesStep, GameSettingsUpgrade.PropertiesStep), WhenMissing.CREATE_EMPTY),
        UpgradedFile({ it.sceneLoaderPath }, emptyList(), WhenMissing.SKIP, deletion = SceneWiringUpgrade.SceneLoaderDeletion),
    )
}
