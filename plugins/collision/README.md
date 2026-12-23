<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Collision Plugin

The `collision` plugin provides high-performance collision detection for Kubriko games. It allows actors to define their shapes (masks) and receive notifications when they overlap with other actors.

## Features

- **Spatial Partitioning**: A spatial hash grid broad phase, so detection cost scales with local crowding rather than with the size of the scene. Also exposed as `SpatialHashGrid` for your own queries.
- **Multiple Mask Shapes**: Supports Points, Circles, Boxes, Ellipses, and Polygons (points collide with circles and polygons, not with other points).
- **Trait Integration**: Simple integration using the `Collidable` and `CollisionDetector` traits.
- **Movement & Queries**: Slide kinematic actors along obstacles, and raycast the world for line-of-sight, hitscan, or picking.

## Usage

### 1. Register the Manager

Add the `CollisionManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    CollisionManager.newInstance(),
    // ... other managers
)
```

### 2. Implement Collidable

Any actor that participates in collisions must implement the `Collidable` interface. This requires providing a `CollisionMask` besides the `body`. The mask doesn't follow the body by itself, so an actor that moves has to move both:

```kotlin
class Player : Collidable, Dynamic {
    override val body = BoxBody(initialSize = SceneSize(10.sceneUnit, 20.sceneUnit))
    override val collisionMask = BoxCollisionMask(
        initialPosition = body.position,
        initialSize = body.size,
    )

    override fun update(deltaTimeInMilliseconds: Int) {
        body.position += SceneOffset.Right * 0.1f * deltaTimeInMilliseconds
        collisionMask.position = body.position
    }
}
```

A mask's position is its center, and a body's is its pivot, which is its center too unless it is given another one. The rotation of a box, ellipse, or polygon mask has to be copied from the body the same way.

### 3. Detect Collisions

A `CollisionDetector` is a specialized `Collidable` that can react to collisions. It specifies which types of actors it is interested in and receives a callback when a collision occurs.

```kotlin
class Collector(private val actorManager: ActorManager) : CollisionDetector {
    override val body = BoxBody(initialSize = SceneSize(20.sceneUnit, 20.sceneUnit))
    override val collisionMask = CircleCollisionMask(
        initialPosition = body.position,
        initialRadius = 10.sceneUnit,
    )
    override val collidableTypes = listOf(Coin::class)
    private var score = 0

    override fun onCollisionDetected(collidables: List<Collidable>) {
        collidables.forEach { coin ->
            if (coin is Coin && !coin.isCollected) {
                coin.isCollected = true
                score++
                actorManager.remove(coin)
            }
        }
    }
}
```

The callback is repeated on every tick for as long as the overlap lasts, also while the game is paused. Removing an actor isn't instant either, so what should happen once per contact needs a guard, such as `isCollected` (a property of the game's own `Coin`) here. The list is only valid during the call; copy what you need to keep.

### 4. Block Movement (Optional)

For actors moved by writing their position directly (without the physics plugin) that should be stopped by solid obstacles, `slidingMovement` returns the portion of an intended movement that stays collision-free, sliding along obstacles instead of passing through them:

```kotlin
val allowed = collisionMask.slidingMovement(
    desiredMovement = velocity * deltaTimeInMilliseconds,
    obstacles = walls.map { it.collisionMask },
)
body.position += allowed
collisionMask.position = body.position
```

`depenetrationFrom(obstacles)` complements it by returning the offset that separates an actor already overlapping an obstacle (e.g. one that spawned inside scenery). A `Collidable.slidingMovement(desiredMovement, collisionManager)` overload can also gather the obstacles from the manager for you.

### 5. Query the World (Optional)

Cast a ray (or a segment between two points) against collision masks — useful for line-of-sight, hitscan weapons, or picking a shape under the cursor:

```kotlin
val hit = walls.map { it.collisionMask }.segmentCast(start = eye, end = target)
val canSee = hit == null // nothing blocks the line between eye and target
```

`CollisionManager.collidables` exposes the current collidable actors, so these queries can run against the live world without tracking the list yourself.

### 6. Index Your Own Queries (Optional)

The same broad phase the detection loop runs on is available directly as `SpatialHashGrid`, for game code that asks "what is near me?" many times per frame (avoidance probes, area-of-effect checks, path clearance). Masks are identified by the index `add` returns, so anything a candidate has to resolve back to — the actor, a payload, a filter flag — lives in an array of your own kept parallel to those indices:

```kotlin
grid.clear()
for (obstacle in obstacles) grid.add(obstacle.collisionMask)
grid.rebuild() // once per tick, after the masks have moved

val candidateCount = grid.findCandidates(left, top, right, bottom)
val candidates = grid.candidateIndices
for (index in 0 until candidateCount) {
    val mask = grid.maskAt(candidates[index])
}
```

Cells size themselves to the masks in the grid, and the result buffer is reused, so steady-state querying allocates nothing.

## Supported Masks

Several shapes are supported out of the box:
- `PointCollisionMask`: A single point.
- `CircleCollisionMask`: A circle with a defined radius.
- `BoxCollisionMask`: A rectangular box (can be rotated, and resized in place through its `size`).
- `EllipseCollisionMask`: An oval, which a circle can't be (a 16-sided polygon of the same area; rotated and resized like a box).
- `PolygonCollisionMask`: A convex polygon.

## Credits

- [KPhysics](https://github.com/KPhysics/KPhysics)
- [JPhysics](https://github.com/HaydenMarshalla/JPhysics)

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-collision`
