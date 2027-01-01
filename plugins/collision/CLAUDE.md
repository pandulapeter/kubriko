<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-collision

Broad-phase AABB + narrow-phase SAT collision detection dispatched to `CollisionDetector` actors each tick.

## Key Files

- `src/commonMain/.../CollisionManagerImpl.kt` — detection loop; owns `collisionBuffer`
- `src/commonMain/.../SpatialHashGrid.kt` — public broad-phase index; backs the detection loop and consumer-side queries
- `src/commonMain/.../CollisionDetector.kt` — actor trait receiving `onCollisionDetected`
- `src/commonMain/.../mask/CollisionMask.kt` — sealed interface root
- `src/commonMain/.../mask/PolygonCollisionMask.kt` — convex hull; base for `BoxCollisionMask`
- `src/commonMain/.../extensions/CollisionMaskExtensions.kt` — the public collision queries
- `src/commonMain/.../implementation/NarrowPhase.kt` — the narrow phase (SAT, clipping, the three result modes and their file-level scratch state)
- `src/commonMain/.../implementation/PointNarrowPhase.kt` — the same for a point and a circle or a polygon
- `src/commonMain/.../implementation/PolygonSeparation.kt` — the axis along which two polygons overlap the least (SAT)
- `src/commonMain/.../implementation/RotationMatrix.kt` — mutable 2×2 matrix, no-alloc `transposeInto`

## Detection Loop (each tick)

1. Iterates only `CollisionDetector` instances (via `detectorsMirror`, an `ArrayList` mirror of the published list refilled on reference change — avoids per-frame persistent-list iterators)
2. For each detector, iterates `collidableTypes` list
3. Resolves the type's pre-filtered candidate list (`cachesByType`, one `CollidableTypeCache` per type). The per-type lists are built lazily via `KClass.isInstance` and marked stale when the collidable list changes — `isInstance` is reflective (slow on Wasm) and must not run per candidate per frame. Staleness is a generation counter compared against a primitive field on the cache, not a nullable map lookup, which would box the `Int` every frame
4. Broad phase: queries the type's `SpatialHashGrid` (held on the same cache, indexed in step with the candidate list) with the detector's AABB, so only masks near the detector are considered. A type with fewer than `MINIMUM_CANDIDATES_FOR_BROAD_PHASE` candidates gets no grid — bucketing it would cost more than the scan it replaces — and falls back to walking the candidate list. Every live grid is filled again and re-bucketed once at the top of the tick, before any detector is served, reading each candidate's `collisionMask` anew: an actor may switch to another mask object without the membership changing

   A membership change **empties** the candidate lists and grids rather than discarding them: both are refilled in place on the next request, so a spawn- or despawn-heavy scene keeps the array capacity that makes the steady-state broad phase cheap. Emptying them at the point of invalidation is what releases the actors that left the scene; a grid is kept (unused) when its type drops below the threshold, so a type hovering around it does not churn grids.
