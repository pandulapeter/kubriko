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
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral

/**
 * A place ([PlaceValue]) a call gives a hand-written function, as a `SceneOffset` worked out each time the call runs. One
 * that is nowhere (a nearest Actor of a type that isn't there, a Marker of no name or none of its name, another Actor of no known type that has no position, or a
 * place only an Actor type has, in a Manager type) is
 * where the Actor is, or the Scene's origin in a Manager type, so the call still has a point to take.
 */
internal object PlaceValueCode {

    /**
     * [place] as a Kotlin expression of a `SceneOffset`, which never goes through a nullable one.
     */
    fun offset(place: PlaceValue, scope: BlockScope): String {
        val isActor = scope.kind == BlockTypeKind.ACTOR
        val nowhere = if (isActor) "body.position" else "SceneOffset.Zero"
        return when (place) {
            is PlaceValue.Point -> BlockCodeGenerator.offsetCode(place.x, place.y, scope)
            PlaceValue.Start -> if (isActor) MovingCode.START_FIELD else nowhere
            PlaceValue.Other -> when {
                scope.otherActor == null -> nowhere
                scope.otherActor?.actorType == null -> "${OtherActorCode.OTHER}.let { if (it is ${ActorTypeValueCode.POSITIONABLE}) it.body.position else $nowhere }"
                else -> "${OtherActorCode.OTHER}.body.position"
            }
            is PlaceValue.Nearest -> if (isNearestKnown(place, scope)) {
                "${ActorTypeValueCode.nearestCall(stringLiteral(place.actorType), "this")}.let { if (it == null) body.position else it.body.position }"
            } else {
                nowhere
            }
            is PlaceValue.Marker -> if (isMarkerKnown(place, scope)) {
                "${SceneMarkerCode.nearestCall(TextAndToggleValueCode.text(place.name, scope), "body.position.x.raw", "body.position.y.raw")}.let { if (it == null) body.position else it.body.position }"
            } else {
                nowhere
            }
        }
    }

    /**
     * What working out [places] needs, besides their numbers.
     */
    fun needsOf(places: List<PlaceValue>, scope: BlockScope): Set<BlockNeed> = places.flatMapTo(HashSet()) { place ->
        when {
            place == PlaceValue.Start && scope.kind == BlockTypeKind.ACTOR -> setOf(BlockNeed.START_PLACE)
            place is PlaceValue.Nearest && isNearestKnown(place, scope) -> ActorTypeValueCode.needs
            place is PlaceValue.Marker && isMarkerKnown(place, scope) -> SceneMarkerCode.needs
            else -> emptySet()
        }
    }

    private fun isNearestKnown(place: PlaceValue.Nearest, scope: BlockScope) = scope.kind == BlockTypeKind.ACTOR && scope.actorTypeOf(place.actorType) != null

    private fun isMarkerKnown(place: PlaceValue.Marker, scope: BlockScope) = MovingCode.targetClassOf(place, scope) != null
}
