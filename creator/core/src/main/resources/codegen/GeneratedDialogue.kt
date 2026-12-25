/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor

/**
 * An Actor whose Blocks react to the conversations it is in.
 */
interface GeneratedSpeaker : Actor {
    fun _onConversationStarted() = Unit

    fun _onConversationEnded() = Unit
}

/**
 * Plays the conversations of the game, one at a time, on the game's own time: a paused game holds them. What is being said is
 * Compose state, for the Composable that shows it, which answers through [advance] and [choose]. What is asked of it is done
 * at the next frame, whichever thread asks.
 *
 * @param isInSceneEditor True in the Scene editor, where none plays.
 */
abstract class GeneratedDialogue(isInSceneEditor: Boolean) : GeneratedSpeech(isInSceneEditor) {

    /**
     * The conversation being held, or empty for none.
     */
    var conversation by mutableStateOf("")
        private set

    /**
     * What is being said, or null while nothing is.
     */
    var line by mutableStateOf<GeneratedLine?>(null)
        private set

    /**
     * How much of [line] was said so far, from 0 to 1.
     */
    var saidPart by mutableFloatStateOf(1f)
        private set

    /**
     * What the player can choose from, empty while there is nothing to choose.
     */
    var choices by mutableStateOf(emptyList<GeneratedLine>())
        private set

    /**
     * The one of [choices] that [advance] picks, which [highlight] moves, for a game played with keys or a gamepad.
     */
    var highlightedChoice by mutableIntStateOf(0)
        private set

    /**
     * How many letters of a line are said in a second; 0 says each at once.
     */
    var lettersPerSecond = 40f

    /**
     * Whether what is said is drawn in the text box every game with conversations has ([GeneratedConversationBox]). A game
     * whose own Composable draws it instead sets it to false.
     */
    var showsTextBox by mutableStateOf(true)

    /**
     * Whether a conversation is being held, or about to be.
     */
    val isPlaying: Boolean get() = withLock { startedRuns > endedRuns }

    /**
     * Whether [conversation] is the one being held, or about to be.
     */
    fun isHeld(conversation: String): Boolean = withLock { startedRuns > endedRuns && (nextConversation ?: this.conversation) == conversation }

    /**
     * Whether the last conversation that ended was cut short: a speaker of it was removed, the Scene changed, or a Block ended it.
     */
    var wasInterrupted = false
        private set

    /**
     * Where the conversation has got to, -1 while there is none, and how many were started or ended.
     */
    protected var _routineStep = -1
    protected var _routineRun = 0

    /**
     * The Actor the conversation was started with, or null for none.
     */
    protected var _partner: Actor? = null
        private set
    private lateinit var cast: GeneratedCast
    private var startedRuns = 0
    private var endedRuns = 0

    /**
     * The conversation started last, until it begins at the next frame, with the Scene it was started in, whose end is its own too,
     * and whether its partner was in the game by then.
     */
    private var nextConversation: String? = null
    private var nextPartner: Actor? = null
    private var nextScene = 0
    private var wasNextPartnerHere = false
    private var following: String? = null
    private var followingPartner: Actor? = null
    private var isEndAsked = false
    private var isAdvanceAsked = false
    private var chosen = NONE
    private var highlightAsked = 0
    private var participants = emptyList<Actor>()
    private var actorsLookedThrough: List<Actor>? = null
    private var wereHere = false
    private var awaitedFor = 0f
    private var sceneAtStart = 0
    private var wasPartnerHere = false
    private var letters = 0
    private var saidFor = 0f
    private var secondsToSay = 0f
    private var isBeforeChoices = false
    private val offeredNumbers = mutableListOf<Int>()
    private val offeredLines = mutableListOf<GeneratedLine>()

    override fun onInitialize(kubriko: Kubriko) {
        super.onInitialize(kubriko)
        cast = GeneratedCast.of(kubriko)
    }

    /**
     * Runs the Blocks of [conversation] until something in it takes time.
     */
    protected abstract fun play(conversation: String, deltaTimeInMilliseconds: Int)

    /**
     * The members of the cast who speak in [conversation].
     */
    protected abstract fun castOf(conversation: String): List<String>

    /**
     * Who the member of the cast called [member] is to the player, or null if there is no such member.
     */
    protected abstract fun speakerOf(member: String): GeneratedLineSpeaker?

    /**
     * Told what happens to the conversations, for Kubriko Creator's console.
     */
    protected open fun _log(message: String) = Unit

    /**
     * What tells one Scene from the one after it.
     */
    protected abstract val sceneNumber: Int

