/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import java.io.IOException

/**
 * A definition wasn't written, since its [file] holds something that can't be read, which is never written over.
 */
public class UnreadableDefinitionException(public val file: UnreadableBlockTypeFile) : IOException("${file.path} can't be read, so it isn't written over.")
