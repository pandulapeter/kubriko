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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * `GeneratedStarts`, the Manager that keeps everything built in Kubriko Creator on the frame's thread. Kubriko adds Actors on one of its
 * own, beside the frame, so an Actor only looks things up then, and waits for the next frame to run its added Event, start its first state,
 * and give the Manager types what its Scene gives them. Until then it isn't drawn and hears nothing ([IDLE_FIELD]).
 *
 * It comes before every other Manager made by the wiring, so an Actor has started before collisions, input, and the Manager types get to
 * it on that frame. Kubriko updates the Actors before that, so the first update of one is on the frame after it started. One that got
 * into Kubriko's lists within the very frame that added it waits for the next ([ADDED_AT_FIELD]), or how the two threads run would tell
 * how many frames it lives.
 *
 * It looks at the Actors rather than being handed those that wait, since only one that is in Kubriko's list surely got there: one added
 * and removed between two frames never starts. A game wired by hand without it has `GeneratedScenes` run it, and one without that starts
 * each Actor as Kubriko adds it.
 */
internal object StartsCode {
    const val NAME = GeneratedNames.STARTS

    /**
     * What the classes whose Actors start are.
     */
    const val INTERFACE = "$NAME.Startable"

    /**
     * What gives the Manager types their values as a Scene starts, before any of its Actors does.
     */
    const val VALUES_INTERFACE = "$NAME.SceneValues"

    /**
     * What the last Actor of a Scene is, none of whose Actors start before it can.
     */
    const val LAST_INTERFACE = "$NAME.LastOfScene"
    const val OWNER_INTERFACE = "Owner"

    /**
     * Whether the Actor started. False is also what it reads as while a hand-written parent is constructed, which may call what the class
     * overrides before its own fields are set.
     */
    const val STARTED_FIELD = "_isStarted"

    /**
     * The game's time as the Actor was added, so a frame that takes none counts as part of the one before.
     */
    const val ADDED_AT_FIELD = "_addedAt"

    /**
     * Whether an Actor hears nothing: every way into its Events asks this one property.
     */
    const val IDLE_FIELD = "_isIdle"
    const val BEGIN_FUNCTION = "_begin"
    private const val IS_IDLE_FUNCTION = "isIdle"

    /**
     * What a class changed by hand before Actors waited hasn't got in it, which runs their Events as they are added.
     */
    const val MEMBER = "fun $BEGIN_FUNCTION("
    const val WAIT_LINE = "        $STARTED_FIELD = false"
    const val START_LINE = "        $NAME.start(this, kubriko)"
    const val IDLE_GUARD = "        if ($IDLE_FIELD) return"

    /**
     * What tells that [actor], of another class, was removed or hears nothing: a class changed by hand may not tell the latter.
     */
    fun isIdle(actor: String) = "$actor.$REMOVED_FIELD || $NAME.$IS_IDLE_FUNCTION($actor)"

    /**
     * What tells that an Actor whose class is generated in [scope] hears nothing, which its Manager types never ask.
     */
    fun idleIn(scope: BlockScope): String? = when {
        scope.kind != BlockTypeKind.ACTOR -> null
        scope.startsOnFrame -> IDLE_FIELD
        else -> REMOVED_FIELD
    }

