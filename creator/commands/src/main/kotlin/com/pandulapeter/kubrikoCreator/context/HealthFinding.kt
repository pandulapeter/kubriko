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

import com.pandulapeter.kubrikoCreator.actors.EndlessStates
import com.pandulapeter.kubrikoCreator.actors.SoundFormat

/**
 * Something about the game worth a look, found from Kubriko Creator's model of it ([HealthChecks]): not necessarily a
 * mistake, but often one.
 *
 * @param subject What it is about: an Actor type, a Property, a Scene, a page, an image, a sound, music, or a custom Event.
 * @param detail The Timer or the other Actor type it names, the place of the Block (`Ball#1.2`), or the Scene the game
 *   starts with, for the kinds that name one.
 * @param usage What a Kotlin Block uses that changed (`return`, or the name of a local it no longer has), or what a
 *   reference names that no longer exists.
 * @param place Where it is, when that is known more exactly than by its [subject], for the editor to word and to go to; the
 *   AI reads a Block's as [detail], in the notation its tools take.
 */
public data class HealthFinding(
    val kind: Kind,
    val subject: RelationSubject,
    val detail: String? = null,
    val usage: String? = null,
    val place: RelationPlace? = null,
) {
    public enum class Kind {
        /**
         * An Actor type that no Scene places and no Block adds, nor any type based on it.
         */
        UNUSED_ACTOR_TYPE,

        /**
         * A Scene no goToScene Block goes to, other than the one the game starts with: [detail], when the project's
         * settings name one that exists, and without it, any one of them may be.
         */
        UNREACHED_SCENE,

        /**
         * The Scene the game starts with ([subject], as the project's settings name it), which doesn't exist.
         */
        FIRST_SCENE_MISSING,

        /**
         * A Property nothing reads: no condition, Log Block, text, or Kotlin names it.
         */
        UNREAD_PROPERTY,

        /**
         * A timerFinished Event whose Timer no startTimer Block of the type's family starts, so it never fires.
         */
        TIMER_NEVER_STARTED,

        /**
         * A routine no startRoutine Block of the type's family starts, nor Kotlin, so it never runs.
         */
        ROUTINE_NEVER_STARTED,

        /**
         * A collision Event with an Actor type that is never there, so it never fires.
         */
        COLLISION_WITH_ABSENT_TYPE,

        /**
         * An actorAdded or actorRemoved Event about an Actor type that is never there, so it never fires.
         */
        REACTION_TO_ABSENT_TYPE,

        /**
         * An If Block counting the Actors of an Actor type that is never there, so the count is always 0.
         */
        COUNT_OF_ABSENT_TYPE,

        /**
         * An If Block measuring the distance to the nearest Actor of an Actor type that is never there, so it is always
         * endlessly far.
         */
        DISTANCE_TO_ABSENT_TYPE,

        /**
         * An If Block checking the state of the other Actor as one of an Actor type that is never there, so it never is one.
         */
        STATE_OF_ABSENT_TYPE,

        /**
         * A Block reading how long the other Actor has been in its state as one of an Actor type that is never there, so
         * it always reads 0.
         */
        TIME_IN_STATE_OF_ABSENT_TYPE,

        /**
         * A Block sensing the Actors of an Actor type that is never there, so it never finds one.
         */
        SENSING_OF_ABSENT_TYPE,

        /**
         * An If Block looking for the Actors of an Actor type that is never there, so it never sees one.
         */
        SIGHT_OF_ABSENT_TYPE,

        /**
         * A Block moving the Actor towards the nearest Actor of an Actor type that is never there, so it never moves.
         */
        PLACE_OF_ABSENT_TYPE,

        /**
         * A With Actors Block at [detail] running for the Actors named [usage], a name no Scene gives any of its type.
         */
        ACTOR_NAME_UNUSED,

        /**
         * A Block at [detail] going to the Marker named [usage], a name no Scene gives a Marker.
         */
        MARKER_NAME_UNUSED,

        /**
         * A Manager type's text, the one at [detail] counting from 1, shown only while a condition whose Property isn't
         * chosen yet, so it never shows.
         */
        TEXT_NEVER_SHOWN,

        /**
         * An Actor type with interaction Events in a project where no Actor type interacts, so they never run.
         */
        INTERACTION_WITHOUT_INTERACTOR,

        /**
         * An Actor type hearing about reach or being interacted with, whose Actors never offer an interaction.
         */
        INTERACTION_NEVER_OFFERED,

        /**
         * A Manager type extending a hand-written one, which the Kotlin file at [detail] looks up for an Actor in the Scene editor
         * too, where there is none ([SceneEditorLookupChecks]).
         */
        MANAGER_NOT_IN_SCENE_EDITOR,

        /**
         * A hand-written function, declared in the file at [detail], whose sentence another one, [usage], has too
         * ([KotlinSentenceChecks]).
         */
        KOTLIN_SENTENCE_TAKEN,

        /**
         * A Kotlin Block that uses `return` or a local its Event no longer has, now that each kind of Event runs in a
         * function of its own ([KotlinBlockScopeChecks]).
         */
        KOTLIN_BLOCK_SCOPE_CHANGED,

        /**
         * A Block, Event, placeholder, or parent of [subject] naming [usage], which no longer exists
         * ([MissingReferenceChecks]), at the place in [detail].
         */
        REFERENCE_MISSING,

        /**
         * A note among the Blocks of [subject], [usage], at the place in [detail]: something still to be made.
         */
        NOTE_LEFT,

        /**
         * An image among the pages that no page or document shows or links to ([PageImageChecks]).
         */
        UNUSED_PAGE_IMAGE,

        /**
         * A page showing the image at [usage], whose file is gone ([PageImageChecks]).
         */
        PAGE_IMAGE_MISSING,

        /**
         * A sound whose sample rate, [detail] Hz, is too high for Android 10 to load ([SoundChecks]).
         */
        SOUND_SAMPLE_RATE,

        /**
         * A sound of [detail] seconds, of which Android plays only the first [usage] ([SoundChecks]).
         */
        SOUND_TOO_LONG,

        /**
         * Music in a format the desktop doesn't play, though it gets the file ([SoundChecks]).
         */
        MUSIC_FORMAT,

        /**
         * An Actor type, Manager type, or Scene no page of the screenplay mentions ([ScreenplayChecks]).
         */
        UNMENTIONED,

        /**
         * A page mentioning the file at [usage], which is gone ([ScreenplayChecks]).
         */
        MENTION_MISSING,

        /**
         * A page without its `#` title ([ScreenplayChecks]).
         */
        PAGE_WITHOUT_TITLE,

        /**
         * A page without its one-sentence summary under its title ([ScreenplayChecks]).
         */
        PAGE_WITHOUT_SUMMARY,

        /**
         * A Planned item of a page, [detail], mentioning what already exists, so it may be built ([ScreenplayChecks]).
         */
        PLANNED_MAY_BE_BUILT,

        /**
         * A custom Event no type has an Event receiving, so sending it does nothing ([CustomEventChecks]).
         */
        UNRECEIVED_CUSTOM_EVENT,

        /**
         * A member of the cast no Scene places and no Block adds, so nothing about it ever happens.
         */
        CAST_MEMBER_NEVER_THERE,

        /**
         * A conversation no Block or Kotlin starts.
         */
        CONVERSATION_NEVER_STARTED,

        /**
         * A member of the cast, [detail], saying a line of a conversation, [usage], though they are never in the game.
         */
        SPEAKER_NEVER_THERE,

        /**
         * A question of a conversation with a single choice, at the place in [detail], where the player has nothing to choose.
         */
        SINGLE_CHOICE,

        /**
         * A Block of a conversation, at the place in [detail], after one that always goes elsewhere, so it is never reached.
         */
        UNREACHED_LINE,

        /**
         * A goToSection Block of a conversation, at the place in [detail], going to the section [usage], which the conversation doesn't
         * have, so it goes on with the Blocks after it.
         */
        SECTION_MISSING,

        /**
         * A beat no way through its storyline leads to ([StorylineChecks]).
         */
        BEAT_NEVER_REACHED,

        /**
         * A Block saving the game, in one no Block loads.
         */
        SAVED_GAME_NEVER_LOADED,

        /**
         * An Actor type ([subject]) whose Actors start in a state ([detail]) that carries an Actor, which they start
         * carrying nothing, so its Events wait until a Switch to Block hands it one: only a file edited by hand can make
         * one, since the commands refuse it.
         */
        CARRIED_BY_FIRST_STATE,

        /**
         * An Actor type whose states, [detail], switch to each other as they start, which never ends ([EndlessStates]).
         */
        STATES_SWITCH_ENDLESSLY,

        /**
         * A custom Event no Block or Kotlin sends, so the Events receiving it never run ([CustomEventChecks]).
         */
        UNSENT_CUSTOM_EVENT,

        /**
         * A custom Event whose receivers send it again at once, directly or through others, which never ends: only a file
         * edited by hand can make one, since the commands refuse it ([CustomEventChecks]).
         */
        CUSTOM_EVENT_LOOP,
    }

    /**
     * Whether it breaks the game, never ends, or names something that is gone, rather than only being worth a look.
     */
    public val isProblem: Boolean
        get() = when (kind) {
            Kind.FIRST_SCENE_MISSING,
            Kind.REFERENCE_MISSING,
            Kind.SECTION_MISSING,
            Kind.MENTION_MISSING,
            Kind.PAGE_IMAGE_MISSING,
            Kind.STATES_SWITCH_ENDLESSLY,
            Kind.CUSTOM_EVENT_LOOP,
            Kind.KOTLIN_SENTENCE_TAKEN,
            -> true
            // Ending only its Event may be what the Block is after, while a local that is gone doesn't compile.
            Kind.KOTLIN_BLOCK_SCOPE_CHANGED -> usage != KotlinBlockScopeChecks.RETURN
            Kind.UNUSED_ACTOR_TYPE,
            Kind.UNREACHED_SCENE,
            Kind.UNREAD_PROPERTY,
            Kind.UNRECEIVED_CUSTOM_EVENT,
            Kind.UNSENT_CUSTOM_EVENT,
            Kind.CAST_MEMBER_NEVER_THERE,
            Kind.CONVERSATION_NEVER_STARTED,
            Kind.BEAT_NEVER_REACHED,
            Kind.SAVED_GAME_NEVER_LOADED,
            Kind.SPEAKER_NEVER_THERE,
            Kind.SINGLE_CHOICE,
            Kind.UNREACHED_LINE,
            Kind.CARRIED_BY_FIRST_STATE,
            Kind.TIMER_NEVER_STARTED,
            Kind.ROUTINE_NEVER_STARTED,
            Kind.COLLISION_WITH_ABSENT_TYPE,
            Kind.REACTION_TO_ABSENT_TYPE,
            Kind.COUNT_OF_ABSENT_TYPE,
            Kind.DISTANCE_TO_ABSENT_TYPE,
            Kind.SENSING_OF_ABSENT_TYPE,
            Kind.SIGHT_OF_ABSENT_TYPE,
            Kind.PLACE_OF_ABSENT_TYPE,
            Kind.TIME_IN_STATE_OF_ABSENT_TYPE,
            Kind.STATE_OF_ABSENT_TYPE,
            Kind.ACTOR_NAME_UNUSED,
            Kind.MARKER_NAME_UNUSED,
            Kind.MANAGER_NOT_IN_SCENE_EDITOR,
            Kind.TEXT_NEVER_SHOWN,
            Kind.INTERACTION_WITHOUT_INTERACTOR,
            Kind.INTERACTION_NEVER_OFFERED,
            Kind.NOTE_LEFT,
            Kind.UNUSED_PAGE_IMAGE,
            Kind.SOUND_SAMPLE_RATE,
            Kind.SOUND_TOO_LONG,
            Kind.MUSIC_FORMAT,
            Kind.UNMENTIONED,
            Kind.PAGE_WITHOUT_TITLE,
            Kind.PAGE_WITHOUT_SUMMARY,
            Kind.PLANNED_MAY_BE_BUILT,
            -> false
        }

    override fun toString(): String = when (kind) {
        Kind.UNUSED_ACTOR_TYPE -> "$subject: no Scene places it and no Block adds it, nor any type based on it."
        Kind.UNREACHED_SCENE -> if (detail == null) {
            "$subject: no goToScene Block goes to it, which is fine if the game starts with it."
        } else {
            "$subject: no goToScene Block goes to it, and the game starts with $detail."
        }
        Kind.FIRST_SCENE_MISSING -> "$subject: the game starts with it, but it doesn't exist; create it, or choose another with set_project_settings' firstScene."
        Kind.UNREAD_PROPERTY -> "$subject: nothing reads it (no condition, Log Block, text, or Kotlin names it)."
        Kind.UNRECEIVED_CUSTOM_EVENT -> "$subject: no customEvent Event receives it, so sending it does nothing."
        Kind.UNSENT_CUSTOM_EVENT -> "$subject: no sendEvent Block sends it, so the Events receiving it never run."
        Kind.CAST_MEMBER_NEVER_THERE -> "$subject: no Scene places it and no Block adds it, so what the Blocks say of it never happens."
        Kind.CONVERSATION_NEVER_STARTED -> "$subject: no startConversation Block starts it, so it is never held."
        Kind.SPEAKER_NEVER_THERE -> "$subject: $detail has lines in it, but no Scene places $detail and no Block adds it."
        Kind.SINGLE_CHOICE -> "$detail: the only choice there, so the player has nothing to choose; add another choice after its end, or make it a line."
        Kind.UNREACHED_LINE -> "$detail: never reached, since the Block before it always goes elsewhere; put a section Block before it that something goes to, or remove it."
        Kind.SECTION_MISSING -> "$detail: goes to the section $usage, which the conversation doesn't have, so it goes on with the Blocks after it; name a section Block so, or go to another."
        Kind.BEAT_NEVER_REACHED -> "$subject: its storyline never gets there: the beats before it end it, go elsewhere, or are never reached themselves, and no goToBeat Block of a reached beat leads to it."
        Kind.SAVED_GAME_NEVER_LOADED -> "$subject: saves the game, but no loadGame Block ever loads it."
        Kind.CUSTOM_EVENT_LOOP -> "$subject: the Events receiving it send it again at once, which never ends; move a Send to another Event."
        Kind.CARRIED_BY_FIRST_STATE -> "$subject: its Actors start in $detail, which carries an Actor, so they start carrying nothing and its Events don't run until a switchState Block hands it one; put another state first."
        Kind.STATES_SWITCH_ENDLESSLY -> "$subject: its states switch to each other as they start, which never ends ($detail); put a switchState Block of theirs in an if, or in another Event."
        Kind.TIMER_NEVER_STARTED -> "$subject: the timerFinished Event of $detail never fires, since no startTimer Block of its family starts it."
        Kind.ROUTINE_NEVER_STARTED -> "$subject: the routine $detail never runs, since no startRoutine Block of its family starts it."
        Kind.COLLISION_WITH_ABSENT_TYPE -> "$subject: the collision Event with $detail never fires, since no Scene places $detail and no Block adds it."
        Kind.REACTION_TO_ABSENT_TYPE -> "$subject: the actorAdded and actorRemoved Events about $detail never fire, since no Scene places $detail and no Block adds it."
        Kind.COUNT_OF_ABSENT_TYPE -> "$subject: counting the Actors of $detail always gives 0, since no Scene places $detail and no Block adds it."
        Kind.DISTANCE_TO_ABSENT_TYPE -> "$subject: the nearest Actor of $detail is always endlessly far, since no Scene places $detail and no Block adds it."
        Kind.SENSING_OF_ABSENT_TYPE -> "$subject: no Actor of $detail is ever near, since no Scene places $detail and no Block adds it, so its distance is endlessly far and its count 0."
        Kind.SIGHT_OF_ABSENT_TYPE -> "$subject: no Actor of $detail is ever seen, since no Scene places $detail and no Block adds it."
        Kind.PLACE_OF_ABSENT_TYPE -> "$subject: there is never an Actor of $detail to move towards, since no Scene places $detail and no Block adds it, so the Block goes on at once."
        Kind.TIME_IN_STATE_OF_ABSENT_TYPE -> "$subject: the time the other Actor has been in its state as a $detail is always 0, since no Scene places $detail and no Block adds it."
        Kind.STATE_OF_ABSENT_TYPE -> "$subject: the other Actor is never a $detail in any of its states, since no Scene places $detail and no Block adds it."
        Kind.ACTOR_NAME_UNUSED -> "$detail: runs for no Actor, since no Scene has one of its type named \"$usage\"; name one with set_actor_values."
        Kind.MARKER_NAME_UNUSED -> "$detail: goes nowhere, since no Scene has a Marker named \"$usage\"; place one with place_actor (actorType SceneMarker) and name it with set_actor_values."
        Kind.MANAGER_NOT_IN_SCENE_EDITOR -> "$subject: $detail looks it up in the Scene editor too, which doesn't have it, since its parent is written in Kotlin; look it up only where GeneratedScenes.isInSceneEditor is false."
        Kind.KOTLIN_SENTENCE_TAKEN -> "$subject: $usage has the same sentence, so Blocks can't tell them apart; change one of them in $detail."
        Kind.TEXT_NEVER_SHOWN -> "$subject: text $detail never shows, since the condition it is shown while has no Property chosen."
        Kind.INTERACTION_WITHOUT_INTERACTOR -> "$subject: its interaction Events never run, since no Actor type interacts; make one interact (interacts)."
        Kind.INTERACTION_NEVER_OFFERED -> "$subject: its inReach, outOfReach, and interactedWith Events never run, since it never offers an interaction; add an offerInteraction Event with an Offer (offerInteraction) Block."
        Kind.REFERENCE_MISSING -> "$detail: names $usage, which no longer exists."
        Kind.NOTE_LEFT -> "$detail: unfinished, as its note Block says${usage?.let { ": \"$it\"" }.orEmpty()}; put the Blocks doing it in its place."
        Kind.UNUSED_PAGE_IMAGE -> "$subject: no page or document shows it."
        Kind.PAGE_IMAGE_MISSING -> "$subject: shows $usage, which is gone."
        Kind.SOUND_SAMPLE_RATE -> "$subject: silent on Android 10, which can't load a sample rate of $detail Hz; save it over itself at ${SoundFormat.MAXIMUM_SAMPLE_RATE} Hz or less."
        Kind.SOUND_TOO_LONG -> "$subject: Android plays only the first $usage of its $detail seconds; save a shorter one over it, or use music (an .mp3 file) instead."
        Kind.MUSIC_FORMAT -> "$subject: silent on the desktop, which plays only .mp3 music; add it saved as an .mp3 file, use that instead, and delete this one."
        Kind.UNMENTIONED -> "$subject: no page of the screenplay mentions it."
        Kind.MENTION_MISSING -> "$subject: mentions $usage, which is gone."
        Kind.PAGE_WITHOUT_TITLE -> "$subject: has no # title."
        Kind.PAGE_WITHOUT_SUMMARY -> "$subject: has no one-sentence summary under its title."
        Kind.PLANNED_MAY_BE_BUILT -> "$subject: the Planned item \"$detail\" mentions what already exists, so it may be built."
        Kind.KOTLIN_BLOCK_SCOPE_CHANGED -> if (usage == KotlinBlockScopeChecks.RETURN) {
            "$detail: return in this Kotlin Block now ends only this Event's Blocks (and those of the type's later Events of the same kind), not the rest of the frame or the other collisions."
        } else {
            "$detail: this Kotlin Block uses $usage, which its Event no longer has; read it from body or kubriko instead."
        }
    }
}
