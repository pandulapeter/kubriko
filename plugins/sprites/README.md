<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Sprites Plugin

The `sprites` plugin handles loading, caching, and rendering static and animated images (sprites) in Kubriko. It provides a simple API for preloading resources and managing frame-based animations.

## Features

- **SpriteManager**: Handles loading and caching of `ImageBitmap`s from resources.
- **AnimatedSprite**: A helper class for managing and drawing frame-based animations from a sprite sheet.
- **Preloading Support**: Easily track loading progress and ensure assets are ready before use.
- **Automatic Rotation**: Supports pre-rotated sprite sheets for improved performance.

## Usage

### 1. Register the Manager

Add the `SpriteManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    SpriteManager.newInstance(),
    // ... other managers
)
```

### 2. Preload Sprites (Optional)

You can preload individual `DrawableResource`s or `SpriteResource`s (which contain metadata about the sprite sheet, and have `preloadSprites` and `getSpriteLoadingProgress` for this) to ensure they are available when needed.

```kotlin
val spriteManager = kubriko.get<SpriteManager>()
spriteManager.preload(Res.drawable.player_idle, Res.drawable.player_run)

// Track loading progress
val progressFlow = spriteManager.getLoadingProgress(listOf(Res.drawable.player_idle))
```

**Note:** Preloading is optional. Calling `spriteManager.get()` for a resource that hasn't been loaded yet will trigger the loading process and return `null`. Subsequent calls will continue to return `null` until the resource is fully loaded and cached.

**Note:** Keep sprites out of density-qualified folders. They are decoded at their file's pixel size, so a variant in `drawable-xxhdpi/` (or any other density folder), which is picked by the screen's density and not scaled back, would make the sprite's size differ from device to device. Put them in `drawable/`; other qualifiers, such as `drawable-dark/` or a language, are fine.

### 3. Use AnimatedSprite (if you need it)

`AnimatedSprite` makes it easy to handle animations:

```kotlin
val playerIdle = AnimatedSprite(
    getImageBitmap = { spriteManager.get(Res.drawable.player_idle) },
    frameSize = IntSize(32, 32),
    frameCount = 4,
    framesPerRow = 4,
    framesPerSecond = 8f
)

// In your update loop
playerIdle.stepForward(deltaTimeInMilliseconds, shouldLoop = true)

// In your actor's DrawScope.draw()
playerIdle.draw(scope = this)
```

### 4. Pack sprites into an atlas (optional)

Batched actors (see the engine's `Batched` trait) showing sprites of the same bitmap draw together in one call. Declare
the sprites that appear together as an atlas, and `SpriteManager` packs them onto shared pages in the background:

```kotlin
spriteManager.loadAtlas(listOf(Res.drawable.coin, Res.drawable.gem, Res.drawable.player_idle))

// In a batched actor's update
look.setRegion(spriteManager.getRegion(Res.drawable.coin)) // null (draws nothing) until the atlas is packed

// A sprite sheet is packed whole, so its frames stay regions of one page
val playerIdle = AnimatedSprite.fromAtlas(
    getRegion = { spriteManager.getRegion(Res.drawable.player_idle) },
    frameSize = IntSize(32, 32),
    frameCount = 4,
    framesPerRow = 4,
)
playerIdle.stepForward(deltaTimeInMilliseconds, shouldLoop = true)
playerIdle.applyTo(playerLook)
```

Each sprite is surrounded by copies of its own edge pixels, so filtering never picks up a neighbor. Pages are at most
2048 pixels wide and tall, a size every platform supports; a sprite too large for one keeps its own bitmap.

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-sprites`
