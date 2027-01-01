<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-physics

Impulse-based rigid-body physics via KPhysics/JPhysics. Depends on `plugin-collision` for mask types.

## Key Files

- `src/commonMain/.../PhysicsManagerImpl.kt` — update loop, broad/narrow phase, arbiter pool, joint solving
- `src/commonMain/.../implementation/SweepAndPrune.kt` — the broad phase's pair finder (`findPairs`)
- `src/commonMain/.../PhysicsBody.kt` — wraps a `ComplexCollisionMask`; holds velocity, force, mass, friction, restitution
- `src/commonMain/.../RigidBody.kt` — Actor trait; extends `Collidable`
- `src/commonMain/.../JointWrapper.kt` — Actor trait exposing a `Joint` to the simulation
- `src/commonMain/.../joints/` — `JointToBody` (body–body spring), `JointToPoint` (body–fixed-point spring)
- `src/commonMain/.../explosions/` — `ProximityExplosion`, `RaycastExplosion`, `ParticleExplosion`
- `src/commonMain/.../rays/Ray.kt` — single ray; `updateProjection(bodies)` then read `rayInformation`

## Body Shapes

`PhysicsBody` requires a `ComplexCollisionMask`:
- `CircleCollisionMask(initialRadius, initialPosition)` — mass from `π r² × density`
- `PolygonCollisionMask(vertices, ...)` — auto convex-hulled and centered. **No concave bodies.**

For a rectangle, use `PolygonCollisionMask` with four corner vertices or `BoxCollisionMask`.

## Shape Changes