    /**
     * @param isHiding Whether what the Actors do as they start may change how they look.
     * @param isShown Whether the class itself says when its Actors are drawn, rather than a hand-written parent.
     */
    fun StringBuilder.appendMembers(isHiding: Boolean, isShown: Boolean) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether the Actor started, on the frame after it was added ([$NAME]), and whether it hears nothing, as until then and")
        appendLine("     * once it was removed.")
        appendLine("     */")
        appendLine("    final override var $STARTED_FIELD = false")
        appendLine("    final override var $ADDED_AT_FIELD = 0L")
        appendLine("    final override val $IDLE_FIELD get() = $REMOVED_FIELD || !$STARTED_FIELD")
        if (isHiding) appendLine("    override val isVisible get() = $STARTED_FIELD")
        if (isShown) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Kubriko looks for who is in the view before the Actors start on a frame, and what they do then may move them or the camera.")
            appendLine("     */")
            appendLine("    override val isAlwaysVisible get() = !$STARTED_FIELD")
        }
    }

    /**
     * The function running [calls] as the Actor starts, each unless one before it removed the Actor, after what [appendNotifications]
     * writes.
     */
    fun StringBuilder.appendBegin(calls: List<String>, appendNotifications: StringBuilder.() -> Unit) {
        appendLine()
        appendLine("    final override fun $BEGIN_FUNCTION(kubriko: Kubriko) {")
        appendLine("        if ($STARTED_FIELD || $REMOVED_FIELD) return")
        appendLine("        $STARTED_FIELD = true")
        appendNotifications()
        calls.forEachIndexed { index, call -> appendLine(if (index == 0) "        $call" else "        if (!$IDLE_FIELD) $call") }
        appendLine("    }")
    }

    fun generate(packageName: String) = GeneratedFile.withHeader("", buildString {
        appendLine("package $packageName.${ActorTypeCodeGenerator.GENERATED_PACKAGE}")
        appendLine(managerCode())
        appendLine(startablesCode())
    })

    /**
     * The Manager, up to the interfaces and functions in its class ([startablesCode]).
     */
    private fun managerCode() = """
        |
        |import com.pandulapeter.kubriko.Kubriko
        |import com.pandulapeter.kubriko.actor.Actor
        |import com.pandulapeter.kubriko.helpers.extensions.get
        |import com.pandulapeter.kubriko.manager.ActorManager
        |import com.pandulapeter.kubriko.manager.Manager
        |import com.pandulapeter.kubriko.manager.StateManager
        |import kotlin.concurrent.Volatile
        |
        |/**
        | * Starts the Actors that were added since the last frame, in the order they were added: runs their added Events and starts their
        | * first states. Kubriko adds them on a thread of its own, where nothing they do could go together with the frame.
        | */
        |${AtomicsCode.OPT_IN}
        |class $NAME : Manager() {
        |    private lateinit var kubriko: Kubriko
        |    private lateinit var actorManager: ActorManager
        |    private lateinit var metadataManager: com.pandulapeter.kubriko.manager.MetadataManager
        |    private lateinit var stateManager: StateManager
        |
        |    /**
        |     * The Actors that were looked through last, and whether some may wait in them still.
        |     */
        |    private var lookedThrough: List<Actor> = emptyList()
        |
        |    @Volatile
        |    private var isAsked = false
        |
        |    /**
        |     * Whether Actors are being started: what they send then waits until all of them have ([afterStarts]).
        |     */
        |    var isStarting = false
        |        private set
        |
        |    /**
        |     * What waits for that, which a class changed by hand adds to on Kubriko's thread, so only [withWaiting] reaches it.
        |     */
        |    private var waiting = ArrayList<() -> Unit>()
        |
        |    /**
        |     * What is being sent, and what is next to collect what waits.
        |     */
        |    private var sent = ArrayList<() -> Unit>()
        |    private val waitingLock = ${AtomicsCode.PACKAGE}.AtomicInt(0)
        |
        |    override fun onInitialize(kubriko: Kubriko) = attach(kubriko)
        |
        |    private fun attach(kubriko: Kubriko) {
        |        this.kubriko = kubriko
        |        actorManager = kubriko.get()
        |        metadataManager = kubriko.get()
        |        stateManager = kubriko.get()
        |    }
        |
        |    override fun onUpdate(deltaTimeInMilliseconds: Int) = startWaiting()
        |
        |    /**
        |     * Starts the Actors that wait, and sends what they sent then, which is held while the game is paused.
        |     */
        |    fun startWaiting() {
        |        if (isAsked || actorManager.allActors.value !== lookedThrough) lookThrough()
        |        if (stateManager.isRunning.value) {
        |            withWaiting { waiting = sent.also { sent = waiting } }
        |            for (index in sent.indices) trying(sent[index])
        |            sent.clear()
        |        }
        |        failure?.let {
        |            failure = null
        |            throw it
        |        }
        |    }
        |
        |    private fun lookThrough() {
        |        isAsked = false
        |        val actors = actorManager.allActors.value
        |        lookedThrough = actors
        |        val now = metadataManager.totalRuntimeInMilliseconds
        |        var first = -1
        |        var areValuesWaiting = false
        |        for (index in actors.indices) {
        |            val actor = actors[index] as? Startable ?: continue
        |            if (actor.$STARTED_FIELD) continue
        |            if (actor.$ADDED_AT_FIELD == now) {
        |                isAsked = true
        |                if (actor is LastOfScene) return
        |            } else {
        |                if (first < 0) first = index
        |                if (actor is SceneValues) areValuesWaiting = true
        |            }
        |        }
        |        if (first >= 0) startAll(actors, first, now, areValuesWaiting)
        |    }
        |
        |    /**
        |     * Starts those of [actors] from the [first] that waits on, but those added [now], what a Scene gives the Manager types before any
        |     * other. One that fails keeps none of the others from starting, and isn't started again.
        |     */
        |    private fun startAll(actors: List<Actor>, first: Int, now: Long, areValuesWaiting: Boolean) {
        |        isStarting = true
        |        try {
        |            if (areValuesWaiting) {
        |                for (index in first until actors.size) (actors[index] as? SceneValues)?.let { start(it, now) }
        |            }
        |            for (index in first until actors.size) (actors[index] as? Startable)?.let { start(it, now) }
        |        } finally {
        |            isStarting = false
        |        }
        |    }
        |
        |    private fun start(actor: Startable, now: Long) {
        |        if (!actor.$STARTED_FIELD && actor.$ADDED_AT_FIELD != now) trying { actor.$BEGIN_FUNCTION(kubriko) }
        |    }
        |
        |    /**
        |     * The first failure of those being started, which ends the frame once the others have.
        |     */
        |    private var failure: Exception? = null
        |
        |    private inline fun trying(action: () -> Unit) {
        |        try {
        |            action()
        |        } catch (exception: Exception) {
        |            if (failure == null) failure = exception
        |        }
        |    }
        |
        |    /**
        |     * Has [action] wait until every Actor being started now, or on the next frame, has, and the game runs. Any thread may call it.
        |     */
        |    fun afterStarts(action: () -> Unit) {
        |        withWaiting { waiting += action }
        |    }
        |
        |    private inline fun <T> withWaiting(action: () -> T): T {
        |        while (!waitingLock.compareAndSet(0, 1)) Unit
        |        try {
        |            return action()
        |        } finally {
        |            waitingLock.store(0)
        |        }
        |    }
        |
    """.trimMargin()

    private fun startablesCode() = """
        |    /**
        |     * An Actor that starts on the frame after it was added.
        |     */
        |    interface Startable : Actor {
        |
        |        /**
        |         * Whether it started since it was added, and the game's time as it was.
        |         */
        |        var $STARTED_FIELD: Boolean
        |        var $ADDED_AT_FIELD: Long
        |
        |        /**
        |         * Whether it hears nothing now.
        |         */
        |        val $IDLE_FIELD: Boolean
        |
        |        /**
        |         * Starts it, unless it has started, or was removed.
        |         */
        |        fun $BEGIN_FUNCTION(kubriko: Kubriko)
        |    }
        |
        |    /**
        |     * What gives a Manager type values as its Scene starts.
        |     */
        |    interface SceneValues : Startable {
        |        override val $IDLE_FIELD: Boolean get() = true
        |    }
        |
        |    /**
        |     * The last Actor of a Scene.
        |     */
        |    interface LastOfScene : Startable {
        |        override val $IDLE_FIELD: Boolean get() = true
        |    }
        |
        |    /**
        |     * What loads the Scenes and has the instance of this that starts their Actors. One that was changed by hand before may not be this.
        |     */
        |    interface $OWNER_INTERFACE {
        |        val ${CustomEventDelivery.STARTS}: $NAME
        |    }
        |
        |    companion object {
        |
        |        /**
        |         * The instance [kubriko] has, or in a game whose Managers were wired by hand without it, one that whoever asks has to run
        |         * [startWaiting] of on every frame.
        |         */
        |        fun of(kubriko: Kubriko): $NAME = wiredOf(kubriko) ?: $NAME().also { it.attach(kubriko) }
        |
        |        private fun wiredOf(kubriko: Kubriko) = try {
        |            kubriko.get<$NAME>()
        |        } catch (_: IllegalStateException) {
        |            null
        |        }
        |
        |        /**
        |         * Has [actor], which [kubriko] is adding, start on its next frame: at once in a game wired by hand without anything that would,
        |         * and never in the Scene editor, which adds an Actor again whenever it changes.
        |         */
        |        fun start(actor: Startable, kubriko: Kubriko) {
        |            val scenes = scenesOf(kubriko)
        |            val starts = (scenes as? $OWNER_INTERFACE)?.${CustomEventDelivery.STARTS} ?: wiredOf(kubriko)
        |            when {
        |                scenes?.isInSceneEditor == true -> actor.$STARTED_FIELD = true
        |                starts == null -> actor.$BEGIN_FUNCTION(kubriko)
        |                else -> {
        |                    actor.$ADDED_AT_FIELD = starts.metadataManager.totalRuntimeInMilliseconds
        |                    starts.isAsked = true
        |                }
        |            }
        |        }
        |
        |        /**
        |         * Whether [actor] waits to start, or was removed, so that nothing done to it now would be what it does itself.
        |         */
        |        fun $IS_IDLE_FUNCTION(actor: Actor): Boolean = (actor as? Startable)?.$IDLE_FIELD == true
        |
        |        private fun scenesOf(kubriko: Kubriko): ${ScenesCodeGenerator.SCENES_NAME}? {
        |            // Asked first, so a disposed instance says so rather than seeming to lack this.
        |            kubriko.get<ActorManager>()
        |            return try {
        |                kubriko.get<${ScenesCodeGenerator.SCENES_NAME}>()
        |            } catch (_: IllegalStateException) {
        |                null
        |            }
        |        }
        |    }
        |}
    """.trimMargin()
}
