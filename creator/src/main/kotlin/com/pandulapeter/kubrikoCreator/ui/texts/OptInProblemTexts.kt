/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.texts

import com.pandulapeter.kubrikoCreator.template.OptInProblem
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.error_opt_in_already_opted_in
import kubriko.creator.generated.resources.error_opt_in_changed_since_shown
import kubriko.creator.generated.resources.error_opt_in_code_without_package
import kubriko.creator.generated.resources.error_opt_in_explicit_api
import kubriko.creator.generated.resources.error_opt_in_file_in_the_way
import kubriko.creator.generated.resources.error_opt_in_no_build_file
import kubriko.creator.generated.resources.error_opt_in_no_dependencies
import kubriko.creator.generated.resources.error_opt_in_no_desktop_target
import kubriko.creator.generated.resources.error_opt_in_no_kubriko_instance
import kubriko.creator.generated.resources.error_opt_in_no_version_catalog
import kubriko.creator.generated.resources.error_opt_in_not_read
import kubriko.creator.generated.resources.error_opt_in_not_written
import kubriko.creator.generated.resources.error_opt_in_package_name_keyword
import kubriko.creator.generated.resources.error_opt_in_resources_package_unknown
import org.jetbrains.compose.resources.StringResource

/**
 * The string the user is shown for this [OptInProblem].
 */
internal fun OptInProblem.toResource(): StringResource = when (this) {
    OptInProblem.ALREADY_OPTED_IN -> Res.string.error_opt_in_already_opted_in
    OptInProblem.CHANGED_SINCE_SHOWN -> Res.string.error_opt_in_changed_since_shown
    OptInProblem.CODE_WITHOUT_PACKAGE -> Res.string.error_opt_in_code_without_package
    OptInProblem.EXPLICIT_API -> Res.string.error_opt_in_explicit_api
    OptInProblem.FILE_IN_THE_WAY -> Res.string.error_opt_in_file_in_the_way
    OptInProblem.NO_BUILD_FILE -> Res.string.error_opt_in_no_build_file
    OptInProblem.NO_DEPENDENCIES -> Res.string.error_opt_in_no_dependencies
    OptInProblem.NO_DESKTOP_TARGET -> Res.string.error_opt_in_no_desktop_target
    OptInProblem.NO_KUBRIKO_INSTANCE -> Res.string.error_opt_in_no_kubriko_instance
    OptInProblem.NO_VERSION_CATALOG -> Res.string.error_opt_in_no_version_catalog
    OptInProblem.NOT_READ -> Res.string.error_opt_in_not_read
    OptInProblem.NOT_WRITTEN -> Res.string.error_opt_in_not_written
    OptInProblem.PACKAGE_NAME_KEYWORD -> Res.string.error_opt_in_package_name_keyword
    OptInProblem.RESOURCES_PACKAGE_UNKNOWN -> Res.string.error_opt_in_resources_package_unknown
}
