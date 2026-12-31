<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Physics Plugin

The `physics` plugin adds a 2D rigid body physics simulation to Kubriko. It allows actors to have physical properties like mass, friction, velocity, and gravity, and handles collisions and joints between them.

## Features

- **Rigid Body Dynamics**: Realistic movement with forces, impulses, and torque.
- **Multiple Shapes**: Supports circular and polygonal physics bodies.
- **Joint Systems**: Connect bodies together with distance joints (to other bodies or fixed points).
- **Ray casting**: Query the world for intersections along a line.
- **Explosions**: Support for various types of area-of-effect forces (proximity, ray-scatter, etc.).
- **Configurable World**: Customizable gravity and simulation speed.

## Usage

### 1. Register the Manager

Add the `PhysicsManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    PhysicsManager.newInstance(
        initialGravity = SceneOffset(0f.sceneUnit, 9.81f.sceneUnit)
    ),
    // ... other managers
)
```

### 2. Implement RigidBody

Any actor that should be part of the physics simulation must implement the `RigidBody` interface and provide a `PhysicsBody`.

```kotlin
class Crate : RigidBody, Dynamic {
    override val body = BoxBody(initialSize = SceneSize(10.sceneUnit, 10.sceneUnit))
    override val collisionMask = BoxCollisionMask(
        initialPosition = body.position,
        initialSize = body.size,
    )
    override val physicsBody = PhysicsBody(
        collisionMask = collisionMask,
        density = 1f,
        restitution = 0.5f
    )

    override fun update(deltaTimeInMilliseconds: Int) {
        body.position = physicsBody.position
        body.rotation = physicsBody.rotation
    }
}
```

The simulation moves the `physicsBody` and its mask; copying the result to the `body` that gets drawn is up to the actor. A crate that should keep doing so far outside the viewport overrides `isAlwaysActive`.

### 3. Apply Forces and Impulses

You can manipulate physical objects by applying forces or impulses:

```kotlin
// Apply a sudden jump impulse
crate.physicsBody.applyLinearImpulse(SceneOffset(0f.sceneUnit, (-2000f).sceneUnit))

// Apply a push force; it is cleared after the tick, so call this on every tick for a constant push
crate.physicsBody.applyForce(SceneOffset(2000f.sceneUnit, 0f.sceneUnit))
```

Above about 62 frames per second a force applied on every frame pushes harder, since every frame counts for a whole 16 ms step of the simulation. Forces applied while the game is paused add up and take effect together after it. For a push that stays the same or changes slowly, set the body's `force` on every frame to the sum of that frame's pushes instead, and its `torque` too if they are off-center, which is as strong at any frame rate. A push of a single frame, such as a jump, is one for an impulse: set as a force, it may be replaced by the next frame before the simulation gets to it. For a constant acceleration the `gravity` of the `PhysicsManager` or the `velocity` of the body.

Both are divided by the mass, which is the area of the mask times its density: 100 for the crate above.

## Credits

- [KPhysics](https://github.com/KPhysics/KPhysics)
- [JPhysics](https://github.com/HaydenMarshalla/JPhysics)

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-physics`
