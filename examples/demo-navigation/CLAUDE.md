<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# demo-navigation CLAUDE.md

The reference for using `plugin-navigation` by hand: characters walk between random places, the player drags the obstacles or calls everybody
to a place by tapping it, and the ways taken are drawn.

- `NavigationDemoManager` is a Manager and an Actor (`PointerInputAware`). It makes the scene, holds the dragged obstacle, and keeps
  `collisionMasks`, everything a `Walker` is stopped by.
- `Walker` keeps a `Navigator` and does both halves of not walking into things: the plugin takes it around what stands still, and
  `slidingMovement` stops it at what moves (another walker, or an obstacle being dragged) and pushes it out of an obstacle dropped on
  it. A game leaving out the second half has walkers passing through each other.
- `Obstacle` tells the plugin nothing when it is dragged: the plugin notices by itself.
- `PathRenderer` is an `Overlay`, since a way isn't within the bounds of any body.
- The scene is a portrait 1600 units high, so it fits a phone, and destinations are picked from what the viewport shows.
