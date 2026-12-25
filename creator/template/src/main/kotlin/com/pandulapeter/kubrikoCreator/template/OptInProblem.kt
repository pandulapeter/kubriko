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

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * Why a project can't have types built from Blocks as it is.
 */
public enum class OptInProblem(override val english: String) : DomainText {
    ALREADY_OPTED_IN("The project can have types built from Blocks already."),
    CHANGED_SINCE_SHOWN("The project's files changed since what the types need was shown, so nothing was changed. Look at it again."),
    CODE_WITHOUT_PACKAGE("The code in %1\$s is in no package, and Kubriko Creator generates its own into a subpackage of the game's. Move the code into a package first."),
    EXPLICIT_API("%1\$s turns on the explicit API mode, which the code Kubriko Creator generates doesn't follow. Turn it off there first."),
    FILE_IN_THE_WAY("Kubriko Creator would create %1\$s, but there is one already. Rename it first."),
    NO_BUILD_FILE("%1\$s isn't written in Kotlin (build.gradle.kts), or there is none, so Kubriko Creator can't add what the types need."),
    NO_DEPENDENCIES("%1\$s has no dependencies block for the code's source set, %2\$s, where Kubriko Creator could add the libraries the types need. Add an empty one first."),
    NO_DESKTOP_TARGET("The code in %1\$s isn't built for the desktop, where Kubriko Creator plays and edits games. Add a jvm target to its module first."),
    NO_KUBRIKO_INSTANCE("No Kotlin file of the project calls Kubriko.newInstance, so there is no game the types could join."),
    NO_VERSION_CATALOG("Kubriko Creator keeps a project's Kubriko libraries in line through a version named kubriko in gradle/libs.versions.toml, which this project doesn't have. Move the Kubriko libraries there first."),
    NOT_READ("Kubriko Creator couldn't read the project's files: %1\$s"),
    NOT_WRITTEN("Kubriko Creator couldn't change %1\$s, so nothing was changed: %2\$s"),
    PACKAGE_NAME_KEYWORD("The game's package, %1\$s, has a part that means something in Kotlin, such as in or object, which the code Kubriko Creator generates can't be in. Rename that part first."),
    RESOURCES_PACKAGE_UNKNOWN("Kubriko Creator can't tell the package of the Res class of the resources next to %1\$s. Set packageOfResClass in the compose.resources block of its module's build file first."),
}
