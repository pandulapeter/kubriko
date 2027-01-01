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

import com.pandulapeter.kubrikoCreator.actors.AnimationTarget
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator.SPRITE_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.AUDIO_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.KEYBOARD_INPUT_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STATE_MANAGER_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.eventCode
import com.pandulapeter.kubrikoCreator.actors.timerName

/**
 * What the generated code of Actors that react to [events] needs: which Events it generates, and which Traits, Timers,
 * and Manager lookups it has. For an Actor type with a parent or children, the events are those of its whole family,
 * since the family's base class does the work for all of them.
 *
 * @param scope The scope of the type, or of a family's topmost type.
 * @param bodies The shapes the Actors are drawn and collide as, and whether each type is square.
 * @param hasSprite Whether any of them is drawn as a sprite.
 * @param isAnimated Whether any of them is drawn as a sprite cut into frames, which update plays.
 * @param isCollidableAnyway Whether a collision Event of another Actor type involves them.
 * @param containment Which of them stay inside the Scene's bounds.
 * @param isFamily Whether they are a family, whose base class runs the added-to-the-Scene hook even when its Event has
 * no Blocks, since a child may override it.
 * @param project What the whole project's Blocks need of its Actor types' classes, worked out once per regeneration.
 * @param eventScopes The Events whose code the generated classes hold, each with the scope it is generated in: for a
 * family, every Actor type's own Events in its own scope, so that the base class declares what any of them needs.
 */
