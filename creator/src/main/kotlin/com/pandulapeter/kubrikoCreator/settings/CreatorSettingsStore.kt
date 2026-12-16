/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.settings

import com.pandulapeter.kubrikoCreator.foundation.JsonFileStore
import com.pandulapeter.kubrikoCreator.foundation.settingsDirectory
import com.pandulapeter.kubrikoCreator.foundation.valueOrNull
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonTransformingSerializer
import java.io.File
import kotlin.math.abs

/**
 * Keeps [CreatorSettings] in [file]. A missing or unreadable file means the defaults, a choice this version doesn't know
 * (a theme of a later one) or a value that isn't of its setting's kind (a text where a number goes) its own default (one panel's size only that panel's),
 * and an interface scale, AI follow delay, number of projects whose conversations are kept, or
 * Scene grid size that isn't offered the closest one that is. A save that can't be written leaves the settings applying
 * until Kubriko Creator quits.
 */
internal class CreatorSettingsStore(
    file: File,
) {
    private val store = JsonFileStore(
        file = file,
        serializer = SettingBySettingSerializer,
        json = json,
    )

    fun load(): CreatorSettings = store.read().valueOrNull()?.normalized() ?: CreatorSettings()

    fun save(settings: CreatorSettings) {
        store.write(settings)
    }

    /**
     * Applies [changes], in order, to what the file holds when it is written, so that what another Kubriko Creator saved
     * to the other settings is kept. A missing or broken file gets [fallback], this process's settings, rather than the
     * defaults with only these changes.
     */
    fun save(changes: List<(CreatorSettings) -> CreatorSettings>, fallback: CreatorSettings) {
        store.update { current -> current?.normalized()?.let { changes.fold(it) { settings, change -> change(settings) } } ?: fallback }
    }

    private fun CreatorSettings.normalized() = copy(
        interfaceScale = closestInterfaceScale(interfaceScale),
        aiFollowDelayInMillis = closestAiFollowDelay(aiFollowDelayInMillis),
        conversationProjectsKept = closestConversationProjectLimit(conversationProjectsKept),
        sceneGridSize = closestSceneGridSize(sceneGridSize),
    )

    /**
     * Reads the settings without the values that can't be read as their setting, so that one of them resets only itself,
     * and a setting that holds a value per name (the panel sizes) without only the ones that can't be read.
     */
    private object SettingBySettingSerializer : JsonTransformingSerializer<CreatorSettings>(CreatorSettings.serializer()) {
        override fun transformDeserialize(element: JsonElement) = if (element is JsonObject) {
            JsonObject(element.mapNotNull { (name, value) -> readablePartOf(name, value)?.let { name to it } }.toMap())
        } else {
            element
        }

        private fun readablePartOf(name: String, value: JsonElement): JsonElement? = when {
            isReadable(name, value) -> value
            value is JsonObject -> JsonObject(value.filter { entry -> isReadable(name, JsonObject(mapOf(entry.toPair()))) }).takeIf { isReadable(name, it) }
            else -> null
        }

        private fun isReadable(name: String, value: JsonElement) = try {
            json.decodeFromJsonElement(CreatorSettings.serializer(), JsonObject(mapOf(name to value)))
            true
        } catch (_: SerializationException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    companion object {
        private val json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = true
        }

        fun default() = CreatorSettingsStore(File(settingsDirectory(), "settings.json"))

        fun closestInterfaceScale(scale: Float) = CreatorSettings.interfaceScales.minBy { abs(it - scale) }

        fun closestAiFollowDelay(delayInMillis: Int) = CreatorSettings.aiFollowDelays.minBy { abs(it.toLong() - delayInMillis) }

        fun closestConversationProjectLimit(limit: Int) = CreatorSettings.conversationProjectLimits.minBy { abs(it.toLong() - limit) }

        fun closestSceneGridSize(size: Int) = CreatorSettings.sceneGridSizes.minBy { abs(it.toLong() - size) }
    }
}
