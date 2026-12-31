/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ColorValue
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MusicValue
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PauseAction
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.TextFont
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ManagerTypeCodeGeneratorTest {
    private val game = ManagerTypeDefinition(
        name = "Game",
        properties = listOf(PropertyDefinition.Number("score"), PropertyDefinition.Number("lives", initialValue = 3f), PropertyDefinition.Toggle("isOver")),
    )

    private fun generate(definition: ManagerTypeDefinition, actorTypeNames: List<String> = emptyList(), managerTypes: List<ManagerTypeDefinition> = listOf(definition)) =
        ManagerTypeCodeGenerator.generateManagerType(definition, "com.example.game", actorTypeNames, managerTypes)

    @Test
    fun propertiesAreComposeStateThatDoesNotBox() {
        val code = generate(game.copy(properties = game.properties + PropertyDefinition.Text("title", "Hi")))
        assertContains(code, "package com.example.game.generated\n")
        assertContains(code, "class Game(\n    private val isInSceneEditor: Boolean = false,\n) : Manager() {\n")
        assertContains(code, "    var score by mutableFloatStateOf(0f)\n")
        assertContains(code, "    var lives by mutableFloatStateOf(3f)\n")
        assertContains(code, "    var isOver by mutableStateOf(false)\n")
        assertContains(code, "    var title by mutableStateOf(\"Hi\")\n")
        assertContains(code, "import androidx.compose.runtime.getValue\n")
        assertContains(code, "import androidx.compose.runtime.setValue\n")
    }

    @Test
    fun aManagerWithoutEventsHasNoLifecycleOverridesOrLookups() {
        val code = generate(game)
        assertFalse("ActorManager" in code)
        assertFalse("ViewportManager" in code)
        assertFalse("onInitialize" in code)
        assertFalse("onUpdate" in code)
        assertFalse("Composable" in code)
    }

    @Test
    fun eventsRunWhenTheGameStartsAndEveryFrameButNotInTheSceneEditor() {
        val code = generate(
            game.copy(
                events = listOf(
                    EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.SetNumber("lives", NumberValue.Fixed(3f)))),
                    EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Number("lives", Comparison.LESS_OR_EQUAL, NumberValue.Fixed(0f))), BlockDefinition.SetToggle("isOver", ToggleValue.Fixed(true)))),
                ),
            ),
        )
        assertContains(code, "    override fun onInitialize(kubriko: Kubriko) {\n        if (isInSceneEditor) return\n        onGameStarted(kubriko)\n    }\n")
        assertContains(code, "    private fun onGameStarted(kubriko: Kubriko) {\n        lives = 3f\n    }\n")
        assertContains(code, "    override fun onUpdate(deltaTimeInMilliseconds: Int) {\n        if (isInSceneEditor || !stateManager.isRunning.value) return\n        onEveryFrame(deltaTimeInMilliseconds)\n    }\n")
        assertContains(code, "    private fun onEveryFrame(deltaTimeInMilliseconds: Int) {\n        if (lives <= 0f) {\n            isOver = true\n        }\n    }\n")
    }

    @Test
    fun aGameThatSavesStartsOnceItIsKnownWhetherThereIsASavedGame() {
        val started = EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.SetNumber("lives", NumberValue.Fixed(3f))))
        val everyFrame = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.ChangeNumber("score")))
        fun saving(vararg events: EventDefinition) = ManagerTypeCodeGenerator.generateManagerType(game.copy(events = events.toList()), "com.example.game", usesSaving = true)
        val both = saving(started, everyFrame)
        assertContains(both, "        if (_progress.isOpen) _start(kubriko) else _waitingToStart = kubriko\n    }\n\n    private fun _start(kubriko: Kubriko) {\n        _waitingToStart = null\n        onGameStarted(kubriko)\n")
        assertContains(both, "        if (isInSceneEditor || !_progress.isOpen) return\n        _waitingToStart?.let(::_start)\n        if (!stateManager.isRunning.value) return\n        onEveryFrame(deltaTimeInMilliseconds)\n")
        assertContains(saving(started), "        if (isInSceneEditor || !_progress.isOpen) return\n        _waitingToStart?.let(::_start)\n    }\n")
        val withoutStart = saving(everyFrame)
        assertContains(withoutStart, "        if (isInSceneEditor || !_progress.isOpen || !stateManager.isRunning.value) return\n")
        assertFalse("_waitingToStart" in withoutStart)
        assertFalse("_progress" in saving())
    }

    @Test
    fun onUpdateStaysTheSameSizeHoweverManyBlocksTheEventsHave() {
        fun onUpdate(blockCount: Int) = generate(game.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = List(blockCount) { BlockDefinition.ChangeNumber("score", NumberValue.Fixed(1f)) }))))
            .substringAfter("override fun onUpdate(deltaTimeInMilliseconds: Int) {\n")
            .substringBefore("\n    }")
        assertEquals(onUpdate(1), onUpdate(200))
    }

    @Test
    fun aKotlinBlocksImportsBecomeTheFilesImports() {
        val code = generate(game.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("import kotlin.math.sin\nscore = sin(score)"))))))
        val imports = code.lines().filter { it.startsWith("import ") }
        assertTrue("import kotlin.math.sin" in imports, code)
        assertEquals(imports.sorted(), imports)
        assertContains(code, "        run {\n            score = sin(score)\n        }\n")
    }

    @Test
    fun keysAndTimersWorkAsInActorTypes() {
        val code = generate(
            game.copy(
                events = listOf(
                    EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = listOf(BlockDefinition.StartTimer("timer2", NumberValue.Fixed(0.5f)))),
                    EventDefinition(EventType.TIMER_FINISHED, timer = "timer2", blocks = listOf(BlockDefinition.ChangeNumber("score", NumberValue.Fixed(1f)))),
                ),
            ),
        )
        assertContains(code, ") : Manager(), KeyboardInputAware {\n")
        assertContains(code, "    override fun onInitialize(kubriko: Kubriko) {\n        if (isInSceneEditor) return\n        actorManager.add(this)\n    }\n")
        assertContains(code, "    override fun onKeyPressed(key: Key) {\n        when (key) {\n            Key.Spacebar -> onKeyPressedSpacebar()\n        }\n    }\n")
        assertContains(code, "    private fun onKeyPressedSpacebar() {\n        timer2RemainingInMilliseconds = 500\n")
        assertFalse("KeyboardInputManager" in code)
        assertContains(code, "        if (timer2RemainingInMilliseconds < 0) {\n")
        assertContains(code, "            ${TimerNaming.hookName("timer2")}(deltaTimeInMilliseconds)\n")
        assertContains(code, "    private fun ${TimerNaming.hookName("timer2")}(deltaTimeInMilliseconds: Int) {\n        score += 1f\n    }\n")
    }

    @Test
    fun blocksThatNeedAnActorBecomeComments() {
        val code = generate(game.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetVelocity(NumberValue.Fixed(1f), NumberValue.Fixed(1f)), BlockDefinition.RemoveSelf, BlockDefinition.If(ConditionDefinition.Velocity()))))))
        assertContains(code, "        // This Block only works in an Actor type.\n        // This Block only works in an Actor type.\n        if (false) {\n")
    }

    @Test
    fun actorsAreAddedRelativeToTheScene() {
        val code = generate(game.copy(events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.AddActor(ActorTypeValue.Fixed("Ball"), NumberValue.Fixed(10f), NumberValue.Fixed(20f), isRelative = true))))), actorTypeNames = listOf("Ball"))
        assertContains(code, "        actorManager.add(Ball.metadata.instantiate(SceneOffset(10f.sceneUnit, 20f.sceneUnit)).restore())\n")
        assertContains(code, "import com.pandulapeter.kubriko.types.SceneOffset\n")
    }

    @Test
    fun textsAreShownByTheComposableWithTheirProperties() {
        val code = generate(
            game.copy(
                texts = listOf(
                    ScreenTextDefinition("Score: {score}", ScreenPosition.TOP_RIGHT, size = 30f, color = 0xFFFFFFFF),
                    ScreenTextDefinition("Game over", ScreenPosition.CENTER),
                ),
            ),
        )
        assertContains(code, "    @Composable\n    override fun Composable(windowInsets: WindowInsets) {\n")
        assertContains(code, "                modifier = Modifier.align(Alignment.TopEnd),\n                text = \"Score: \${score.asText()}\",\n                style = textStyle1,\n")
        assertContains(code, "    private val textStyle1 = TextStyle(color = Color(0xFFFFFFFF), fontSize = 30f.sp)\n")
        assertContains(code, "                modifier = Modifier.align(Alignment.Center),\n                text = \"Game over\",\n")
        assertContains(code, "    private fun Float.asText() = ")
        assertContains(code, "import androidx.compose.foundation.text.BasicText\n")
    }

    @Test
    fun aTextIsDrawnInItsFontAndLettersNamedInFullSoThatATypeCanBeCalledLikeTheirClasses() {
        val code = generate(
            game.copy(texts = listOf(ScreenTextDefinition("Hi", font = TextFont.MONOSPACE, isBold = true, isItalic = true), ScreenTextDefinition("Plain"))),
            actorTypeNames = listOf("FontFamily", "FontWeight", "FontStyle"),
        )
        assertContains(
            code,
            "    private val textStyle1 = TextStyle(color = Color(0xFF202020), fontSize = 24f.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, " +
                "fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)\n",
        )
        assertContains(code, "    private val textStyle2 = TextStyle(color = Color(0xFF202020), fontSize = 24f.sp)\n")
        assertFalse("import androidx.compose.ui.text.font" in code)
    }

    @Test
    fun aTextIsShownOnlyWhileItsConditionHoldsReadingComposeStateOfThisAndOtherManagers() {
        val hud = ManagerTypeDefinition(
            name = "Hud",
            texts = listOf(
                ScreenTextDefinition("Game over", ScreenPosition.CENTER, shownWhen = ConditionDefinition.Toggle("isOver", manager = "Game")),
                ScreenTextDefinition("Last life", ScreenPosition.CENTER, shownWhen = ConditionDefinition.Number("lives", Comparison.EQUAL, NumberValue.Fixed(1f), manager = "Game")),
                ScreenTextDefinition("Gone", ScreenPosition.TOP, shownWhen = ConditionDefinition.Toggle("missing")),
            ),
        )
        val code = generate(hud, managerTypes = listOf(hud, game))
        assertContains(
            code,
            "                if (gameManager.isOver) {\n                    BasicText(\n                        text = \"Game over\",\n                        style = textStyle1,\n                    )\n                }\n" +
                "                if (gameManager.lives == 1f) {\n                    BasicText(\n",
        )
        assertContains(code, "            if (false) {\n                BasicText(\n                    modifier = Modifier.align(Alignment.TopCenter),\n                    text = \"Gone\",\n")
        assertContains(code, "    private val gameManager by manager<Game>()\n")
    }

    @Test
    fun aTextConditionComparingWithAnotherManagersPropertyOrAnEdgeDeclaresWhatItReaches() {
        val hud = ManagerTypeDefinition(
            name = "Hud",
            properties = listOf(PropertyDefinition.Number("score")),
            texts = listOf(
                ScreenTextDefinition("Low", shownWhen = ConditionDefinition.Number("score", Comparison.LESS, NumberValue.Property("lives", manager = "Game"))),
                ScreenTextDefinition("Left", shownWhen = ConditionDefinition.Number("score", Comparison.LESS, NumberValue.Edge(SceneEdge.LEFT))),
            ),
        )
        val code = generate(hud, managerTypes = listOf(hud, game))
        assertContains(code, "if (score < gameManager.lives) {")
        assertContains(code, "    private val gameManager by manager<Game>()\n")
        assertContains(code, "    private val generatedScenes by manager<GeneratedScenes>()\n")
    }

    @Test
    fun textsSharingAPositionAreStackedInAColumnThereInTheirOrderEvenBesideATypeCalledColumn() {
        val code = generate(
            game.copy(
                texts = listOf(
                    ScreenTextDefinition("Score: {score}"),
                    ScreenTextDefinition("Paused", ScreenPosition.BOTTOM),
                    ScreenTextDefinition("Lives", ScreenPosition.TOP_LEFT),
                    ScreenTextDefinition("Level", ScreenPosition.BOTTOM_RIGHT),
                    ScreenTextDefinition("Time", ScreenPosition.BOTTOM_RIGHT),
                ),
            ),
            actorTypeNames = listOf("Column"),
        )
        assertContains(
            code,
            "        ) {\n" +
                "            androidx.compose.foundation.layout.Column(\n                modifier = Modifier.align(Alignment.TopStart),\n                horizontalAlignment = Alignment.Start,\n            ) {\n" +
                "                BasicText(\n                    text = \"Score: \${score.asText()}\",\n                    style = textStyle1,\n                )\n" +
                "                BasicText(\n                    text = \"Lives\",\n                    style = textStyle3,\n                )\n" +
                "            }\n" +
                "            BasicText(\n                modifier = Modifier.align(Alignment.BottomCenter),\n                text = \"Paused\",\n                style = textStyle2,\n            )\n" +
                "            androidx.compose.foundation.layout.Column(\n                modifier = Modifier.align(Alignment.BottomEnd),\n                horizontalAlignment = Alignment.End,\n            ) {\n",
        )
        assertFalse("import androidx.compose.foundation.layout.Column\n" in code)
    }

    @Test
    fun otherManagersAreReachedThroughTheirDelegates() {
        val level = ManagerTypeDefinition("Level", properties = listOf(PropertyDefinition.Number("number")))
        val code = generate(
            game.copy(
                events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.ChangeNumber("number", NumberValue.Fixed(1f), manager = "Level"), BlockDefinition.SetNumber("score", manager = "Game")))),
                texts = listOf(ScreenTextDefinition("Level {Level.number}")),
            ),
            managerTypes = listOf(game, level),
        )
        assertContains(code, "    private val levelManager by manager<Level>()\n")
        assertContains(code, "        levelManager.number += 1f\n        score = 0f\n")
        assertContains(code, "text = \"Level \${levelManager.number.asText()}\",")
        assertFalse("manager<Game>" in code)
    }

    @Test
    fun theKotlinUiIsTheComposableBodyWithItsImportsAndTheManagersItNames() {
        val level = ManagerTypeDefinition("Level", properties = listOf(PropertyDefinition.Number("number")))
        val hud = ManagerTypeDefinition("Hud")
        val code = generate(
            game.copy(kotlinUi = "import androidx.compose.foundation.layout.Column\nColumn {\n    if (!stateManager.isRunning.value) BasicText(\"\${levelManager.number}\")\n}\n"),
            managerTypes = listOf(game, level, hud),
        )
        assertContains(code, "    @Composable\n    override fun Composable(windowInsets: WindowInsets) {\n        Column {\n            if (!stateManager.isRunning.value) BasicText(\"\${levelManager.number}\")\n        }\n    }\n")
        assertContains(code, "import androidx.compose.foundation.layout.Column\n")
        assertContains(code, "import androidx.compose.foundation.layout.WindowInsets\n")
        assertContains(code, "    private val stateManager by manager<StateManager>()\n    private val levelManager by manager<Level>()\n")
        assertFalse("manager<Hud>" in code)
        assertFalse("ActorManager" in code)
        assertFalse("ViewportManager" in code)
        assertFalse("BasicText\n" in code)
        assertFalse("Box(" in code)
    }

    @Test
    fun theKotlinUiIsDrawnAfterTheTexts() {
        val code = generate(game.copy(texts = listOf(ScreenTextDefinition("{score}")), kotlinUi = "viewportManager.size.value\nactorManager.allActors.value"))
        assertContains(code, "            )\n        }\n        viewportManager.size.value\n        actorManager.allActors.value\n    }\n")
        assertContains(code, "    private val actorManager by manager<ActorManager>()\n    private val viewportManager by manager<ViewportManager>()\n")
        assertEquals(1, code.lines().count { it == "import androidx.compose.runtime.Composable" })
    }

    @Test
    fun theWiringCreatesEveryManagerInNameOrder() {
        val wiring = ManagerTypeCodeGenerator.generateWiring(listOf("Level", "Game"), "com.example.game")
        assertTrue(GeneratedFile.isUnchanged(wiring))
        assertContains(wiring, "object KubrikoWiring {\n")
        assertContains(wiring, "    var isLoggingEnabled = false\n")
        assertContains(
            wiring,
            "    fun createManagers(isInSceneEditor: Boolean = false, firstScene: String? = null): List<Manager> {\n" +
                "        val managers = listOf<Manager>(\n            Game(isInSceneEditor),\n            Level(isInSceneEditor),\n        )\n" +
                "        return listOf<Manager>(GeneratedStarts()) + listOf(GeneratedScenes(firstSceneOverride ?: firstScene, isInSceneEditor, managers.filterIsInstance<Actor>()), GeneratedActorLists()) + managers\n    }\n",
        )
        assertContains(ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game"), "        val managers = listOf<Manager>(\n        )\n")
        assertFalse("CollisionManager" in wiring || "KeyboardInputManager" in wiring)
    }

    @Test
    fun theWiringCreatesThePluginManagersTheGameUsesOutsideTheSceneEditor() {
        val wiring = ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game", PluginManagers(setOf("Ball"), usesKeyboard = true))
        assertContains(wiring, "import com.pandulapeter.kubriko.collision.CollisionManager\nimport com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager\n")
        assertContains(
            wiring,
            "        val pluginManagers = if (isInSceneEditor) {\n            emptyList()\n        } else {\n            listOf<Manager>(\n" +
                "                CollisionManager.newInstance(),\n                KeyboardInputManager.newInstance(),\n            )\n        }\n" +
                "        return listOf<Manager>(GeneratedStarts()) + pluginManagers + listOf(GeneratedScenes(firstSceneOverride ?: firstScene, isInSceneEditor, managers.filterIsInstance<Actor>()), GeneratedActorLists()) + managers\n",
        )
        assertFalse("CollisionManager" in ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game", PluginManagers(usesKeyboard = true)))
    }

    @Test
    fun sceneAndPauseBlocksUseTheGeneratedScenesAndTheStateManager() {
        val code = generate(
            game.copy(
                events = listOf(
                    EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.ENTER, blocks = listOf(BlockDefinition.GoToScene("level-2"), BlockDefinition.RestartScene, BlockDefinition.GoToScene())),
                    EventDefinition(EventType.KEY_PRESSED, key = KeyChoice.SPACE, blocks = PauseAction.entries.map { BlockDefinition.PauseGame(it) }),
                ),
            ),
        )
        assertContains(code, "import com.pandulapeter.kubriko.manager.StateManager\n")
        assertContains(code, "    private val actorManager by manager<ActorManager>()\n    private val stateManager by manager<StateManager>()\n    private val generatedScenes by manager<GeneratedScenes>()\n")
        assertContains(code, "        generatedScenes.goTo(\"level-2\")\n        generatedScenes.restart()\n        // Choose a Scene for this Block.\n")
        assertContains(
            code,
            "        stateManager.updateIsRunning(false)\n        stateManager.updateIsRunning(true)\n        stateManager.updateIsRunning(!stateManager.isRunning.value)\n",
        )
    }

    @Test
    fun audioBlocksUseTheGeneratedAudio() {
        val code = generate(game.copy(events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.PlayMusic(MusicValue.Fixed("files/music/theme.mp3")), BlockDefinition.PlayMusic())))))
        assertContains(code, "    private val generatedAudio by manager<GeneratedAudio>()\n")
        assertContains(code, "        generatedAudio.playMusic(\"files/music/theme.mp3\")\n        // Choose music for this Block.\n")
        assertFalse("GeneratedAudio" in generate(game.copy(events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.PlaySound()))))))
    }

    @Test
    fun theWiringCreatesTheAudioManagersOnlyForAGameThatPlaysAudio() {
        val wiring = ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game", PluginManagers(usesAudio = true))
        assertContains(wiring, "import com.pandulapeter.kubriko.audioPlayback.MusicManager\nimport com.pandulapeter.kubriko.audioPlayback.SoundManager\n")
        assertContains(wiring, "            listOf<Manager>(\n                MusicManager.newInstance(),\n                SoundManager.newInstance(),\n            )\n")
        assertContains(wiring, "listOf(GeneratedScenes(firstSceneOverride ?: firstScene, isInSceneEditor, managers.filterIsInstance<Actor>()), GeneratedActorLists(), GeneratedAudio(isInSceneEditor)) + managers\n")
        val withoutAudio = ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game", PluginManagers(usesKeyboard = true))
        assertFalse("audioPlayback" in withoutAudio || "GeneratedAudio" in withoutAudio)
    }

    @Test
    fun theWiringCreatesTheSpriteManagerAlsoForTheSceneEditorWhichHasNoneAndTheManagerLoadingTheSpritesAfterIt() {
        val wiring = ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game", PluginManagers(sprites = setOf("ball")))
        assertContains(wiring, "import com.pandulapeter.kubriko.sprites.SpriteManager\n")
        assertContains(wiring, "        return listOf<Manager>(GeneratedStarts()) + listOf(GeneratedScenes(firstSceneOverride ?: firstScene, isInSceneEditor, managers.filterIsInstance<Actor>()), GeneratedActorLists(), SpriteManager.newInstance(), GeneratedSprites()) + managers\n")
        assertFalse("SpriteManager" in ManagerTypeCodeGenerator.generateWiring(emptyList(), "com.example.game"))
    }

    @Test
    fun aPausedConditionInAKeyEventUsesTheStateManager() {
        val code = generate(
            game.copy(
                events = listOf(
                    EventDefinition(
                        EventType.KEY_PRESSED,
                        key = KeyChoice.ENTER,
                        blocks = listOf(BlockDefinition.If(ConditionDefinition.Paused(isPaused = false)), BlockDefinition.PauseGame(PauseAction.PAUSE), BlockDefinition.End),
                    ),
                ),
            ),
        )
        assertContains(code, "    private val stateManager by manager<StateManager>()\n")
        assertContains(code, "        if (stateManager.isRunning.value) {\n            stateManager.updateIsRunning(false)\n        }\n")
    }

    @Test
    fun aManagerWithoutUpdatesOrPauseBlocksDoesNotLookUpTheStateManager() {
        val code = generate(game.copy(events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.GoToScene())))))
        assertFalse("StateManager" in code)
        assertFalse("GeneratedScenes" in code)
    }

    @Test
    fun theHeaderNamesTheFolderOfTheDefinition() {
        val code = generate(game.copy(folder = "rules"))
        assertTrue(code.startsWith("// Generated by Kubriko Creator from .kubriko/managers/rules/Game.json."))
    }

    @Test
    fun theHeaderNamesTheDefinition() {
        val code = generate(game)
        assertTrue(code.startsWith("// Generated by Kubriko Creator from .kubriko/managers/Game.json."))
        assertTrue(GeneratedFile.isUnchanged(code))
        assertEquals(1, code.lines().count { it.startsWith("// Generated") })
    }

    @Test
    fun aTextShowingANumberGetsTheNumberTextFunction() {
        val withTitle = game.copy(properties = game.properties + PropertyDefinition.Text("title"))
        assertContains(generate(withTitle.copy(texts = listOf(ScreenTextDefinition("{score}")))), "    private fun Float.asText() = ")
        assertFalse("asText" in generate(withTitle.copy(texts = listOf(ScreenTextDefinition("{title}")))))
    }

    @Test
    fun aManagerWithoutColorsOfItsOwnStillImportsColorForABlockSettingAnothersColor() {
        val colored = ManagerTypeDefinition("Palette", properties = listOf(PropertyDefinition.Color("tint")))
        val hud = ManagerTypeDefinition(
            name = "Hud",
            properties = listOf(PropertyDefinition.Number("score")),
            events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.SetColorProperty("tint", ColorValue.Fixed(0xFF20C060), manager = "Palette")))),
        )
        val code = generate(hud, managerTypes = listOf(hud, colored))
        assertContains(code, "paletteManager.tint = Color(0xFF20C060)")
        assertContains(code, "import androidx.compose.ui.graphics.Color\n")
    }

    @Test
    fun aColorPropertysPlaceholderStaysAsItIsWritten() {
        val tinted = game.copy(properties = game.properties + PropertyDefinition.Color("tint"), texts = listOf(ScreenTextDefinition("Tint: {tint}, {score}")))
        assertContains(generate(tinted), "text = \"Tint: {tint}, ${'$'}{score.asText()}\",")
        assertContains(
            generate(tinted),
            "    private val _tint = mutableLongStateOf(Color(0xFFFFFFFF).value.toLong())\n    var tint: Color\n        get() = Color(_tint.longValue.toULong())\n" +
                "        set(value) {\n            _tint.longValue = value.value.toLong()\n        }\n",
        )
        assertFalse("var tint by" in generate(tinted))
    }

    @Test
    fun kotlinUiNamingRandomGetsKotlinsRandomUnlessItImportsOne() {
        val game = ManagerTypeDefinition("Game")
        assertContains(generate(game.copy(kotlinUi = "BasicText(Random.nextInt(6).toString())")), "import kotlin.random.Random\n")
        val ownRandom = generate(game.copy(kotlinUi = "import java.util.Random\nBasicText(Random().nextInt(6).toString())"))
        assertContains(ownRandom, "import java.util.Random\n")
        assertFalse("import kotlin.random.Random" in ownRandom)
    }

    @Test
    fun localValuesImportTheirTypesThoughNothingElseIsOfThem() {
        val locals = listOf(PropertyDefinition.Color("shade", 0xFF20C060), PropertyDefinition.Key("shortcut", KeyChoice.ENTER))
        val code = generate(ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.GAME_STARTED, locals = locals, blocks = listOf(BlockDefinition.Log("Started"))))))
        assertContains(code, "import androidx.compose.ui.graphics.Color\n")
        assertContains(code, "import androidx.compose.ui.input.key.Key\n")
    }

    @Test
    fun aTextShownWhileWhatItCannotFollowHoldsNeverShows() {
        val text = ScreenTextDefinition("Alone", shownWhen = ConditionDefinition.ActorCount("Enemy"))
        val code = generate(ManagerTypeDefinition("Game", texts = listOf(text)), actorTypeNames = listOf("Enemy"))
        assertContains(code, "if (false) {")
        assertFalse("ACTORS_" in code)
    }

    @Test
    fun handWrittenManagersOfOneNameAreLookedUpInFieldsOfTheirOwn() {
        fun word(name: String) = KotlinWord("$name.act", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "Act", owner = name, isInManager = true)
        val calls = listOf("a.Weather.act", "b.Weather.act", "a.SquadManager.act").map { BlockDefinition.CallBlock(it) }
        val game = ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = calls)))
        val code = ManagerTypeCodeGenerator.generateManagerType(game, "com.example.game", words = listOf(word("a.Weather"), word("b.Weather"), word("a.SquadManager")))
        assertContains(code, "        if (isInSceneEditor) return\n        _squadManager = kubriko.get()\n        _a_WeatherManager = kubriko.get()\n        _b_WeatherManager = kubriko.get()\n")
        assertContains(code, "        _b_WeatherManager.act()\n")
    }
}
