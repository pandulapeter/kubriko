/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

/**
 * The pages of [FileGuide] that aren't generated: where everything is, with a whole Actor type as the example, and the
 * Scene files.
 */
internal object FileGuideTexts {
    /**
     * The Actor type [README] shows.
     */
    val EXAMPLE_TYPE = """
        {
          "name": "Ball",
          "description": "Bounces around and breaks Bricks",
          "shape": "circle",
          "color": "#FF8800",
          "width": 32.0,
          "height": 32.0,
          "properties": [{"type": "number", "name": "hits", "initialValue": 0.0}],
          "events": [
            {"type": "addedToScene", "blocks": [{"type": "setVelocity", "x": {"type": "random", "from": -200.0, "to": 200.0}, "y": -300.0}]},
            {
              "type": "collision",
              "otherActorType": "Brick",
              "blocks": [
                {"type": "bounceOffOther"},
                {"type": "changeNumber", "property": "hits", "by": 1.0},
                {"type": "if", "condition": {"type": "number", "property": "hits", "comparison": "greaterOrEqual", "value": 3.0}},
                {"type": "removeOther"},
                {"type": "end"}
              ]
            }
          ]
        }
    """.trimIndent()

    /**
     * The Scene [SCENES] shows.
     */
    val EXAMPLE_SCENE = """
        [
        {"typeId":"SceneSettings","state":"{\"body\":{\"position\":{\"x\":0,\"y\":0},\"size\":{\"width\":1280,\"height\":720},\"pivot\":{\"x\":640,\"y\":360}}}"},
        {"typeId":"Ball","state":"{\"body\":{\"position\":{\"x\":0,\"y\":200},\"size\":{\"width\":32,\"height\":32}},\"hits\":1}"}
        ]
    """.trimIndent()

    val README = """
        # The files of a Kubriko Creator project

        - `.kubriko/actors/**/<Name>.json`: the Actor types, `.kubriko/managers/**/<Name>.json`: the Manager types (game-wide values,
          Events, and texts on the screen), and `.kubriko/events/**/<Name>.json`: the custom Events, each in the folders you choose,
          which only group them, and `.kubriko/cast/<Name>.json`: the cast, each one particular Actor of a type that Blocks name like
          a type. The file is named as its `name` says. types.md has their fields.
        - `.kubriko/blocks/<name>.json`: the custom Blocks every Actor type can call, each an EventDefinition (values.md) of the type
          `customBlock`.
        - `.kubriko/conversations/<Name>.json`: what characters say to each other and to the player, each an EventDefinition of the type
          `conversation`, named as its `name` says: `say` Blocks are its lines, `choice` Blocks what the player picks from, and a
          `startConversation` Block starts it. Anything a character says to the player is one, never a text or a `log` Block.
          Every game with one shows it in a text box; one showing it itself reads `GeneratedConversations`, and sets its `showsTextBox` to
          false.
        - A storyline is a Manager type (often called Story) with an Event of the type `beat` per step of the story, in order, whose
          Properties are the facts the story remembers. A beat's Blocks run as a routine's do, and the story goes on once they have all
          run, so what a beat waits for is its `waitUntil` or `waitForEvent` Block. `goToBeat` branches, `endStory` ends it, a `beat`
          condition reads where it is from any type, `journal` is what the player's journal says of the beat, and `page` names
          the screenplay page that describes it.
        - `saveGame`, `loadGame`, and `startNewGame` Blocks are how a game is saved, and a `savedGame` condition tells whether there is one,
          say for a Continue text. It keeps the Scene, storylines, Manager types whose `isSaved` is true, and the cast, so an Actor whose
          place or Properties have to be saved, the player for one, is a member of the cast. `.kubriko/saves.json` is Kubriko Creator's own.
        - `composeResources/values/generated_texts.xml`: what conversations and journals say, made from them like the `generated` package. To translate
          a game, write the same keys into a file of `composeResources/values-<language>/`, keeping each `%1${'$'}s`.
        - `composeResources/files/scenes/**/<name>.json`: the Scenes (scenes.md). `.kubriko/scenes.json` has their descriptions.
        - The `generated` package is Kotlin made from these files. Never edit it: Kubriko Creator writes it again after every change.

        Behavior is an Event's list of Blocks (blocks.md), run in order. An `if` Block runs the Blocks after it up to its `else` or
        `end` Block. Positions and sizes are in scene units, with x to the right and y down. A whole Actor type:

        ```json
    """.trimIndent() + "\n$EXAMPLE_TYPE\n```\n"

    val SCENES = """
        # Scene files

        A list of Actors, one per line. `typeId` is an Actor type's name (or the ID a Kotlin one registers), and `state` is JSON in
        a text: the `body` (`position` is its center, with `size`, `pivot`, `scale`, and `rotation` in radians), and the Properties
        that differ from the type's, by name. Keep every `id` there is; a new Actor needs none.

        - `SceneSettings` holds the Scene's own settings: its `body` is the bounds (the `pivot` half the `size`), and it has `music` (a path
          from composeResources), `cameraStart` (`x` and `y`), and `fitsView` (true to show the whole bounds).
        - `SceneMarker` is a named point the game draws nothing for: its `body` has only a `position`, and its `actorName` is the name
          the `marker` places of Blocks look for.
        - A Manager type's name as `typeId`, first in the list, sets its Properties as the Scene starts, with no `body`.
        - A color here is a signed 64-bit number, its 0xAARRGGBB shifted left by 32 bits. Leave it out for the type's own.

        ```json
    """.trimIndent() + "\n$EXAMPLE_SCENE\n```\n"
}
