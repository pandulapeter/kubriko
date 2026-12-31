/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BlockTypeNamingTest {

    @Test
    fun namesAreKotlinClassNames() {
        listOf("Ball", "Enemy2", "PlayerShip").forEach { assertNull(BlockTypeNaming.validate(it, emptyList()), it) }
        assertEquals(NameProblem.NAME_EMPTY, BlockTypeNaming.validate("", emptyList()))
        listOf("ball", "2Ball").forEach { assertEquals(NameProblem.TYPE_FIRST_CHARACTER, BlockTypeNaming.validate(it, emptyList()), it) }
        listOf("Player Ship", "Player-Ship", "Player_1").forEach { assertEquals(NameProblem.TYPE_CHARACTERS, BlockTypeNaming.validate(it, emptyList()), it) }
        listOf("Ballé", "Árnyék", "Bal\u0301l", "Ninja忍者").forEach { assertEquals(NameProblem.NAME_LETTER_BEYOND_A_TO_Z, BlockTypeNaming.validate(it, emptyList()), it) }
    }

    @Test
    fun namesTheGeneratedCodeAlreadyUsesAreReserved() {
        listOf("GeneratedActorTypes", "KubrikoWiring", "GeneratedScenes", "GeneratedStarts", "GeneratedSceneHold", "SceneSettings", "SceneMarker", "GeneratedAudio", "StateManager", "State", "Color").forEach {
            assertEquals(NameProblem.TYPE_RESERVED, BlockTypeNaming.validate(it, emptyList()), it)
        }
    }

    @Test
    fun managerTypesCantBeNamedAfterALookupTheGeneratedCodeHasAlready() {
        listOf("Viewport", "KeyboardInput", "Sprite").forEach { name ->
            assertEquals(NameProblem.TYPE_RESERVED, BlockTypeNaming.validate(name, emptyList(), BlockTypeKind.MANAGER), name)
            assertNull(BlockTypeNaming.validate(name, emptyList(), BlockTypeKind.ACTOR), name)
        }
    }

    @Test
    fun kotlinsOwnTypesAndEveryClassTheGeneratedCodeImportsAreReserved() {
        val imported = listOf(
            "Color", "DrawScope", "BoxBody", "Visible", "Editable", "EditableMetadata", "Exposed", "Serializable", "SerializableBoxBody",
            "SerializableColor", "SceneSize", "SerialName", "Json", "FilterQuality", "IntSize", "SpriteManager", "AnimatedSprite", "Key", "KeyboardInputAware",
            "KeyboardInputManager",
        )
        (imported + listOf("Float", "String", "Unit", "CollisionManager")).forEach {
            assertEquals(NameProblem.TYPE_RESERVED, BlockTypeNaming.validate(it, emptyList()), it)
        }
    }

    @Test
    fun everyClassTheEveryBlockProjectsGeneratedCodeImportsIsReserved() {
        val root = createTempDirectory().toFile()
        try {
            File(root, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.integration" }""")
            File(root, "src/commonMain/composeResources/drawable/every-block.png").apply { parentFile.mkdirs() }.createNewFile()
            val store = assertNotNull(BlockTypeStore.open(root))
            EveryBlockTypes.all.forEach(store::save)
            store.regenerateAll()
            val written = EveryBlockTypes.all.flatMap { type ->
                type.events.flatMap { it.blocks }.filterIsInstance<BlockDefinition.Kotlin>().map { it.code } + listOfNotNull((type as? ManagerTypeDefinition)?.kotlinUi)
            }.flatMapTo(HashSet()) { KotlinUi.splitImports(it).first }
            val imported = File(root, store.generatedPath).walkTopDown().filter { it.isFile }
                .flatMap { file -> file.readLines().filter { it.startsWith("import ") }.map { it.removePrefix("import ") } }
                .filter { it !in written }
                .map { it.substringAfter(" as ", missingDelimiterValue = it).substringAfterLast('.') }
                .filter { it.first().isUpperCase() }
                .toSortedSet()
            imported.forEach { assertEquals(NameProblem.TYPE_RESERVED, BlockTypeNaming.validate(it, emptyList()), it) }
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun theNamesWindowsKeepsForDevicesAreRefusedForTypesAndCustomEvents() {
        listOf("Con", "Aux", "Nul", "Prn", "Com1", "Lpt9").forEach { name ->
            assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, BlockTypeNaming.validate(name, emptyList()), name)
            assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, BlockTypeNaming.validate(name, emptyList(), BlockTypeKind.MANAGER), name)
            assertEquals(NameProblem.NAME_RESERVED_ON_WINDOWS, CustomEventNaming.validate(name, emptyList()), name)
        }
        listOf("Console", "Com10", "Auxiliary").forEach { assertNull(BlockTypeNaming.validate(it, emptyList()), it) }
    }

    @Test
    fun aNameIsReadInWords() {
        val names = listOf("TownCrier", "Baker", "NPCGuard", "Level2Boss", "Guard2", "R2D2", "Gate7B", "")
        assertEquals(listOf("Town Crier", "Baker", "NPC Guard", "Level 2 Boss", "Guard 2", "R2D2", "Gate 7B", ""), names.map(BlockTypeNaming::wordsOf))
    }

    @Test
    fun namesMustBeUniqueIgnoringCase() {
        assertEquals(NameProblem.TYPE_TAKEN, BlockTypeNaming.validate("Ball", listOf("Ball")))
        assertEquals(NameProblem.TYPE_TAKEN, BlockTypeNaming.validate("BALL", listOf("Ball")))
        assertNull(BlockTypeNaming.validate("Balls", listOf("Ball")))
    }
}
