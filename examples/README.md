<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Examples
This folder contains the implementation modules of the individual games, demos, and tests found in the Kubriko Showcase app.

## Implementation
Each module exposes a single Composable that is embedded into the menu system (located in the [app](https://github.com/pandulapeter/kubriko/tree/main/app)
module), as well as a [StateHolder](https://github.com/pandulapeter/kubriko/blob/main/examples/shared/src/commonMain/kotlin/com/pandulapeter/kubriko/shared/StateHolder.kt) instance that can be used to persist game state across configuration changes.

## Modules

### Games
These examples are simple, but fully completed games that achieve their feature set using multiple Kubriko plugins.
- [game-annoyed-penguins](https://github.com/pandulapeter/kubriko/tree/main/examples/game-annoyed-penguins) - Slingshot your penguins to a chaotic victory
- [game-blockys-journey](https://github.com/pandulapeter/kubriko/tree/main/examples/game-blockys-journey) - A tiny isometric RPG world for you to explore
- [game-space-squadron](https://github.com/pandulapeter/kubriko/tree/main/examples/game-space-squadron) - Use your spaceship to defend from alien invaders
- [game-wallbreaker](https://github.com/pandulapeter/kubriko/tree/main/examples/game-wallbreaker) - Break bricks with a bouncing ball and a paddle

### Demos
These examples demonstrate the usefulness of individual plugins.
- [demo-content-shaders](https://github.com/pandulapeter/kubriko/tree/main/examples/demo-content-shaders) - Playground for testing various shader effects
- [demo-navigation](https://github.com/pandulapeter/kubriko/tree/main/examples/demo-navigation) - Characters finding their way around obstacles
- [demo-particles](https://github.com/pandulapeter/kubriko/tree/main/examples/demo-particles) - Demo for editing and testing particle effects
- [demo-performance](https://github.com/pandulapeter/kubriko/tree/main/examples/demo-performance) - Stress test using a large number of dynamic actors
- [demo-physics](https://github.com/pandulapeter/kubriko/tree/main/examples/demo-physics) - Rigid body collisions, chains, explosions
- [demo-shader-animations](https://github.com/pandulapeter/kubriko/tree/main/examples/demo-shader-animations) - Examples for dynamic SKSL shader overlays

### Tests
These examples are used for testing the behavior of certain components.
- [test-audio](https://github.com/pandulapeter/kubriko/tree/main/examples/test-audio) - For testing the playback of music and sound effects
- [test-collision](https://github.com/pandulapeter/kubriko/tree/main/examples/test-collision) - For testing the collision detector plugin
- [test-input](https://github.com/pandulapeter/kubriko/tree/main/examples/test-input) - Playground for testing keyboard, pointer and gamepad input

### Noop test modules
As tests are not intended to be available in production builds, the following modules provide blank implementations for them.
- [test-audio-noop](https://github.com/pandulapeter/kubriko/tree/main/examples/test-audio-noop) - Blank implementation of the Audio test.
- [test-collision-noop](https://github.com/pandulapeter/kubriko/tree/main/examples/test-collision-noop) - Blank implementation of the Collision test.
- [test-input-noop](https://github.com/pandulapeter/kubriko/tree/main/examples/test-input-noop) - Blank implementation of the Input test.

### Other
Various other modules.
- [shared](https://github.com/pandulapeter/kubriko/tree/main/examples/shared) - Contains code shared by the modules above