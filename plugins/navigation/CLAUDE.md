<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-navigation

Finds ways around the collision plugin's masks, on its `SpatialHashGrid`, and keeps them up to date for each actor.

## Layers, lowest first

- `implementation/MaskDistance.kt`, `implementation/Geometry.kt`: exact distances of places and segments to masks. Everything else
  relies on them being exact and signed (negative inside), so a gap is walkable by its real width, not by cells.
- `implementation/Surroundings.kt`: what is in the way of a place or a line, the masks and the `NavigationGround` together.
- `implementation/CellLayer.kt`: the cells for one radius, each with **a standing place that is not its center** where the center is too
  near to something: it is pushed out to just clear of it, off the ground along the slope of `roomAt`. This is what finds a gap that lies between two centers. Kept until
  `forget`, whose margin has to cover both how far a cell looks and how far its place may be pushed.
- `implementation/RouteSearch.kt`: the A* over a window of cells, resumable, so the manager can spread it over ticks. A step is judged by
  the real line between two standing places, bending it where it cuts a corner (`isBentLineClear`). `addBends` has to bend exactly
  as that did, since the bends aren't kept.
- `PathFinder.kt` (public): straight line first, then the search, then pulling it taut. It keeps the layers of the last four radii.
- `implementation/ObstacleTracker.kt`, `implementation/ObstacleChanges.kt`: which obstacles stand still, and a ring of what changed.
- `Navigator.kt`, `NavigationManagerImpl.kt`: one actor's way, and whose turn it is to have one looked for.

## Rules

- **Nothing allocates** in a tick or a search once the buffers have grown (`NavigationAllocationTest`, interpreted, so boxes that a JIT would
  hide are caught). A safe call on something returning a `SceneUnit` boxes it.
- **Navigators aren't registered anywhere**, so they need no disposal: each reads `ObstacleChanges` since it last looked, and one that
  fell too far behind looks for its way again.
- **An end that can't be reached** is swapped for the place with the least `detourLength`, not the nearest one, so that nobody walks around
  a lake to be a step nearer. Where nobody fits at the end, that also bounds the search (`canLeadToBest`).
- **A search doesn't notice what changes behind it**, so its `Navigator` goes through the changes since it began again once it has the
  way. Nothing else asked for meanwhile is kept, since it was about the way before.
- **The walker's own mask** is left out of its search by forgetting the cells around it before and after, and its own
  changes are skipped by its `Navigator`. Without either, one that comes to stand at its end would search forever.
- An actor held up asks again after 600 ms, which has to stay longer than the tracker's 500 ms, so that what holds it up is in the way
  by then. After three times around the same place it counts as arrived, so that nobody walks into something forever. A new way is
  no progress by itself: only getting away from there, or a change that opens a way, clears the count.
- A walker that isn't round (`reach`) is searched for as a circle and sets off for the next place `slack` early, since its corners stop
  it beside an arc's points, where it would count as held up at every corner.
- **A walker's area** (`confineTo` of a `Navigator` or a `PathFinder`, `WalkingArea`) is only looked at by the search, never by a `CellLayer`, which walkers of other areas
  share. A rectangle has no way out between two places in it, so places are checked and lines aren't. One that starts farther outside than
  its radius, or doesn't get to its destination through the area alone, may walk anywhere until it gets in, but not out again.
- `maximumCellsPerTick` is the only limit on a tick's cost, so whatever is added to a search has to count towards it.
- `NavigationBenchmarkTest` prints the cost of a crowd with `KUBRIKO_STRESS=1`; compare before and after changing the search.
