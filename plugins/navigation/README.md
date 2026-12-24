<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Navigation Plugin

The `navigation` plugin finds the ways of actors around what is in their way, on top of the shapes of the [collision](https://github.com/pandulapeter/kubriko/tree/main/plugins/collision) plugin.

## Features

- **Ways Around Any Mask**: Around circles, boxes, ovals, and polygons, through gaps just wide enough for the actor, with no map to draw or bake.
- **Kept Up to Date**: A way is looked for again when the destination moves, something comes to stand on it, a door opens, or the actor is held up.
- **Always Somewhere to Go**: Where no way leads to the destination, the actor goes to the nearest place that can be reached.
- **A Limited Cost**: Searching is spread over ticks, so a crowd doesn't make a frame longer, and nothing allocates per frame.
- **Your Own Ground**: Water, slopes, or anything else no collision mask shows can be blocked through a function.

## Usage

### 1. Register the Manager

Add the `NavigationManager` to your `Kubriko` instance. It doesn't need the `CollisionManager`.

```kotlin
val kubriko = Kubriko.newInstance(
    NavigationManager.newInstance(),
    // ... other managers
)
```

### 2. Mark What Is in the Way

An actor others walk around implements `NavigationObstacle`, which is a `Collidable`:

```kotlin
class Door : NavigationObstacle {
    override val body = BoxBody(/* ... */)
    override val collisionMask = BoxCollisionMask(/* ... */)
    override val isNavigationObstacle get() = !isOpen
    // ...
}
```

One that moves is only in the way once it has stood still for half a second. Until then the game has to keep others from walking into it, for example with the collision plugin's `slidingMovement`.

### 3. Walk

An actor that finds its way keeps a `Navigator`, and asks it on every frame where to go next:

```kotlin
class Villager(private val destination: SceneOffset) : Actor, Dynamic {
    val body = PointBody()
    private lateinit var navigator: Navigator

    override fun onAdded(kubriko: Kubriko) {
        navigator = kubriko.get<NavigationManager>().newNavigator(radius = 20f.sceneUnit)
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        val step = 0.1f.sceneUnit * deltaTimeInMilliseconds
        body.position = navigator.update(body.position, destination, step, deltaTimeInMilliseconds)
    }
}
```

In a crowd, each villager is in the others' way as well. It implements `NavigationObstacle`, and slides along those that are on their way themselves, which nobody goes around:

```kotlin
class Villager(private val destination: SceneOffset) : Dynamic, NavigationObstacle {
    override val body = PointBody()
    override val collisionMask = CircleCollisionMask(initialRadius = 20f.sceneUnit)
    // Goes on walking while it is far outside the viewport.
    override val isAlwaysActive = true
    private lateinit var navigator: Navigator
    private lateinit var village: Village // A Manager of the game's own, which keeps a list of the masks of all that is solid.

    override fun onAdded(kubriko: Kubriko) {
        village = kubriko.get()
        navigator = kubriko.get<NavigationManager>().newNavigator(radius = 20f.sceneUnit, walker = this)
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        val step = 0.1f.sceneUnit * deltaTimeInMilliseconds
        val next = navigator.update(body.position, destination, step, deltaTimeInMilliseconds)
        body.position += collisionMask.slidingMovement(next - body.position, village.solidMasks)
        // A mask doesn't follow the body by itself.
        collisionMask.position = body.position
    }
}
```

- `navigator.hasArrived` tells that it is at the destination, or as near to it as it gets. `navigator.end` is where that is, so `navigator.end == destination` tells the two apart.
- An actor that doesn't go exactly where it is told, one that steers or drifts, passes an `arrivalDistance` to `newNavigator`: how near counts as being there.
- `navigator.path` is the whole way, for drawing it.
- An actor that has to stay in an area, such as the scene's bounds, says so with `Navigator.confineTo(topLeft, bottomRight)`, which may change on every frame.
- An actor that is a `NavigationObstacle` itself passes `walker = this` to `newNavigator`, so that it isn't in its own way.
- An actor that grows or shrinks calls `navigator.resize(radius)`.
- `NavigationManager.isFree(position, radius)` tells whether an actor fits somewhere before it is sent there. Call it from an update, not from `onAdded`, which runs on another thread.

Where nothing is in between, the actor sets off on the same frame. A way around something is found a few frames after it is first asked for in a crowded scene, and until then `update` returns the actor's own position, so it waits instead of walking into what is in the way. One whose destination changes goes on along the way it has meanwhile, as long as that leads nearer.

### 4. Block Places of Your Own (Optional)

A `NavigationGround` tells how far a place is from the nearest one that can't be walked on:

```kotlin
val navigationManager = NavigationManager.newInstance(
    // Zero or less in the lake itself.
    ground = { position -> lake.distanceToShore(position) },
)
```

Its answers are kept, so call `navigationManager.invalidateGround(topLeft, bottomRight)` when they change.

### 5. Search by Hand (Optional)

`PathFinder` answers at once, for a game that keeps its own list of what is in the way in a `SpatialHashGrid`:

```kotlin
val pathFinder = PathFinder(grid)
val path = NavigationPath()
if (pathFinder.findPath(from, to, radius = 20f.sceneUnit, path)) {
    for (index in 0 until path.count) path.pointAt(index)
}
```

A search that may have a lot to look at can be spread over ticks with `startSearch` and `continueSearch(maximumCellCount)`, and kept to a part of the scene with `confineTo(topLeft, bottomRight)`. What is learned of the scene is kept, so call `invalidate(topLeft, bottomRight)` when the grid changes.

## Limits

- An actor counts as a circle of its radius. For a box, pass half of its longer side as the `radius` and the distance to its corners as the `reach`, and let it slide along what it touches.
- Up to eight different radii are kept ready at once, each taking up to about 12 MB where actors of it look for ways all over a large scene. More of them work too, but slower, so round the radii of actors that come in every size.
- A `NavigationManager` belongs to one `Kubriko` instance; don't share it between several.
- Two actors that meet in a passage too narrow for both don't make way for each other: each goes as near to its destination as it gets, and counts as arrived there.
- One search sees 192 × 192 cells, each as wide as the radius. A destination farther away is walked to in stages, and a way around something larger than that may not be found. A `Navigator` looks once more from where such a search ends, which one of your own with a `PathFinder` has to do itself.

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-navigation`
