/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

import java.awt.Desktop
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URISyntaxException
import java.util.concurrent.TimeUnit

/**
 * Opens [address], a web or mail address ([isWebAddress]), in the system's app for it. Blocks.
 *
 * @throws IOException Whatever keeps it from opening: the system having nothing for it, or [address] not being one.
 */
public fun openInBrowser(address: String): Unit = SystemOpener().browse(address)

/**
 * Opens [file] in the app the system opens its kind of file with. Blocks.
 *
 * @throws IOException Whatever keeps it from opening: the system having nothing for it, or [file] being gone, or a symbolic
 *   link to a file of another kind, since what is opened was judged by its name.
 */
public fun openInSystemEditor(file: File): Unit = SystemOpener().open(file)

/**
 * Whether [destination] is a web or mail address. Other schemes (`file:`, a drive letter) aren't, since the system runs
 * some of what they point at.
 */
public fun isWebAddress(destination: String): Boolean = webAddress.containsMatchIn(destination)

/**
 * Hands addresses and files to the system through Java's desktop integration ([browse] and [openFile], null where it has
 * none), or on Linux through `xdg-open` where that can't, with every failure an [IOException].
 *
 * @param startXdgOpen Starts `xdg-open` with an address or a path.
 */
internal class SystemOpener(
    private val browse: ((URI) -> Unit)? = desktopFor(Desktop.Action.BROWSE)?.let { it::browse },
    private val openFile: ((File) -> Unit)? = desktopFor(Desktop.Action.OPEN)?.let { it::open },
    private val isLinux: Boolean = System.getProperty("os.name").orEmpty().startsWith("Linux"),
    private val startXdgOpen: (String) -> Process = ::runXdgOpen,
) {
    fun browse(address: String) {
        if (!isWebAddress(address)) throw IOException("Not a web address: $address")
        val uri = URI((uriOf(address) ?: uriOf(encoded(address)) ?: throw IOException("Not a valid address: $address")).toASCIIString())
        handOver(uri, uri.toString(), browse)
    }

    private fun uriOf(address: String): URI? = try {
        URI(address)
    } catch (_: URISyntaxException) {
        null
    }

    /**
     * [address] with the characters browsers take and [URI] refuses percent-encoded after its host, whose own are left alone.
     */
    private fun encoded(address: String): String {
        val pathStart = hostOfAddress.find(address)?.value?.length ?: 0
        return address.take(pathStart) + refusedInUri.replace(address.drop(pathStart)) { "%%%02X".format(it.value.single().code) }
    }

    fun open(file: File) {
        if (!file.exists()) throw IOException("There is no file at ${file.path}")
        val target = file.canonicalFile
        if (file.extension.isNotEmpty() && !file.extension.equals(target.extension, ignoreCase = true)) {
            throw IOException("${file.path} is a link to ${target.path}, a file of another kind")
        }
        handOver(file, file.absolutePath, openFile)
    }

    private fun <T> handOver(target: T, argument: String, desktop: ((T) -> Unit)?) {
        val failure = if (desktop == null) IOException("The system can't open $argument") else failureOf { desktop(target) } ?: return
        if (!isLinux) throw failure
        val process = startXdgOpen(argument)
        // It ends once it handed over what it was given, unless the app itself runs in it.
        if (process.waitFor(XDG_OPEN_WAIT_IN_SECONDS, TimeUnit.SECONDS) && process.exitValue() != 0) throw IOException("xdg-open can't open $argument", failure)
    }

    /**
     * What Java's desktop integration throws besides [IOException]: for a file that went meanwhile, a permission, or a
     * system that turns out not to support it.
     */
    private fun failureOf(action: () -> Unit): IOException? = try {
        action()
        null
    } catch (exception: IOException) {
        exception
    } catch (exception: IllegalArgumentException) {
        IOException(exception)
    } catch (exception: UnsupportedOperationException) {
        IOException(exception)
    } catch (exception: SecurityException) {
        IOException(exception)
    }

    private companion object {
        const val XDG_OPEN_WAIT_IN_SECONDS = 3L
    }
}

private fun desktopFor(action: Desktop.Action): Desktop? = if (Desktop.isDesktopSupported()) Desktop.getDesktop().takeIf { it.isSupported(action) } else null

private fun runXdgOpen(argument: String): Process = ProcessBuilder("xdg-open", argument)
    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
    .redirectError(ProcessBuilder.Redirect.DISCARD)
    .start()

private val hostOfAddress = Regex("^https?://[^/?#]*", RegexOption.IGNORE_CASE)
private val refusedInUri = Regex("[ \"<>\\\\^`{|}\\[\\]]|%(?![0-9A-Fa-f]{2})")
private val webAddress = Regex("^(https?://|mailto:)", RegexOption.IGNORE_CASE)
