<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Engine

This module contains the core components of the Kubriko engine.

It defines the abstract [Manager](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/manager/Manager.kt)
and [Actor](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/actor/Actor.kt) contracts, and holds the
implementations for [Kubriko](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/Kubriko.kt)
and [KubrikoViewport](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/KubrikoViewport.kt).
Furthermore, it also contains the most important Manager implementations:

- [ActorManager](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/manager/ActorManager.kt),
- [MetadataManager](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/manager/MetadataManager.kt),
- [StateManager](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/manager/StateManager.kt), and
- [ViewportManager](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/manager/ViewportManager.kt).

These four Managers are automatically registered in the `Kubriko` instance, but can be overridden by providing alternative instances from them as arguments of
the `Kubriko.newInstance()` function. This works because the engine only creates the ones that are missing. Of several Managers of the same class, the
instance passed last is kept.

To follow the actors of one kind, use `actorManager.actorsOfType<T>()`: a `StateFlow` that changes only when one of them comes or goes, without filtering `allActors` on every change of the scene.

Some basic [Actor Traits](https://github.com/pandulapeter/kubriko/tree/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/actor/traits) are also defined
here, together with [custom types](https://github.com/pandulapeter/kubriko/tree/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/types) used in the
public API and some
helpful [extension functions](https://github.com/pandulapeter/kubriko/tree/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/helpers/extensions).

Finally, it offers [TriangleBatch](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/helpers/TriangleBatch.kt),
an optional drawing primitive for scenes made of many small shapes: triangles, quads, lines and strokes are accumulated into flat vertex and index arrays and
rasterized with a single native call rather than one canvas operation each. On the Web the upload goes through an adapter that hands Skia the whole mesh in one
copy, which for a large batch is the difference between a playable and an unplayable frame rate. A batch can be painted by a texture or by any shader of the
caller's own, a runtime shader included (`TriangleBatchSupport.isRuntimeShaderSampledPerVertex()` says whether a device honors one), so a single batch can sample
several images in painter's order. For a part of the scene that stays the same for many frames, [RetainedDrawing](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/helpers/RetainedDrawing.kt)
records what is drawn into it once and replays it with one call per frame.

A `Visible` actor still draws through a plain `DrawScope`, exactly as before. An actor that implements `Batched` instead describes its look, and the engine
draws consecutive batched actors of a layer together, one native call per run, rebuilding an actor's geometry only when its body or look changes:

```kotlin
class Coin(position: SceneOffset, texture: ImageBitmap) : Actor, Batched {
    override val body = BoxBody(initialPosition = position, initialSize = SceneSize(16.sceneUnit, 16.sceneUnit))
    override val look = SpriteLook(texture, filterQuality = FilterQuality.None)
}

class Bubble(position: SceneOffset) : Actor, Batched, Dynamic {
    override val body = BoxBody(initialPosition = position, initialSize = SceneSize(24.sceneUnit, 24.sceneUnit))
    override val look = EllipseLook(Color.Cyan)

    override fun update(deltaTimeInMilliseconds: Int) {
        body.rotation += (deltaTimeInMilliseconds * 0.001f).rad
    }
}
```

`RectangleLook`, `EllipseLook`, and `SpriteLook` cover shapes and sprites; a `CustomLook` emits its own geometry into a `TriangleBatch`. Plain and batched
actors mix freely and draw in the order their `drawingOrder` says. `demo-performance` switches between the two, and `demo-isometric-graphics` builds a whole
scene into batches by hand. The engine also offers `RenderWarmUp`, which times a game's drawing until it stops getting faster so a loading screen can wait for
it, and then tells what a frame costs the CPU, `BackgroundPass`, for computing a heavy field off the frame thread, and `WorkSlicer`, for cutting a long job into slices that let the browser draw in between.

Check out the [documentation](https://github.com/pandulapeter/kubriko/blob/main/documentation/README.md) for more details about these components.

## Core Concepts

### Coordinate System
Kubriko distinguishes between two coordinate systems:
- **Scene units** (`SceneUnit`, `SceneOffset`, `SceneSize`): A resolution-independent unit used for game logic and positioning within the world.
- **Screen pixels** (`Float`, `Offset`, `Size`): Standard Compose units used for final rendering and input handling.

Both coordinate systems are consistent with Compose: X is defined horizontally from left to right while Y determines the vertical measurement from top to bottom.

The `ViewportManager` handles the conversion between these two systems based on the current camera position and zoom level.

A body's `position` is where its `pivot` is in the scene: the center of a `BoxBody`, unless it is given another pivot. Rotation and scale are applied around the same point.

### Drawing Order
Layers are drawn in increasing order of `layerIndex` (0 by default), so a larger index is on top. Within a layer it is the other way around: the `Visible` actor with the smaller `drawingOrder` is on top. A null `layerIndex` is a layer of its own behind all the others.

### Trait-based Actor System
Instead of a complex inheritance hierarchy, `Actor` behavior is defined by implementing **Traits**. Examples include:
- `Visible`: For actors that should be rendered.
- `Batched`: For actors that describe their look instead of drawing it, so that the engine can draw many of them together.
- `Dynamic`: For actors that need to update their state every frame.
- `Positionable`: For actors with a location in the scene.
- `Disposable`: For actors that need to clean up resources when removed.

### Manager Lifecycle
Every `Manager` goes through a defined lifecycle managed by the `Kubriko` instance:
1. `onInitialize()`: Called once, when the `TickSource` is started (by default when the `KubrikoViewport` is first shown).
2. `onUpdate()`: Called on every tick, also while the game is paused.
3. `onDispose()`: Called when the engine is shut down.

A Manager's `Composable()` is never called before it has been initialized.

Managers are added to the engine at the moment of creation and can not be removed later on.
For components that need a more limited lifecycle use Actors. For more complex projects, multiple instances of Kubriko could be used. A Manager shared between instances is disposed as soon as any of them is disposed, so dispose the instances that share it together.

### Pausing
`stateManager.updateIsRunning(false)` pauses the game, but not the ticks:
- **Stopped**: `update()` of `Dynamic` actors (unless the `ActorManager` is created with `shouldUpdateActorsWhileNotRunning = true`), and the physics and particles plugins.
- **Still running**: `onUpdate()` of Managers, drawing, and the keyboard, pointer, gamepad, and collision callbacks. Check `stateManager.isRunning.value` in those that should respect the pause.

The game also pauses when it loses the focus: in the background, and, on Android and iOS alike, while the system covers it with something of its own (the notification shade, Control Center, or the app switcher), but not behind the app's own dialogs, popups, and on-screen keyboard, or next to another app in split screen. On desktop and the web it pauses whenever its window or page isn't the focused one.

When the game loses focus, the default `TickSource` stops ticking, so nothing in the second list but drawing is called either; held keys and pointers are reported as released.

### TickSource

[TickSource](https://github.com/pandulapeter/kubriko/blob/main/engine/src/commonMain/kotlin/com/pandulapeter/kubriko/helpers/TickSource.kt) controls when the
engine updates Managers and Actors. The default `TickSource.viewportFrames()` uses viewport frames, which updates the engine as part of a Compose-rendered game loop.

Alternative TickSources make it possible to run Kubriko without a mounted viewport, for example in headless simulations, tests, replay systems, editors, or
servers. `TickSource.fixedRate()` and `TickSource.fixedFrequency()` run from a coroutine, while `TickSource.manual()` advances only when explicitly ticked.
Custom implementations can extend `TickSource` and call `emitTick()` from any timing source.

More details are available in the dedicated TickSource documentation:

[TickSource documentation](https://github.com/pandulapeter/kubriko/blob/main/documentation/TICK_SOURCE.md)

## Scope

The `engine` module contains all the essential parts needed in a Kubriko game: the bare minimum feature set for drawing the viewport, dealing with state, and
managing actors. All other features should be added through [plugins](https://github.com/pandulapeter/kubriko/tree/main/plugins) or custom components.

## Public artifact

The artifact for this module has the following ID:
`io.github.pandulapeter.kubriko:engine`