internal class ActorTypeFeatures(
    events: List<EventDefinition>,
    scope: BlockScope,
    bodies: Set<MaskBody>,
    hasSprite: Boolean,
    val isAnimated: Boolean,
    isCollidableAnyway: Boolean,
    val containment: SceneContainment,
    isFamily: Boolean,
    private val project: GeneratedFamilies,
    eventScopes: List<Pair<List<EventDefinition>, BlockScope>> = listOf(events to scope),
) {
    private val knownActorTypeNames = scope.actorTypeNames

    /**
     * The states of their family, from its topmost type down, which the class declares.
     */
    val states = project.family.familyStatesOf(scope.typeName).filter(StateNaming::isValid)

    /**
     * The hand-written class they extend, if any.
     */
    val kotlinParent = project.kotlinParentOf(scope.typeName)

    /**
     * Whether a Block reads how long the Actors have been in their states, so the update counts it ([TimeInStateCode]).
     */
    val readsTimeInState = states.isNotEmpty() && project.family.rootOf(scope.typeName) in project.timedFamilies
    /**
     * The Actor type that interacts ([com.pandulapeter.kubrikoCreator.actors.Interactor]), if it is one of these, and the
     * key it interacts with, if it is one Compose knows.
     */
    val interactor = project.family.interactorType?.takeIf { name -> eventScopes.any { it.second.typeName == name } }
    private val interactionKey = interactor?.let { project.family.definitionOf(it)?.interacts?.key }?.takeIf { it.isKnown }
    val interactionButton = interactor?.let { project.family.definitionOf(it)?.interacts?.button }
    val keys = KeyEventCode.KeyEvents(events.filter { it.type.takesKey && isGenerated(it) }, isFamily, interactionKey)
    val removedEvents = events.filter { it.type == EventType.REMOVED_FROM_SCENE && isGenerated(it) }
    val edgeEvents = events.filter { it.type == EventType.EDGE_TOUCHED && isGenerated(it) }
    val leftSceneEvents = events.filter { it.type == EventType.LEFT_SCENE && isGenerated(it) }
    val collisionEvents = events.filter { it.type == EventType.COLLISION && isGenerated(it) }
    val timerEvents = events.filter { it.type == EventType.TIMER_FINISHED && isGenerated(it) }
    val addedEvents = events.filter { it.type == EventType.ADDED_TO_SCENE }
    val everyFrameEvents = events.filter { it.type == EventType.EVERY_FRAME && isGenerated(it) }
    val decideStateEvents = events.filter { it.type == EventType.DECIDE_STATE && isGenerated(it) }
    val stateEvents = events.filter { it.type.isAboutState && isGenerated(it) }
    val routineEvents = events.filter { it.type == EventType.ROUTINE && isGenerated(it) }
    val conversationEvents = events.filter { it.type.isAboutConversation && isGenerated(it) }
    val interactionEvents = events.filter { it.type.isAboutInteraction && isGenerated(it) }

    /**
     * Whether the Actors may offer the Actor that interacts an interaction, which makes them `Interactable`s ([InteractionCode]).
     */
    val offersInteraction = interactionEvents.any { it.type == EventType.OFFER_INTERACTION }

    private val members = eventScopes.mapTo(HashSet()) { (_, eventScope) -> eventScope.typeName }

    /**
     * Whether some of the cast are of these types ([CastCode]).
     */
    val mayBeCast = project.family.cast.values.any { it.actorType in members }
    private val solidMembers = members.filter(project.family::isSolid)

    /**
     * Whether any of the Actors is solid ([SolidCode]), and whether anything moves one that is.
     */
    val isSolid = solidMembers.isNotEmpty()
    val movesSolids = solidMembers.any { SolidCode.canMove(it, project) }

    /**
     * Whether any of the Actors stays when the Scene changes ([SceneStayingCode]).
     */
    val mayStay = members.any(project.family::staysBetweenScenes)

    private val sleepers = members.filter(project.family::sleepsFarAway)

    /**
     * Whether all of the Actors sleep far off screen ([SleepingCode]), and whether any that does may be reached there by something
     * other than its update.
     */
    val allSleep = sleepers.size == members.size
    val asksWhetherAwake = sleepers.isNotEmpty() && (collisionEvents.isNotEmpty() || keys.isKeyboardInputAware || interactionButton != null || offersInteraction)
    val isCollidable = collisionEvents.isNotEmpty() || isCollidableAnyway || isSolid

    /**
     * Whether the class has a collision mask, rather than leaving it to the hand-written one.
     */
    val hasMask = isCollidable && kotlinParent?.hasCollisionMask != true

    /**
     * Whether the hand-written class has a collision mask, which moves with them.
     */
    val hasMaskOfParent = kotlinParent?.hasCollisionMask == true

    /**
     * Whether the hand-written class says what they look like.
     */
    val isDrawnByParent = kotlinParent?.isDrawn == true

    /**
     * Whether the edge Event runs: a family's base class runs it even without Blocks, since a child may override it.
     */
    val firesEdgeEvent = edgeEvents.any { isFamily || it.blocks.isNotEmpty() }

    /**
     * Whether the leaving Event runs, as [firesEdgeEvent]: never when every Actor stays inside the Scene.
     */
    val firesLeftSceneEvent = containment != SceneContainment.ALL && leftSceneEvents.any { isFamily || it.blocks.isNotEmpty() }

    /**
     * Whether the Actors look at the Scene's bounds after they moved ([SceneBoundsCode]).
     */
    val checksSceneBounds = firesEdgeEvent || firesLeftSceneEvent || containment != SceneContainment.NONE

    /**
     * Whether the Blocks removing an Actor run its removed Event, as [firesEdgeEvent].
     */
    val firesRemovedEvent = removedEvents.any { isFamily || it.blocks.isNotEmpty() }
    val customBlockEvents = events.filter { (it.type.isCustomBlock || it.type.isCustomEvent) && isGenerated(it) }
    val generatedEvents = addedEvents + decideStateEvents + everyFrameEvents + keys.held + edgeEvents + leftSceneEvents + removedEvents + keys.pressed + keys.released + collisionEvents + timerEvents + stateEvents + routineEvents + interactionEvents + conversationEvents + customBlockEvents

    /**
     * The custom Blocks of their family that take time, one Event of each, whose members the class declares
     * ([CustomBlockRoutineCode]).
     */
    val customBlocksTakingTime = customBlockEvents.filter { EventFunctions.of(it, scope)?.customBlockTakingTime != null }.distinctBy { it.name }

    /**
     * The functions of their hand-written parent they have Events for.
     */
    val kotlinEvents = customBlockEvents.mapNotNull(scope::kotlinEventOf).distinct()
    /**
     * The routines of their family ([EventType.ROUTINE]), whose fields the class declares.
     */
    val routines = routineEvents.mapNotNull { it.trigger.routine }.distinct().sorted()
    val timers = (timerEvents.mapNotNull { it.trigger.timer } + generatedEvents.flatMap { event -> event.blocks.mapNotNull { it.timerName } }).filter(TimerNaming::isValid).distinct().sorted()
    private val blockCode = eventScopes.fold(BlockCode.NONE) { code, (events, eventScope) ->
        events.filter(::isGenerated).fold(code) { eventsCode, event -> eventsCode + eventCode(event.blocks, event.type, eventScope.forEvent(event)) }
    }

    /**
     * What the Blocks of other Actors do to these.
     */
    private val acts = members.flatMapTo(HashSet()) { project.actedOn.actsOn(it) }

    /**
     * What the Blocks of these Actors and of those acting on them need the class to declare.
     */
    private val blockNeeds = blockCode.needs + acts.mapNotNull { it.need }

    /**
     * Whether the Blocks of other Actors reach these through [ActedOnCode.INTERFACE].
     */
    val isActedOn = acts.any { it != ActedOnTypes.Act.JUMP }

    /**
     * What the code of the Events imports, for the class that holds all of it.
     */
    val codeImports = blockCode.imports

    /**
     * The Manager types' actorAdded and actorRemoved Events about these Actors, which they tell those Managers about.
     */
    val watches = project.watches.filter { it.actorType in members }

    /**
     * The counted Actor types these Actors are counted among.
     */
    val countedTypes = project.countedTypes.filter { it in members }

    /**
     * What the class declares for the Blocks and the Events: the Scene's bounds, which GeneratedScenes knows, are looked
     * at after every move, key Events check whether the game is paused, held keys are asked about every frame, and an Actor a Manager hears about the removal of
     * asks GeneratedScenes whether it left with its Scene.
     */
    private val resizesWithBlocks get() = BlockNeed.SIZE in blockNeeds || BlockNeed.SCALE in blockNeeds
    private val hasKotlinBlocks = eventScopes.any { (scopeEvents, _) -> scopeEvents.any { event -> event.blocks.any { it is BlockDefinition.Kotlin } } }
    private val needs = blockNeeds + buildSet {
        // Finding Actors by a name finds a member of the cast by its own too, and a Block removing one makes it gone for good.
        if ((BlockNeed.ACTORS_OF_TYPE in blockNeeds && scope.cast.isNotEmpty()) || mayBeCast) add(BlockNeed.CAST)
        if (checksSceneBounds) addAll(listOf(BlockNeed.MOVEMENT, BlockNeed.VIEWPORT_MANAGER, BlockNeed.SCENES))
        if (timers.isNotEmpty() || (everyFrameEvents + decideStateEvents).any { it.blocks.isNotEmpty() } || keys.holdsKeys) add(BlockNeed.MOVEMENT)
        if (keys.holdsKeys) add(BlockNeed.KEYBOARD_INPUT_MANAGER)
        if (interactor != null) addAll(listOf(BlockNeed.MOVEMENT, BlockNeed.ACTOR_LISTS))
        if (keys.isKeyboardInputAware || interactionButton != null) add(BlockNeed.STATE_MANAGER)
        // The update ends a state once what it carries is removed, starts one that waits, and counts the time in it.
        if (isAnimated || kotlinParent?.overrides?.contains("update") == true || states.any { it in scope.carriedActors } || StateCode.boundsStarts(generatedEvents) || readsTimeInState) add(BlockNeed.MOVEMENT)
        // The collision mask follows the size and the scale in the update, wherever the Blocks change them, and the
        // position another Actor's Block changes.
        if ((hasMask || hasMaskOfParent) && (resizesWithBlocks || hasKotlinBlocks || ActedOnTypes.Act.JUMP in acts)) add(BlockNeed.MOVEMENT)
        // Only an Actor Kubriko updates can be asleep.
        if (asksWhetherAwake) addAll(listOf(BlockNeed.MOVEMENT, BlockNeed.ACTOR_MANAGER))
        // Its update pushes it out of those it overlaps.
        if (movesSolids) add(BlockNeed.MOVEMENT)
        if (mayStay || watches.any { !it.isAdded } || countedTypes.isNotEmpty() || kotlinEvents.isNotEmpty() || InputTrait.isHeardBy(kotlinParent) || KotlinManagerCode.among(blockCode.managers + watches.map { it.manager }, scope).isNotEmpty()) add(BlockNeed.SCENES)
    }
    val isDynamic = BlockNeed.MOVEMENT in needs

    /**
     * Whether any of them stands still while the next Scene is on its way though it stays, and so its own Events take no notice of a
     * press, which might take it through what it doesn't collide with then. A hand-written parent still hears it.
     */
    val waitsThoughStaying = mayStay && (isCollidable || hasMaskOfParent)

    /**
     * Whether the Actors do anything that waits while the next Scene is on its way ([SceneHoldCode]).
     */
    val isHeldWithScene = isDynamic || collisionEvents.isNotEmpty() || offersInteraction || InputTrait.isPolledBy(kotlinParent) || waitsThoughStaying

    /**
     * Whether the masks this Kubriko can have are its boxes and ovals, resized in place, which one without them has only
     * when the size or scale Blocks need them anyway, so such a project still builds as it always has otherwise.
     */
    private val usesResizableMasks = project.hasResizableMasks || resizesWithBlocks

    /**
     * The mask classes an Actor of [body] may have ([CollisionMaskCode.kindsOf]).
     */
    fun maskKindsOf(body: MaskBody) = CollisionMaskCode.kindsOf(body, hasOvalMasks = project.hasResizableMasks)

    /**
     * The mask classes the Actors may have, those of every type in a family.
     */
    val maskKinds = bodies.flatMapTo(sortedSetOf()) { maskKindsOf(it) }

    /**
     * Whether the update brings a box's or oval's size in line with the body's size and scale: only when they can change
     * (a size, scale, or Animate Block of the scale, or a Kotlin Block), and only on a Kubriko that resizes them in place.
     */
    val followsMaskSize = hasMask && (MaskKind.BOX in maskKinds || MaskKind.ELLIPSE in maskKinds) &&
        (resizesWithBlocks || BlockNeed.SCALE_TWEEN in blockCode.needs || hasKotlinBlocks) && usesResizableMasks
    val usesBounceOff = BlockNeed.BOUNCE_OFF in needs
    val usesDirection = BlockNeed.DIRECTION in needs
    val checksRarely = BlockNeed.CHECK_CLOCK in needs
    val usesSteering = BlockNeed.STEERING in needs
    val usesNumberText = BlockNeed.NUMBER_TEXT in needs
    val findsActorsOfTypeByName = BlockNeed.ACTORS_OF_TYPE in needs
    val usesSize = BlockNeed.SIZE in needs
    val usesScale = BlockNeed.SCALE in needs
    val senses = BlockNeed.SENSING in needs
    val walks = BlockNeed.WALKING in needs
    val keepsDistance = BlockNeed.KEEPING_DISTANCE in needs

    /**
     * Whether the moving Blocks take the Actors that are solid around the others ([NavigationCode]).
     */
    val goesAround = scope.goesAround && (walks || keepsDistance)
    val turns = BlockNeed.TURNING in needs
    val keepsStart = BlockNeed.START_PLACE in needs
    val tracksLostActor = BlockNeed.LOST_ACTOR in needs

    /**
     * Whether a camera Block of the Actor moves the camera, which only the Actors of the Scene shown do, and which stops
     * following the Actor once it is removed ([CameraCode]).
     */
    val usesCamera = BlockNeed.CAMERA in needs

    /**
     * Whether the Actors keep the Scene they were added in: to tell the Managers watching them only about Actors that
     * didn't leave with their Scene, to have the camera follow only Actors of the Scene shown, to drop the custom Events
     * they queued in a Scene that ended, and to be counted in the Scene they are in.
     */
    val keepsSceneChanges = mayStay || countedTypes.isNotEmpty() || watches.any { !it.isAdded } || usesCamera || BlockNeed.SCENE_STAMP in needs

    /**
     * The values the Animate Blocks animate, each of which the class plays ([AnimateCode]).
     */
    val animatedTargets = AnimationTarget.entries.filter { AnimateCode.needOf(it) in needs }

    /**
     * Whether a Block shows a frame of the sprite, through a function only a type of its own declares when it is used;
     * a family's base class always declares it for its members to override.
     */
    val usesSetFrame = BlockNeed.FRAME in needs
    private val lookupNeeds = BlockNeed.entries.filter { it in needs && lookupOf(it) != null }

    /**
     * The fields the Actors look Managers up in when they are added, as `name: Type`.
     */
    val lookups = lookupNeeds.mapNotNull(::lookupOf) +
        listOfNotNull("$SPRITE_MANAGER_FIELD: SpriteManager".takeIf { hasSprite }) +
        (blockCode.managers + watches.map { it.manager }).distinct().sorted().map { "${KotlinManagerCode.fieldOf(it, scope)}: $it" }

    /**
     * What the [lookups] import.
     */
    val lookupImports = lookupNeeds.mapNotNull(::importOf) + listOfNotNull("com.pandulapeter.kubriko.sprites.SpriteManager".takeIf { hasSprite })

    /**
     * Whether the code of [event] is generated: Events with what doesn't exist (a key, the other Actor type, a Timer
     * name, or a state) are left out, so that the generated code always compiles.
     */
    private fun isGenerated(event: EventDefinition) = GeneratedCode.isGenerated(event, BlockTypeKind.ACTOR, knownActorTypeNames, states)

    private companion object {

        fun lookupOf(need: BlockNeed) = when (need) {
            BlockNeed.ACTOR_MANAGER -> "actorManager: ActorManager"
            BlockNeed.VIEWPORT_MANAGER -> "viewportManager: ViewportManager"
            BlockNeed.KEYBOARD_INPUT_MANAGER -> "$KEYBOARD_INPUT_MANAGER_FIELD: KeyboardInputManager"
            BlockNeed.STATE_MANAGER -> "$STATE_MANAGER_FIELD: StateManager"
            BlockNeed.SCENES -> "$SCENES_FIELD: ${ScenesCodeGenerator.SCENES_NAME}"
            BlockNeed.ACTOR_LISTS -> "${ActorListsCode.FIELD}: ${ActorListsCode.NAME}"
            BlockNeed.CAST -> "${CastCode.FIELD}: ${CastCode.NAME}"
            BlockNeed.CONVERSATIONS -> "${ConversationsCode.FIELD}: ${ConversationsCode.NAME}"
            BlockNeed.PROGRESS -> "${SavingCode.FIELD}: ${SavingCode.NAME}"
            BlockNeed.AUDIO -> "$AUDIO_FIELD: ${AudioCodeGenerator.AUDIO_NAME}"
            BlockNeed.MOVEMENT, BlockNeed.NUMBER_TEXT, BlockNeed.BOUNCE_OFF, BlockNeed.DIRECTION, BlockNeed.STEERING, BlockNeed.ANIMATION, BlockNeed.FRAME,
            BlockNeed.ACTORS_OF_TYPE, BlockNeed.CAMERA, BlockNeed.SCALE_TWEEN, BlockNeed.OPACITY_TWEEN, BlockNeed.COLOR_TWEEN, BlockNeed.POSITION_TWEEN, BlockNeed.SIZE, BlockNeed.SCALE, BlockNeed.CHECK_CLOCK, BlockNeed.SENSING,
        BlockNeed.WALKING, BlockNeed.KEEPING_DISTANCE, BlockNeed.TURNING, BlockNeed.START_PLACE, BlockNeed.LOST_ACTOR, BlockNeed.SCENE_STAMP,
            -> null
        }

        fun importOf(need: BlockNeed) = when (need) {
            BlockNeed.ACTOR_MANAGER -> "com.pandulapeter.kubriko.manager.ActorManager"
            BlockNeed.VIEWPORT_MANAGER -> "com.pandulapeter.kubriko.manager.ViewportManager"
            BlockNeed.KEYBOARD_INPUT_MANAGER -> "com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager"
            BlockNeed.STATE_MANAGER -> STATE_MANAGER_IMPORT
            BlockNeed.SCENES, BlockNeed.ACTOR_LISTS, BlockNeed.CAST, BlockNeed.CONVERSATIONS, BlockNeed.PROGRESS, BlockNeed.AUDIO, BlockNeed.MOVEMENT, BlockNeed.NUMBER_TEXT, BlockNeed.BOUNCE_OFF, BlockNeed.DIRECTION, BlockNeed.STEERING, BlockNeed.ANIMATION, BlockNeed.FRAME,
            BlockNeed.ACTORS_OF_TYPE, BlockNeed.CAMERA, BlockNeed.SCALE_TWEEN, BlockNeed.OPACITY_TWEEN, BlockNeed.COLOR_TWEEN, BlockNeed.POSITION_TWEEN, BlockNeed.SIZE, BlockNeed.SCALE, BlockNeed.CHECK_CLOCK, BlockNeed.SENSING,
        BlockNeed.WALKING, BlockNeed.KEEPING_DISTANCE, BlockNeed.TURNING, BlockNeed.START_PLACE, BlockNeed.LOST_ACTOR, BlockNeed.SCENE_STAMP,
            -> null
        }
    }
}
