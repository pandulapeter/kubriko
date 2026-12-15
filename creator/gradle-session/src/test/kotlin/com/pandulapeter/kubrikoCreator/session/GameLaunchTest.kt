/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.session

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GameLaunchTest {

    @Test
    fun theClasspathFileSaysHowToLaunchTheGameAfterTheClasspath() {
        val classpath = ProjectClasspath.parse(
            "kubrikoVersion=1.0.0\n/game/classes\n/libs/engine.jar\nlaunch.java=/jdk/bin/java\nlaunch.mainClass=game.MainKt\n" +
                "launch.workingDir=/game\nlaunch.jvmArg=-Da=b=c\nlaunch.jvmArg=-Xmx1g\nlaunch.classpath=/game/classes\nlaunch.classpath=/libs/session.jar\n",
        )
        assertEquals(listOf(File("/game/classes"), File("/libs/engine.jar")), classpath?.files)
        assertEquals(
            GameLaunch(File("/jdk/bin/java"), "game.MainKt", File("/game"), listOf("-Da=b=c", "-Xmx1g"), listOf(File("/game/classes"), File("/libs/session.jar"))),
            classpath?.launch,
        )
    }

    @Test
    fun aClasspathFileWithoutAMainClassOrJavaHasNoLaunch() {
        assertNull(ProjectClasspath.parse("kubrikoVersion=1.0.0\n/game/classes\n")?.launch)
        assertNull(GameLaunch.parse(listOf("launch.java=/java", "launch.workingDir=/game", "launch.classpath=/game")))
    }

    @Test
    fun theCommandStartsTheSessionLauncherInPlayMode() {
        val launch = GameLaunch(File("/jdk/bin/java"), "game.MainKt", File("/game"), listOf("-Xmx1g"), emptyList())
        assertEquals(
            listOf(
                File("/jdk/bin/java").path, "-Xmx1g", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-Dsun.stdout.encoding=UTF-8", "-Dsun.stderr.encoding=UTF-8", "-Dkubriko.creator.port=1234", "@" + File("/tmp/classpath.args").path,
                "com.pandulapeter.kubriko.creatorSession.CreatorSessionLauncherKt", "play", "game.MainKt",
            ),
            launch.command(File("/tmp/classpath.args"), mapOf("kubriko.creator.port" to "1234")),
        )
    }

    @Test
    fun theLauncherTheCommandStartsShipsWithCreatorSession() {
        val command = GameLaunch(File("/java"), "game.MainKt", File("/game"), emptyList(), emptyList()).command(File("/classpath.args"), emptyMap())
        Class.forName(command[command.indexOf("play") - 1]).getMethod("main", Array<String>::class.java)
    }

    @Test
    fun theClasspathGoesThroughAnArgumentFileTheJavaLauncherReadsBack() {
        val classpath = listOf(File("C:\\Users\\Jane Doe\\game\\classes"), File("/b/it's \"quoted\".jar"))
        assertEquals(
            listOf("-cp", classpath.joinToString(File.pathSeparator) { it.path }),
            JavaArgumentFile.parse(GameLaunch.classpathArguments(classpath)),
        )
    }
}