    /**
     * Starts [conversation] with [partner], unless another one of this Scene is being held: one of the last Scene is over, even if
     * it is only cut short at the next frame.
     *
     * @return The number of the conversation, for [isOver], or -1 if it wasn't started.
     */
    fun start(conversation: String, partner: Actor? = null): Int {
        if (isInSceneEditor) return NONE
        // The game's own code may start one before this Manager is initialized, when there is no Scene yet.
        val isInitialized = ::cast.isInitialized
        val isPartnerHere = isInitialized && partner != null && _actorManager.allActors.value.contains(partner)
        return withLock {
            val scene = if (isInitialized) sceneNumber else 0
            if (startedRuns > endedRuns && nextScene == scene) {
                NONE
            } else {
                nextConversation = conversation
                nextPartner = partner
                nextScene = scene
                wasNextPartnerHere = isPartnerHere
                // Asked of the one this takes the place of.
                isEndAsked = false
                ++startedRuns
            }
        }
    }

    /**
     * Whether the conversation [start] gave [number] to has ended.
     */
    fun isOver(number: Int): Boolean = withLock { endedRuns >= number }

    /**
     * Cuts the conversation short, if one is being held.
     */
    fun end() = withLock { if (startedRuns > endedRuns) isEndAsked = true }

    /**
     * Goes on: says the rest of the line at once, picks the highlighted choice, or goes on to the next line.
     */
    fun advance() = withLock { isAdvanceAsked = true }

    /**
     * Picks the choice at [index] of [choices]; one there isn't does nothing.
     */
    fun choose(index: Int) = withLock { chosen = index }