A body's mass and inertia follow its mask's shape: `syncCollisionMasksWithBodies` calls `followShapeChanges` on every body
each step, which works them out again from the `density` when `ComplexCollisionMask.shapeRevision` moved (a resized box, a
circle's new radius), so a body that grows gets heavier without the game knowing physics is involved. Collisions need nothing
of their own, since the narrow phase reads the mask itself. A body made static (`setStatic`, or `density = 0f`) stays static.
An impulse follows a shape change first, since a game may apply one right after resizing. The velocity is kept, so a body that
grows keeps its speed rather than its momentum, which is what a game expects of an object that changes size.

## Static Bodies

Set `density = 0f` to make a body static — `invMass` and `invInertia` become zero, integration is skipped. Two static bodies in contact are also skipped.

## Critical: Position Sync Required in `Dynamic.update()`

`PhysicsManager` moves `physicsBody.position` and `physicsBody.rotation` directly (`PhysicsBody.turn` carries over what 32 bits round off a rotation of many turns, so that a wheel spins as fast after hours). The `Visible` `BoxBody` and `collisionMask.position` are **NOT** updated automatically. At any other than the usual step length, `PhysicsBody.move` does the same for the position. Every `RigidBody + Dynamic` must copy back:

```kotlin
override fun update(deltaTimeInMilliseconds: Int) {
    body.position = SceneOffset(physicsBody.position.x, physicsBody.position.y)
    body.rotation = physicsBody.rotation
    collisionMask.position = body.position
    (collisionMask as? PolygonCollisionMask)?.rotation = body.rotation
}
```

Forgetting this leaves rendering and collision detection out of sync.

## Simulation Parameters

- `gravity: MutableStateFlow<SceneOffset>` — default `(0, 9.81)` scene units/s²; Y positive = downward
- `simulationSpeed: MutableStateFlow<Float>` — pure time multiplier: it scales the dt of the steps, and above 1 their number too (`advance`, the next whole number, at most 4 per 16 ms, with a `SPEED_TOLERANCE` for a speed eased to 1 that rounding left just above it), since joints and contacts are only stable in steps of a usual length. What a step changes shrinks with its dt (`share`: the tension of the joints, the correction of overlaps, and `PhysicsBody.stepScale`: the thresholds of the setters), so bodies and joints take the same path at any speed (`PhysicsSpeedRandomTest`); only stacks rest higher in shorter steps, where gravity presses them less far into each other before the correction: by half of what they sink at 1, at 0.5 or 1.1 (`PhysicsStackSpeedTest`). That is also why no step may get shorter for the sake of one body, such as to have a force count for exactly its frame: every stack and stiff joint of the scene would move with it (`PhysicsFrameRateRandomTest`). At 0 no step runs (`freeze`), but the forces are cleared: actors go on updating, unlike in a pause, so one pushing on every frame would otherwise save up a blow for the moment the speed is raised
- `penetrationCorrection: Float` (constructor-only, default 0.2) — fraction of overlap corrected per usual step; too high causes jitter

Simulation pauses when `stateManager.isRunning` is false.

## Fixed-Timestep Accumulator

`onUpdate` does **not** integrate one Euler step the size of the tick delta. It accumulates real elapsed
time and runs `step(dt)` — recycle arbiters, `broadPhaseCheck`, `semiImplicit`, penetration resolution —
in constant `FIXED_TIME_STEP_IN_MILLISECONDS` (16 ms) quanta, carrying the remainder between ticks. This
keeps the simulation frame-rate independent: at 10 FPS one ~100 ms tick runs ~6 small steps instead of one
huge one. A single large step is what caused tunneling (bodies jump past each other before collision is
detected), joint blow-up (springs overshoot rest length), and stuck/repeating contacts at low frame rates.

- Collisions are re-detected **every sub-step** — that is what prevents tunneling; do not hoist
  `broadPhaseCheck` out of the loop. Sweep-and-prune temporal coherence holds across sub-steps (bodies
  barely move per step), so the extra broad-phase passes stay near-O(n).
- `step()` calls `syncCollisionMasksWithBodies()` before the broad phase. Collision detection reads each
  body's `collisionMask`, but integration/penetration resolution move `physicsBody.position/rotation`; the
  owning actor's `update()` only reconciles them once per tick. Without the per-step sync, all sub-steps in
  one tick would detect collisions against frozen geometry — re-resolving the same stale penetration N times,
  which explodes resting stacks and freezes launched bodies at low frame rates. Do not remove this sync. Static
  bodies (`invMass == 0`) are skipped because they never move during the simulation.
- `MAXIMUM_SUB_STEPS_PER_TICK` (8) caps worst-case cost and prevents the spiral of death. Frame rates
  down to ~7.5 FPS stay fully time-accurate; below that the sim runs slower rather than exploding (backlog
  is dropped, not caught up in a burst).
- 16 ms is the per-step dt the engine was tuned against at 60 FPS (`16 * simulationSpeed 1 / 100`).
- The accumulator is not advanced while `isRunning` is false, so resuming does not trigger a catch-up burst.
- **Forces/torques are applied across every sub-step of a tick, then cleared once per tick** (in
  `clearForcesAndTorques`, gated on `didStep`, for static bodies too, or one made movable later would get all of
  them at once) — **not** per sub-step. A force set on a tick is integrated
  over that tick's full simulated time, so a continuous force (set each frame) produces the same acceleration
  at any frame rate. Clearing per sub-step instead would apply the force for only ~16 ms of a longer tick,
  making it weaker at low frame rates.
  Gating the clear on `didStep` matters above the sub-step rate (>~62 FPS), where a tick can add to the
  accumulator without running a step: the force must survive to the tick that steps, not be cleared unapplied.
  So `applyForce` on every tick counts for a whole step per tick there, and pushes harder. Weighting a force by its
  tick's share of the step isn't the fix: one applied for a single tick would then depend on where in a step it falls.
- **A pause leaves the forces alone**: what is applied during it adds up and lands with the first step after it, since a
  launch given to a body of a level loaded behind a menu, or in the very tick that pauses, has to arrive.
- **A tick works on one snapshot of the bodies and joints**: a body added meanwhile would otherwise be stepped for
  part of the tick, and lose its force to the clearing.
- Because `force` persists across sub-steps, **drag is integrated straight into velocity** in
  `applyLinearDrag` rather than routed through `body.force` (which would let it accumulate across sub-steps).
  Gravity was always applied directly to velocity each sub-step and is unaffected.
- For an instantaneous velocity change (a launch, a kick), use `applyLinearImpulse` — it is dt-free and
  therefore frame-rate independent by construction. Do **not** emulate an impulse with `force / deltaTime`;
  it breaks under sub-stepping.

## Hardcoded Velocity/Force Thresholds (not configurable)

Setters clamp values to zero: velocity/force magnitude < 0.1 → `Zero`; angular velocity absolute < 0.01 → `Zero`; torque absolute < 0.1 → `Zero`. Those of the velocities are for a usual step and shrink with a shorter one's dt (`stepScale`), or gravity could never start a fall in slow motion; `stepScale` is kept between the steps, for the velocities that the game sets. `stopIfTooSlow` applies the unscaled ones at the end of a shorter step, to a body that a usual step would leave too slow as well, so that a dampened body stops as soon at any speed.

## Joints (Hooke's Law + Dampening)

```kotlin
object : JointWrapper {
    override val physicsJoint = JointToBody(
        physicsBody1 = bodyA, physicsBody2 = bodyB,
        jointLength = 24f.sceneUnit, jointConstant = 2000f, dampening = 0.0001f,
        canGoSlack = false,  // true = rope behaviour (resists extension only)
        offset1 = SceneOffset.Zero, offset2 = SceneOffset.Zero,
    )
}
```

Add the `JointWrapper` actor to the scene alongside the bodies it connects.
A body that isn't in the scene holds its end where it is but gets no impulse (`isBeingStepped`): it isn't moved, so it would gather
speed on every step and be flung away once added. Its velocity counts in the dampening all the same, as a static body's does: a game that
moves a lift or a drag handle itself sets it to match, and what hangs from it would be dampened against the world otherwise. A joint's constants are those of the impulse in a usual step of 16 ms at a speed of 1, and a shorter one gives its share of it; the dampening counts the velocities as a usual step would have them (`velocityInUsualStep`), or ropes would hang lower in shorter steps.

## Explosions

| Class | Behaviour |
|---|---|
| `ProximityExplosion(epicenter, proximity)` | Impulse to all bodies within radius; no line-of-sight check |
| `RaycastExplosion(epicenter, noOfRays, distance, worldBodies)` | Impulse to first hit per ray only |
| `ParticleExplosion(epicenter, noOfParticles, lifespan)` | Creates `PhysicsBody` particles; call `createParticles()` before `applyBlastImpulse()` |

## Arbiter Pooling

`PhysicsManagerImpl` pools `Arbiter` objects to avoid per-frame allocation. Do not hold references to arbiters beyond the physics update — they are recycled every tick.

The pool is refilled with an indexed loop (not `addAll`, which copies through `toArray()`), an arbiter's contact is an unboxed `SceneOffset` field, and each arbiter reuses its own `CollisionResult` through the `reusableResult` overload of `collisionResultWith`, so contacts cost no allocation per step.

## Broad Phase: Sweep-and-Prune

`SweepAndPrune.findPairs()` (`implementation/SweepAndPrune.kt`, called from `broadPhaseCheck()`) keeps body indices sorted by AABB left edge (insertion sort over reusable `IntArray`/`FloatArray` scratch buffers — nearly O(n) per frame thanks to temporal coherence; the order is reset to identity whenever the `rigidBodies` list reference changes). Each body is then only tested against neighbors whose x-extents can still overlap. AABBs are read once per body per frame into the scratch arrays.

**Order preservation is load-bearing**: candidate pairs are packed into a `LongArray` as `(minIndex shl 32) or maxIndex` and sorted before the narrow phase, restoring the exact `(i, j)` order of a naive nested loop. The sequential impulse solver iterates arbiters in insertion order, so changing pair order would change simulation results. Do not "optimize away" the pair sort.

The `>=` x-axis break condition matches `isOverlapping` exactly (touching edges count as non-overlapping), so the sweep prunes no pair the full AABB check would have accepted. Bodies with `NaN` bounds sort last (their left edge is read as `+inf`) and never collide, so one bad body cannot unsort the array and hide other bodies' contacts.

`applyLinearDrag` early-returns when `linearDampening == 0f` (the default) or velocity is zero — a zero drag force is a no-op —, takes at most the whole velocity, or a strong drag in a long step would turn the body around until its velocity is NaN, and reuses the computed magnitude instead of calling `normalized()`, which would take the same square root twice.
