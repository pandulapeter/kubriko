/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import com.pandulapeter.kubrikoCreator.screenplay.Mention
import com.pandulapeter.kubrikoCreator.ui.openInCode
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import java.io.File

/**
 * Shows what [mention] names: its type, Scene, page, document, or text in the workspace's center, or a file Kubriko Creator has
 * no view of in the system's app for it ([openFile]), if that is safe ([canOpenOutside]). The file of a type or a Scene
 * Kubriko Creator doesn't know, such as one it can't read, opens there too.
 */
internal fun SelectionController.open(mention: Mention, rootDirectory: File, openFile: (File) -> Unit) {
    when (mention) {
        is Mention.ActorType -> if (!selectType(mention.name)) openFile(File(rootDirectory, mention.path))
        is Mention.ManagerType -> if (!selectType(mention.name)) openFile(File(rootDirectory, mention.path))
        is Mention.Scene -> if (!openScene(mention.name)) openFile(File(rootDirectory, mention.path))
        is Mention.Page -> openPage(mention.name)
        is Mention.Document -> openDocument(mention.path)
        is Mention.Sprite, is Mention.Audio, is Mention.Kotlin, is Mention.OtherFile -> if (!openInCode(mention.path) && canOpenOutside(mention)) {
            openFile(File(rootDirectory, mention.path))
        }
    }
}
