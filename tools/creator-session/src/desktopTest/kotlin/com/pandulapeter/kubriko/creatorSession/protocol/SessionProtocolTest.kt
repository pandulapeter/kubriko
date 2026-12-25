/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.protocol

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class SessionProtocolTest {

    @Test
    fun everyMessageSurvivesARoundTripOnASingleLine() {
        listOf(
            SessionMessage.Hello(protocolVersion = SessionProtocol.VERSION, mode = SessionMode.EDIT),
            SessionMessage.Log(id = "1", message = "Line\nbreak", details = null, source = "Game", timestamp = 42L, importance = "HIGH"),
            SessionMessage.Failure(message = "Something went wrong."),
            SessionMessage.CommandDone(id = 1),
            SessionMessage.Screenshot(id = 2, png = "iVBORw0KGgo="),
            SessionMessage.CommandFailed(id = 3, message = "No window."),
            SessionMessage.ActorsCaptured(id = 4, png = "iVBORw0KGgo=", region = ImageRegion(0.25f, 0.5f, 0.75f, 1f)),
            SessionMessage.ActorsCaptured(id = 5, png = "iVBORw0KGgo=", region = null),
            SessionMessage.ActorsRead(id = 6, actors = listOf(ActorReading(id = 1, instance = 0, type = "Guard", x = 1.5f, y = -2f, state = "alert", rule = 0), ActorReading(id = 2, instance = 1, type = "Hud"))),
            SessionMessage.GameRead(id = 7, values = mapOf("beat" to "Opening", "line" to "Hello,\nyou")),
        ).forEach { message ->
            val line = SessionProtocol.encode(message)
            assertFalse('\n' in line)
            assertEquals(message, SessionProtocol.decode(line))
        }
    }

    @Test
    fun everyCommandSurvivesARoundTripOnASingleLine() {
        listOf(
            SessionCommand.BringToFront(id = 1),
            SessionCommand.PressKeys(id = 2, keys = listOf("LEFT", "SPACE"), durationInMilliseconds = 250),
            SessionCommand.CaptureScreen(id = 3, maximumWidth = 1280),
            SessionCommand.AwaitActorsDrawn(id = 4, timeoutInMilliseconds = 5000),
            SessionCommand.PressKeySteps(id = 5, steps = listOf(KeyHold(listOf("UP"), 1800), KeyHold(listOf("SPACE"), 100)), screenshotWidth = 640),
            SessionCommand.CaptureActors(id = 6, maximumWidth = 1280, actorTypes = listOf("Enemy", "Bat")),
            SessionCommand.ReadActors(id = 7),
            SessionCommand.ShowStates(id = 8, isShown = true),
            SessionCommand.ReadGame(id = 9),
        ).forEach { command ->
            val line = SessionProtocol.encodeCommand(command)
            assertFalse('\n' in line)
            assertEquals(command, SessionProtocol.decodeCommand(line))
        }
    }

    @Test
    fun theWireFormatOfEveryVersionStaysTheSame() {
        mapOf(
            """{"type":"hello","protocolVersion":3,"mode":"edit"}""" to SessionMessage.Hello(protocolVersion = 3, mode = SessionMode.EDIT),
            """{"type":"hello","protocolVersion":3,"mode":"play"}""" to SessionMessage.Hello(protocolVersion = 3, mode = SessionMode.PLAY),
            """{"type":"log","id":"1","message":"m","details":null,"source":"Game","timestamp":42,"importance":"HIGH"}""" to
                SessionMessage.Log(id = "1", message = "m", details = null, source = "Game", timestamp = 42L, importance = "HIGH"),
            """{"type":"failure","message":"x"}""" to SessionMessage.Failure(message = "x"),
            """{"type":"commandDone","id":1}""" to SessionMessage.CommandDone(id = 1),
            """{"type":"screenshot","id":2,"png":"iVBORw0KGgo="}""" to SessionMessage.Screenshot(id = 2, png = "iVBORw0KGgo="),
            """{"type":"commandFailed","id":3,"message":"No window."}""" to SessionMessage.CommandFailed(id = 3, message = "No window."),
            """{"type":"actorsCaptured","id":4,"png":"iVBORw0KGgo=","region":{"left":0.25,"top":0.5,"right":0.75,"bottom":1.0}}""" to
                SessionMessage.ActorsCaptured(id = 4, png = "iVBORw0KGgo=", region = ImageRegion(0.25f, 0.5f, 0.75f, 1f)),
            """{"type":"actorsCaptured","id":5,"png":"iVBORw0KGgo=","region":null}""" to
                SessionMessage.ActorsCaptured(id = 5, png = "iVBORw0KGgo=", region = null),
            """{"type":"actorsRead","id":6,"actors":[{"id":1,"instance":0,"type":"Guard","x":1.5,"y":-2.0,"state":"alert","rule":0},{"id":2,"instance":1,"type":"Hud"}]}""" to
                SessionMessage.ActorsRead(id = 6, actors = listOf(ActorReading(id = 1, instance = 0, type = "Guard", x = 1.5f, y = -2f, state = "alert", rule = 0), ActorReading(id = 2, instance = 1, type = "Hud"))),
            """{"type":"gameRead","id":7,"values":{"beat":"Opening"}}""" to SessionMessage.GameRead(id = 7, values = mapOf("beat" to "Opening")),
        ).forEach { (line, message) ->
            assertEquals(message, SessionProtocol.decode(line))
            assertEquals(line, SessionProtocol.encode(message))
        }
        mapOf(
            """{"type":"bringToFront","id":1}""" to SessionCommand.BringToFront(id = 1),
            """{"type":"pressKeys","id":2,"keys":["LEFT","SPACE"],"durationInMilliseconds":250}""" to
                SessionCommand.PressKeys(id = 2, keys = listOf("LEFT", "SPACE"), durationInMilliseconds = 250),
            """{"type":"captureScreen","id":3,"maximumWidth":1280}""" to SessionCommand.CaptureScreen(id = 3, maximumWidth = 1280),
            """{"type":"awaitActorsDrawn","id":4,"timeoutInMilliseconds":5000}""" to
                SessionCommand.AwaitActorsDrawn(id = 4, timeoutInMilliseconds = 5000),
            """{"type":"pressKeySteps","id":5,"steps":[{"keys":["UP"],"durationInMilliseconds":1800}],"screenshotWidth":640}""" to
                SessionCommand.PressKeySteps(id = 5, steps = listOf(KeyHold(listOf("UP"), 1800)), screenshotWidth = 640),
            """{"type":"captureActors","id":6,"maximumWidth":1280,"actorTypes":["Enemy","Bat"]}""" to
                SessionCommand.CaptureActors(id = 6, maximumWidth = 1280, actorTypes = listOf("Enemy", "Bat")),
            """{"type":"readActors","id":7}""" to SessionCommand.ReadActors(id = 7),
            """{"type":"showStates","id":8,"isShown":true}""" to SessionCommand.ShowStates(id = 8, isShown = true),
            """{"type":"readGame","id":9}""" to SessionCommand.ReadGame(id = 9),
        ).forEach { (line, command) ->
            assertEquals(command, SessionProtocol.decodeCommand(line))
            assertEquals(line, SessionProtocol.encodeCommand(command))
        }
    }

    @Test
    fun theIdsOfCommandsFromNewerVersionsCanStillBeRead() {
        assertEquals(7, SessionProtocol.decodeCommandId("""{"type":"addedLater","id":7}"""))
        assertEquals(null, SessionProtocol.decodeCommandId("""{"type":"addedLater"}"""))
        assertEquals(null, SessionProtocol.decodeCommandId("not json"))
    }

    @Test
    fun unknownFieldsFromNewerSessionsAreIgnored() {
        assertEquals(
            SessionMessage.Failure(message = "x"),
            SessionProtocol.decode("""{"type":"failure","message":"x","addedLater":true}"""),
        )
    }
}