    /**
     * Moves [highlightedChoice] by [count], going round from the last to the first.
     */
    fun highlight(count: Int) = withLock { highlightAsked += count }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        super.onUpdate(deltaTimeInMilliseconds)
        if (isInSceneEditor || !_stateManager.isRunning.value) return
        if (conversation.isEmpty()) begin()
        if (conversation.isEmpty()) return
        val isCutShort = withLock { isEndAsked } || sceneAtStart != sceneNumber || isSomeoneGone(deltaTimeInMilliseconds / 1_000f)
        if (!isCutShort) {
            saidFor += deltaTimeInMilliseconds / 1_000f
            applyHighlight()
            play(conversation, deltaTimeInMilliseconds)
            withLock {
                isAdvanceAsked = false
                chosen = NONE
            }
            updateSaidPart()
        }
        if (isCutShort || _routineStep < 0) finish(isCutShort)
    }

    override fun onDispose() {
        super.onDispose()
        clear()
    }

    private fun begin() {
        var started: String? = null
        var isOneReplaced = false
        withLock {
            started = nextConversation
            if (started != null) {
                isOneReplaced = endedRuns < startedRuns - 1
                endRun()
                _partner = nextPartner
                sceneAtStart = nextScene
                wasPartnerHere = wasNextPartnerHere
                nextConversation = null
                nextPartner = null
                isAdvanceAsked = false
                chosen = NONE
                highlightAsked = 0
            }
        }
        val name = started ?: return
        if (isOneReplaced) wasInterrupted = true
        if (sceneAtStart != sceneNumber || isPartnerGone(_actorManager.allActors.value)) {
            _log("The conversation $name was cut short.")
            clear()
            wasInterrupted = true
            withLock { endRun() }
            return
        }
        conversation = name
        participants = (listOfNotNull(_partner) + castOf(name).flatMap(cast::actorsOf)).distinct()
        wereHere = false
        awaitedFor = 0f
        actorsLookedThrough = null
        _routineStep = 0
        _routineRun++
        _log("The conversation $name started.")
        for (index in participants.indices) (participants[index] as? GeneratedSpeaker)?._onConversationStarted()
    }

    /**
     * Whether the Actor the conversation was started with, in the game by then, was removed since.
     */
    private fun isPartnerGone(actors: List<Actor>): Boolean {
        val partner = _partner
        return wasPartnerHere && partner != null && !actors.contains(partner)
    }

    /**
     * Counts every conversation as over but one that was started meanwhile. Called only under the lock.
     */
    private fun endRun() {
        endedRuns = if (nextConversation == null) startedRuns else startedRuns - 1
    }

    /**
     * Whether one of the [participants] was removed. One whose added Event started the conversation is in the game's list only a
     * moment later, unless it is removed before that.
     */
    private fun isSomeoneGone(seconds: Float): Boolean {
        if (!wereHere) awaitedFor += seconds
        val actors = _actorManager.allActors.value
        if (actors === actorsLookedThrough) return !wereHere && awaitedFor >= LONGEST_ADDING
        actorsLookedThrough = actors
        if (isPartnerGone(actors)) return true
        var areHere = true
        for (index in participants.indices) if (!actors.contains(participants[index])) areHere = false
        if (areHere) wereHere = true
        return !areHere && (wereHere || awaitedFor >= LONGEST_ADDING)
    }

    private fun finish(isCutShort: Boolean) {
        _log("The conversation $conversation ${if (isCutShort) "was cut short" else "ended"}.")
        val heard = participants
        val next = following.takeUnless { isCutShort }
        val partner = followingPartner.takeUnless { isCutShort }
        clear()
        _routineRun++
        wasInterrupted = isCutShort
        val isPartnerHere = partner != null && _actorManager.allActors.value.contains(partner)
        withLock {
            endRun()
            if (next != null && nextConversation == null) {
                startedRuns++
                nextConversation = next
                nextPartner = partner
                nextScene = sceneAtStart
                wasNextPartnerHere = isPartnerHere
            }
        }
        val actors = _actorManager.allActors.value
        for (index in heard.indices) if (actors.contains(heard[index])) (heard[index] as? GeneratedSpeaker)?._onConversationEnded()
    }

    private fun clear() {
        conversation = ""
        line = null
        saidPart = 1f
        choices = emptyList()
        offeredNumbers.clear()
        offeredLines.clear()
        participants = emptyList()
        actorsLookedThrough = null
        _partner = null
        following = null
        followingPartner = null
        _routineStep = -1
        withLock {
            // Otherwise asked of the one started meanwhile.
            if (nextConversation == null) isEndAsked = false
            isAdvanceAsked = false
            chosen = NONE
        }
    }

    /**
     * Has [conversation] start with [partner] once this one, which ends now, is over.
     */
    protected fun _goOnWith(conversation: String, partner: Actor? = null) {
        following = conversation
        followingPartner = partner
    }

    /**
     * The Actor the conversation is held with as a speaker: as the member of the cast it is, or else called [name].
     */
    protected fun _other(name: String, key: String? = null): GeneratedLineSpeaker = (_partner as? GeneratedCastMember)?.castMember?.let(::speakerOf) ?: GeneratedLineSpeaker(name, key = key)

    /**
     * Says [line] for [seconds] once all of it is said, or until the player goes on if they are 0
     * or less; one [isBeforeChoices] stays while they are shown.
     */
    protected fun _say(line: GeneratedLine, seconds: Float = 0f, isBeforeChoices: Boolean = false) {
        this.line = line
        letters = line.text.length
        this.isBeforeChoices = isBeforeChoices
        secondsToSay = seconds
        saidFor = 0f
        updateSaidPart()
    }

    /**
     * Whether [_say]'s line is over.
     */
    protected fun _isSaid(): Boolean {
        val sayingTakes = if (lettersPerSecond > 0f) letters / lettersPerSecond else 0f
        val isAdvancing = takeAdvance()
        val isShownWhole = saidFor >= sayingTakes
        if (!isShownWhole && isAdvancing) saidFor = sayingTakes
        if (isBeforeChoices) return isShownWhole || isAdvancing
        val isOver = isShownWhole && (isAdvancing || (secondsToSay > 0f && saidFor >= sayingTakes + secondsToSay))
        if (isOver) line = null
        return isOver
    }

    /**
     * Adds [choice] to what [_offer] offers next, under [number].
     */
    protected fun _addChoice(number: Int, choice: GeneratedLine) {
        offeredNumbers += number
        offeredLines += choice
    }

    /**
     * Offers the player the choices [_addChoice] added. What was chosen before they are shown answers none of them.
     */
    protected fun _offer() {
        withLock { chosen = NONE }
        highlightedChoice = 0
        choices = offeredLines.toList()
        offeredLines.clear()
    }

    /**
     * The number of what the player chose, or -1 while they haven't, or -2 once they went on where there was nothing to choose.
     */
    protected fun _chosen(): Int {
        val isAdvancing = takeAdvance()
        if (choices.isEmpty()) {
            if (!isAdvancing && line != null) return NONE
            line = null
            return NOTHING_TO_CHOOSE
        }
        // Taken, so that a question asked again on this very frame waits for an answer of its own.
        val picked = withLock { chosen.also { chosen = NONE } }
        val index = if (picked in choices.indices) picked else if (isAdvancing) highlightedChoice else return NONE
        val number = offeredNumbers[index]
        offeredNumbers.clear()
        choices = emptyList()
        line = null
        return number
    }

    private fun takeAdvance() = withLock { isAdvanceAsked.also { isAdvanceAsked = false } }

    private fun applyHighlight() {
        val count = withLock { highlightAsked.also { highlightAsked = 0 } }
        if (count != 0 && choices.isNotEmpty()) highlightedChoice = (highlightedChoice + count).mod(choices.size)
    }

    private fun updateSaidPart() {
        saidPart = if (lettersPerSecond > 0f && letters > 0) (saidFor * lettersPerSecond / letters).coerceIn(0f, 1f) else 1f
    }

    private companion object {
        const val NONE = -1
        const val NOTHING_TO_CHOOSE = -2
    }
}