5. Candidate indices are copied into a reusable array and sorted, so a detector's collision list stays in candidate order rather than in whatever order the cell walk reached the masks
6. Narrow phase: skipping self, a type-dispatched algorithm via `hasCollisionWith` — the boolean-only twin of `collisionResultWith` that runs the same math but returns a pre-allocated sentinel instead of constructing a `CollisionResult` per colliding pair
7. Matching collidables collected into `collisionBuffer: MutableList<Collidable>` (the manager's, reused)
8. `onCollisionDetected(collisionBuffer)` called only when at least one hit found

**Critical**: `collisionBuffer` is a **shared buffer cleared between iterations**. Never store a reference to it — copy contents if needed beyond the callback.

Detection is O(D × T × C″): D = detectors, T = collidableTypes per detector, C″ = candidates of that type near the detector. Keep `collidableTypes` lists narrow.

## SpatialHashGrid

A uniform hashed-cell index over a set of `CollisionMask`s. Public, because game code needs the same broad phase for its own bounded queries; the detection loop is just its first consumer.

- Cell contents are index-linked lists in flat arrays: `bucketHeads[hash]` points at a bucket's first entry, `entryNextIndices` chains the rest, `entryMaskIndices` resolves an entry to its mask. Cells are hashed rather than stored densely, so world size costs nothing; a hash collision only adds candidates, which the exact bounds check filters back out
- Masks are identified by the index `add` returns. The grid stores nothing else, so payloads and filter flags live in consumer-owned arrays parallel to those indices
- `findCandidates` writes into the reusable `candidateIndices` buffer and returns the count; a mask reachable through several cells is reported once (`queryStamps` stamped per query, the counter only ever incrementing so the array needs clearing only when it grows)
- Cell size is derived from the mean mask extent at each `rebuild`, not configured — the engine cannot know a game's scale, and a constant would be wrong for most of them
- Two escapes keep degenerate input from dominating: a mask spanning more than `MAXIMUM_CELLS_PER_MASK` cells (a map-edge slab) is held aside in `oversizedMaskIndices` and offered to every query instead of being bucketed, and a query rectangle spanning more than `MAXIMUM_CELLS_PER_QUERY` cells tests every mask instead of walking cells (an unbounded one would not terminate)
- Masks with non-finite (`NaN` or infinite) bounds are ignored when sizing cells and kept in the oversized list, so one bad mask can neither collapse every mask into one cell nor be bucketed at cell `(0, 0)`
- Not thread-safe; queries must not be interleaved, since they share one result buffer and one stamp counter

## Narrow-Phase Algorithms

| Pair | Algorithm |
|---|---|
| Circle–Circle | Distance vs. sum-of-radii |
| Circle–Polygon / Polygon–Circle | SAT; circle transposed into polygon object space |
| Polygon–Polygon | Full SAT + Sutherland–Hodgman clipping; uses pre-allocated static buffers (zero allocation) |
| Point–Circle / Circle–Point | Squared distance vs. radius; normal along the line between the point and the center |
| Point–Polygon / Polygon–Point | `isSceneOffsetInside`; penetration and normal from the polygon face closest to the point |
| Point–Point | Returns `null` (no collision) |

Pass `shouldSkipAxisAlignedBoundingBoxCheck = true` to `collisionResultWith()` only when AABB overlap is guaranteed.

A caller that queries the same pair every frame can pass `reusableResult` to the three-argument `collisionResultWith()` overload: an overlap overwrites that `CollisionResult` (its properties have `internal set`) and returns it instead of allocating a new one; no overlap returns `null` and leaves it untouched. The physics plugin's `Arbiter` uses this.

## Kinematic Movement Response

`CollisionMaskExtensions.kt` also exposes two helpers for actors moved by writing their position directly (no physics plugin) that should be blocked by solid obstacles:

- `slidingMovement(desiredMovement, obstacles, maximumSlideIterations = 4)` — returns the portion of the intended movement that stays collision-free. It advances the receiver to the target, then pushes it back out of any overlap against the obstacle's `contactNormal` scaled by penetration (deepest overlap first, repeated up to `maximumSlideIterations` times). For convex obstacles the push-out cancels the component aimed into the obstacle and leaves the tangential one, so an angled approach glides around a round obstacle's edge while a head-on hit settles at the surface. Probes the receiver mask at candidate positions and restores it before returning (the caller commits the result); it never builds a `CollisionResult`, even while sliding: the narrow phase has a third mode that writes the contact normal and penetration into file-level scratch state, so the deepest overlap is tracked without allocating and the result stays bit-identical to resolving `deepestCollisionWith`.
- `depenetrationFrom(obstacles)` — returns the offset that separates the receiver from any obstacle it already overlaps (negated sum of each `CollisionResult`'s `contactNormal × penetration`), for recovering from spawn-inside-scenery cases the sweep cannot prevent.

All skip the receiver if it appears in `obstacles`. `slidingMovement` also has a `Collidable.slidingMovement(desiredMovement, collisionManager, …, isObstacle)` overload that builds the obstacle list from `CollisionManager.collidables` itself (rebuilt every call — the mask-list overload is the allocation-free path for per-frame movers).

For custom response that needs the contact details rather than a resolved movement, `deepestCollisionWith(obstacles)` and `firstCollisionWith(obstacles)` return the `CollisionResult` for the deepest / first overlapping obstacle (or `null`).

## Raycasting (`RaycastExtensions.kt`)

`raycast(origin, direction, maxDistance)` (on a single `CollisionMask` or a `List<CollisionMask>`) returns the nearest `RaycastHit` (`mask`, `point`, outward `normal`, `distance`) where the ray **enters** a mask, or `null`. `List<CollisionMask>.segmentCast(start, end)` is the "is anything between these two points?" convenience. Circle (quadratic) and polygon (per-edge entry, back-facing edges skipped) are supported; point masks are never hit; a ray starting inside a mask returns `null` (it enters no surface). The list form does a bounding-box reject before the per-shape math. For line-of-sight, hitscan, and screen-point picking.

## Mask Hierarchy

```
CollisionMask (sealed interface)
└── PointCollisionMask (open) — position + dirty-flag lazy AABB
    ├── CircleCollisionMask
    └── PolygonCollisionMask (open) — convex hull, centered on centroid
        ├── BoxCollisionMask — 4-vertex convenience wrapper
        └── EllipseCollisionMask — a 16-vertex polygon standing in for an oval
```

`ComplexCollisionMask` adds `size: SceneSize` and `isSceneOffsetInside(SceneOffset)`.

`PolygonCollisionMask` silently convexifies input via Andrew's monotone chain algorithm. **Concave polygons are not supported** — shapes are convexified at construction time.

`BoxCollisionMask` is centered on `initialPosition` (vertices derived from half-size). Its `size` is settable: a positive,
finite size rewrites the four corners in place without allocating (so a box can follow a scaling body every frame), in
exactly the values and order a box built at that size has (`BoxCollisionMaskResizeTest` holds them equal); a degenerate one
goes through the convex hull as the constructor does, and setting the size it already has (NaN included) changes nothing.
Both build from one table of a unit box's corners (`CORNER_SIGNS_X`/`Y`), which `replaceWithScaledShape` scales per axis,
the one way to reshape a polygon in place, so the vertices, normals, size, and revision can't fall out of step.

`EllipseCollisionMask` is the same: a unit shape (16 points around a circle, built from one mirrored quarter so it is
centered exactly) scaled per axis, so every narrow phase, raycast, and physics path takes it as a polygon with no code of its
own. An exact oval would need GJK and a quartic for oval against oval, which isn't worth it. Its vertices sit just outside
the oval so the polygon has the oval's area (and a physics body its mass); its `size` is the oval's, not the polygon's
slightly larger extent, and it draws its debug bounds as a true oval. It costs a 16-vertex SAT per pair, so a mask that is
always round stays a `CircleCollisionMask`. Keep the
in-place resize a mutation of the same instance: a `PhysicsBody` and a consumer's own `SpatialHashGrid` hold the mask, so a
replaced one would leave them with the old shape. Like a mask's position and rotation, its size is changed on the thread
that uses it; the arrays are never smaller than four vertices, so a box never swaps them.

A polygon keeps its vertices and inward normals in `FloatArray`s; the narrow phase, raycasts, and physics read them through
`vertexCount`/`vertexAt` (and the internal `normalAt`), which never allocate. The public `vertices` list is a snapshot,
the same instance until the shape changes, built again on the next read after that. Every shape change (a box's size, a
circle's radius, never a move or a rotation) increments `ComplexCollisionMask.shapeRevision`, which is how what depends on
the shape (a physics body's mass) learns of it with one comparison; a new way of changing a shape increments it too.

An empty or zero-size polygon (for example the default `PolygonCollisionMask()` or `BoxCollisionMask()`) behaves like a point at its position: point bounding box, `isSceneOffsetInside` true only at `position`, no debug outline. An empty one takes the point branches of the narrow phase.

## RotationMatrix

Mutable 2×2 matrix stored as two `SceneOffset` rows. `transposeInto(dest)` writes result into an existing instance — no allocation. Polygon masks own both `rotationMatrix` and `transposedRotationMatrix`, updated in-place when `rotation` is set. Avoid mutating `rotation` every frame on non-rotating bodies.

## Collidable + CollisionDetector Contract

- `Collidable` — any hittable actor; just position + mask, no callback
- `CollisionDetector extends Collidable` — receives `onCollisionDetected(List<Collidable>)`; declare `collidableTypes: List<KClass<out Collidable>>`
- `CollisionDetector` is never reported colliding with itself (`candidate !== detector`)
- To get `CollisionResult` (contact point, normal, depth): call `collisionMask.collisionResultWith(other.collisionMask)` inside the callback
- `CollisionManager.collidables` / `collisionDetectors` are public `StateFlow`s of the current actors, so game code can run its own queries (obstacle gathering, raycasts, spawn-clear checks) without re-deriving the lists from `ActorManager`

## Gotchas

- AABB dirty flag: position changes set `isAxisAlignedBoundingBoxDirty = true`; box recomputed lazily on the next read, which also clears the flag so subsequent reads hit the cache (physics reads AABBs in an O(n)-per-body loop — a missing reset here re-runs the full vertex transform on every read)
- `collisionDetectors` and `collidables` StateFlows are derived via `filterIsInstance` on `allActors` on `Dispatchers.Default`, pinned to main-thread via `asStateFlowOnMainThread`, as `IdentityList`s: a `StateFlow` would ignore a list in which an actor was replaced by an equal one. `ActorManager.actorsOfType` tells those apart too, but publishes on the batch processor's thread, so what a game reads on the main thread could change in the middle of a tick
- `PolygonCollisionMask.updateAxisAlignedBoundingBox()` iterates all vertices — avoid high-frequency rotation on high-vertex polygons
