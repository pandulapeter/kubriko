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
- `PathFinder.kt` (public): straight line first, then the search, then pulling it taut. It keeps the layers of the last eight radii.
- `implementation/ObstacleTracker.kt`, `implementation/ObstacleChanges.kt`: which obstacles stand still, and a ring of what changed.
- `implementation/Progress.kt`, `implementation/Blockade.kt`, `implementation/Retry.kt`: whether an actor gets ahead, what came to stand on its way since it was found, and when to look for a better one.
- `Navigator.kt`, `NavigationManagerImpl.kt`: one actor's way, and whose turn it is to have one looked for.

## Rules

- **Nothing allocates** in a tick or a search once the buffers have grown (`NavigationAllocationTest`, interpreted, so boxes that a JIT would
  hide are caught). A safe call on something returning a `SceneUnit` boxes it.
- **Nobody walks where it isn't known to be clear.** Without a way an actor waits (`waitHere`), and it stops before what comes to stand on the one it
  has, however far around a corner a step leads. A line is looked along at once if the tick's budget has room for it (`canLookAlongLines`), so that nobody waits for a straight way. `NavigatorRandomTest` holds
  crowds to it on every frame.
- **Who waits goes first.** An actor that stands still until its way is found is looked for before all that only may get a better one,
  but for one of those after every eight (`NavigationManagerImpl.waiting`, `improving`). Standing actors become obstacles, whose coming and going has others look again, so a crowd that waits
  feeds itself: `NavigationBenchmarkTest` prints how many stand still, which has to stay near zero. For the same reason a line to a destination isn't looked along again while in the queue,
  and looking for a better way in vain is done ever more rarely (`Retry`).
- **One inside of something** gets out without going deeper or through anything else if it can, and otherwise the shortest way through whatever there is
  (`isLeavingClean`), so that nobody is stuck for good in walls that overlap. Once it fits, it never goes in again. One only a little short of room, as beside
  the ground, which lines ask about in places, isn't inside: its search starts from the place right beside it that has enough (`findFittingPlaceBeside`).
- **A path belongs to a place and a destination, and both may be old.** It starts where the actor was before the frame the search began on, which one long
  frame may have taken around a corner since, so it is joined on the next `update` (`joinPath`), the first to know the position. It leads to
  `pathDestination`, not to the current one, or an actor would count as arrived while the way to where its destination went is looked for.
- **Obstacles are compared by identity**, since an actor's own `equals` may change while it is in the scene.
- **Navigators aren't registered anywhere**, so they need no disposal: each reads `ObstacleChanges` since it last looked, and one that
  fell too far behind looks for its way again.
- **An end that can't be reached** is swapped for the place with the least `detourLength`, not the nearest one, so that nobody walks around
  a lake to be a step nearer. Where nobody fits at the end, that also bounds the search (`canLeadToBest`).
- **A search doesn't notice what changes behind it.** The cells it went over may even have other standing places by the time the way is traced, near
  something that didn't change, so such a way is looked along again and ends before what isn't clear (`endBeforeBlocked`). Its `Navigator`
  goes through the changes since it began again once it has the way. Nothing else asked for meanwhile is kept, since it was about the way before.
- **A search only sees its window**, so where its cells ran out at the border, the end may be a pocket with a way on (`mayLeadOn`). A `Navigator`
  counts as arrived there only once a search from about there got it no nearer. Each such search has to gain more than two radii and
  the arrival distance, or one that rests a little short of the end would look forever. A `PathFinder` doesn't tell, since in the open
  every destination without a way in would look like that.
- **The walker's own mask** is left out of its search by forgetting the cells around it before and after, and its own
  changes are skipped by its `Navigator`. Without either, one that comes to stand at its end would search forever.
- An actor held up asks again after 600 ms, which has to stay longer than the tracker's 500 ms, so that what holds it up is in the way
  by then. After three times around the same place it counts as arrived, so that nobody walks into something forever. A new way is
  no progress by itself unless it ends nearer. Getting away from there clears the count, and so do a change of destination,
  area, or obstacles that calls for another way, `reset`, and not being asked for a while.
- A walker that isn't round (`reach`) is searched for as a circle and sets off for the next place `slack` early, since its corners stop
  it beside an arc's points, where it would count as held up at every corner.
- **A walker's area** (`confineTo` of a `Navigator` or a `PathFinder`, `WalkingArea`) is only looked at by the search, never by a `CellLayer`, which walkers of other areas
  share. A rectangle has no way out between two places in it, so places are checked and lines aren't. One that starts farther outside than
  its radius, or starts outside at all and doesn't get to its destination through the area alone, may walk anywhere until it gets in, but not out again.
- `maximumCellsPerTick` is the only limit on a tick's cost, so whatever is added to a search has to count towards it.
- `NavigationBenchmarkTest` prints the cost of a crowd with `KUBRIKO_STRESS=1`; compare before and after changing the search.
