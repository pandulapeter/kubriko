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

/**
 * Creates a project on disk, returning its folder, or throws a [ProjectCreationException]. Interrupting the calling thread
 * (`runInterruptible`) cancels the creation: it then throws an [InterruptedException], once what it wrote is removed.
 */
public fun interface ProjectCreator {

    /**
     * @param onProgress Called with each step as it starts and as a download goes on, from any thread.
     */
    public fun create(request: NewProjectRequest, onProgress: (CreationProgress) -> Unit): File

    /**
     * Creates the project without saying how it is coming along.
     */
    public fun create(request: NewProjectRequest): File = create(request) {}
}
