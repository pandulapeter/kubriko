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

/**
 * The names of the files Kubriko Creator generates besides one per type, which no type may take.
 */
public object GeneratedNames {
    public const val ACTOR_TYPES: String = "GeneratedActorTypes"
    public const val WIRING: String = "KubrikoWiring"
    public const val SCENES: String = "GeneratedScenes"
    public const val SCENE_SETTINGS: String = "SceneSettings"
    public const val AUDIO: String = "GeneratedAudio"
    public const val SPRITES: String = "GeneratedSprites"
    public const val NAMED_ACTOR: String = "GeneratedNamedActor"
    public const val OTHER_ACTOR: String = "GeneratedOtherActor"
    public const val ACTOR_LISTS: String = "GeneratedActorLists"
    public const val SIGHT: String = "GeneratedSight"
    public const val MOVEMENT: String = "GeneratedMovement"
    public const val MARKER: String = "SceneMarker"
    public const val INTERACTION: String = "GeneratedInteraction"
    public const val SOLIDS: String = "GeneratedSolids"
    public const val NAVIGATION: String = "GeneratedNavigation"

    public const val CAST: String = "GeneratedCast"

    public const val CONVERSATIONS: String = "GeneratedConversations"
    public const val DIALOGUE: String = "GeneratedDialogue"
    /**
     * What [DIALOGUE] extends, with what Actors say in passing.
     */
    public const val SPEECH: String = "GeneratedSpeech"
    /**
     * What is said, by whom, and what a storyline's journal says.
     */
    public const val LINE: String = "GeneratedLine"

    /**
     * Where a storyline has got to ([EventType.BEAT]).
     */
    public const val STORYLINE: String = "GeneratedStoryline"
    public const val CONVERSATION_BOX: String = "GeneratedConversationBox"

    /**
     * What the conversations say, the one that is a resource rather than Kotlin ([GeneratedCodeLocation.generatedPathOf]).
     */
    public const val TEXTS: String = "GeneratedTexts"

    /**
     * What else the files of [DIALOGUE] and [SPEECH] declare, which have none of their own.
     */
    internal const val SPEAKER: String = "GeneratedSpeaker"
    internal const val REMARK: String = "GeneratedRemark"

    /**
     * What else the file of [LINE] declares, which has none of its own.
     */
    internal const val LINE_SPEAKER: String = "GeneratedLineSpeaker"

    /**
     * What a class with beats declares in itself: the numbers of its beats.
     */
    public const val BEATS: String = "Beats"

    /**
     * What else the file of [CONVERSATION_BOX] declares, which has none of its own.
     */
    internal const val REMARKS: String = "GeneratedRemarks"

    /**
     * What else the file of [CAST] declares, which has none of its own.
     */
    internal const val CAST_MEMBER: String = "GeneratedCastMember"

    /**
     * What else the file of [SOLIDS] declares, which has none of its own.
     */
    internal const val SOLID_GRID: String = "GeneratedSolidGrid"

    public val ALL: Set<String> = setOf(ACTOR_TYPES, WIRING, SCENES, SCENE_SETTINGS, AUDIO, SPRITES, NAMED_ACTOR, OTHER_ACTOR, ACTOR_LISTS, SIGHT, MOVEMENT, MARKER, INTERACTION, SOLIDS, NAVIGATION, CAST, CONVERSATIONS, DIALOGUE, CONVERSATION_BOX, SPEECH, LINE, STORYLINE, TEXTS)
}
