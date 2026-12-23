<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Particles Plugin

The `particles` plugin provides a high-performance particle system for the Kubriko engine. It allows for the efficient creation, management, and rendering of large numbers of short-lived visual effects like smoke, fire, or explosions.

## Features

- **Efficient Pooling**: Automatically manages a pool of particle objects to minimize garbage collection.
- **Emission Modes**: Supports continuous emission and burst emission.
- **Customizable Particles**: Define your own particle behavior and rendering by implementing `ParticleState`.
- **Z-Order Support**: Particles can have their own drawing order.

## Usage

### 1. Register the Manager

Add the `ParticleManager` to your `Kubriko` instance. You can specify a maximum cache size for pooled particles.

```kotlin
val kubriko = Kubriko.newInstance(
    ParticleManager.newInstance(cacheSize = 2000),
    // ... other managers
)
```

### 2. Implement a Particle Emitter

Create an actor that implements the `ParticleEmitter` interface. You'll also need a custom `ParticleState` implementation.

```kotlin
class SparkEmitter(private val position: SceneOffset) : ParticleEmitter<SparkState> {
    // Half a particle per millisecond
    override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Continuous { 0.5f }
    override val particleStateType = SparkState::class

    override fun createParticleState() = SparkState().apply { reset(position) }

    override fun reuseParticleState(state: SparkState) = state.reset(position)
}

class SparkState : ParticleEmitter.ParticleState() {
    override val body = BoxBody(initialSize = SceneSize(4.sceneUnit, 4.sceneUnit))
    private var velocity = SceneOffset.Zero
    private var remainingLifetime = 0

    fun reset(position: SceneOffset) {
        body.position = position
        velocity = SceneOffset(AngleRadians.TwoPi * Random.nextFloat()) * 0.2f
        remainingLifetime = 500
    }

    // Returns whether the spark is still alive
    override fun update(deltaTimeInMilliseconds: Int): Boolean {
        body.position += velocity * deltaTimeInMilliseconds
        remainingLifetime -= deltaTimeInMilliseconds
        return remainingLifetime > 0
    }

    override fun DrawScope.draw() = drawRect(color = Color.Yellow, size = body.size.raw)
}
```

A state from `createParticleState` is not passed to `reuseParticleState`, so both have to set it up. Finished states are shared by every emitter with the same `particleStateType`, so `reuseParticleState` has to reset everything that differs between them.

### 3. Add the Emitter to the Game

Simply add your emitter actor to the `ActorManager`. The `ParticleManager` will automatically detect it and start managing its particles.

```kotlin
actorManager.add(SparkEmitter(position = SceneOffset.Zero))
```

Particles are drawn on layer 0, ordered among its actors by their `drawingOrder`, and clipped to their `body`. They stay in place while the game is paused.

### 4. One-shot Bursts

A `Burst` emits its particles at once, then the `ParticleManager` sets the mode to `Inactive`; set another `Burst` to repeat it. Particles outlive their emitter, so an explosion can remove itself as soon as it has emitted:

```kotlin
class Explosion(private val position: SceneOffset) : ParticleEmitter<SparkState> {
    private lateinit var actorManager: ActorManager
    override var particleEmissionMode: ParticleEmitter.Mode = ParticleEmitter.Mode.Burst(emissionsPerBurst = 100)
        set(value) {
            field = value
            if (value == ParticleEmitter.Mode.Inactive) actorManager.remove(this)
        }
    override val particleStateType = SparkState::class

    override fun onAdded(kubriko: Kubriko) {
        actorManager = kubriko.get()
    }

    override fun createParticleState() = SparkState().apply { reset(position) }

    override fun reuseParticleState(state: SparkState) = state.reset(position)
}
```

`ActorManager.removeAll()` removes the live particles too.

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-particles`
