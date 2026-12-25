/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import java.io.File

/**
 * Something the project's build can start: a desktop `main`, a web page, an Android app, or an iOS app.
 *
 * @param modulePath The Gradle path of the module it is in.
 * @param directory That module's folder.
 * @param variant Which of the things its module could start it is: the product flavor of an Android app that has any, as its
 *   build output's folder is named, or the Xcode scheme of an iOS app; null for the rest.
 * @param xcodeProject The Xcode project building an iOS app around the module's framework, or null for the other kinds.
 * @param isTool Whether it is a tool beside the game (a level editor) rather than the game itself, as the build suggests.
 * @param name What the user calls it in IntelliJ, or null if it has no name of its own there.
 */
public data class EntryPoint(
    val kind: Kind,
    val modulePath: String,
    val directory: File,
    val variant: String? = null,
    val xcodeProject: File? = null,
    val isTool: Boolean = false,
    val name: String? = null,
) {
    /**
     * How the project's settings name it, which stays the same as long as it stays where it is (`desktop:app:desktop`, or
     * `android:app:android:demo` in a flavor).
     */
    public val id: String get() = listOfNotNull(kind.key + modulePath, variant).joinToString(":")

    /**
     * The path of the task [taskName] of its module.
     */
    public fun taskPathOf(taskName: String): String = if (modulePath == ":") ":$taskName" else "$modulePath:$taskName"

    /**
     * What an [EntryPoint] starts on.
     */
    public enum class Kind(internal val key: String) {
        DESKTOP("desktop"),
        WEB("web"),
        ANDROID("android"),
        IOS("ios"),
    }
}
