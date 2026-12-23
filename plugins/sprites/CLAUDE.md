<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-sprites internals

## Resource loading pipeline
Resources are identified by `SpriteResource(drawableResource: DrawableResource, rotation: Rotation)`.
`DrawableResource` wraps Compose Multiplatform's typed resource reference (generated from
`commonMain/composeResources/`). Raw bytes are read via
`getDrawableResourceBytes(getSystemResourceEnvironment(), resource)` on the manager's coroutine
scope, then decoded platform-specifically to `ImageBitmap`. Rotation baking happens at decode time,
not at draw time.
`SpriteManager.newInstance(imageLoader = …)` replaces this whole step (reading, decoding, and rotating); Kubriko
Creator uses it to read a project's sprites through the project's class loader in its embedded Scene editor.

## Null-while-loading contract
`get(resource)` follows a strict state machine, kept in one map (`SpriteStates`):
1. **Not in the map**: puts in a new `Loading`, launches the background load, returns `null`.
2. **`Loading`**: the load is already in progress, returns `null`.
3. **`WarmingUp`**: decoded but not yet GPU-warmed, returns `null`.
4. **`Ready`**: returns the `ImageBitmap`.

Sprites are asked for, loaded, and unloaded on different threads, so every step is one atomic change that only applies to
the very state instance it started from (`SpriteStates.replace`): one caller launches the load, and a load from before an
`unload()` neither brings the sprite back nor interferes with the load of a later request.

A failed load is retried in the background with exponential backoff (500 ms doubling, capped at 8 s) for as long as the
resource stays requested, so a transient failure recovers and loading progress can still reach `1f`. `unload()` ends
the retries, and a load that finishes after `unload()` is discarded instead of making the sprite resident again. Only
the first failure of a resource prints its stack trace; later ones are logged (when logging is enabled).

Callers must handle `null` every frame until the sprite is ready. The typical pattern in
`Dynamic.update()` is to early-return or draw a placeholder when `get()` returns `null`.

## Warm-up phase
After decoding, bitmaps become `WarmingUp` and are drawn once in the manager's
`Composable()` override: the full source into a 1×1 destination at the canvas origin with alpha
1/255 (`WARM_UP_ALPHA`). This uploads the texture to GPU before first visible use, preventing a
hitch. Alpha 0 would not work: Skia quick-rejects a draw with a fully transparent source-over paint
before it touches the image, and so would a destination outside the canvas. After 100 ms (`WARM_UP_TIMEOUT_MS`) the sprite
becomes `Ready` regardless of whether the Canvas draw fired. `finishWarmingUp()` is idempotent.

## Platform differences in decoding
- **Android**: uses `BitmapFactory.decodeByteArray` with density scaling (`inDensity`/`inTargetDensity`); only downscales (no upscale from low-dpi resources). Rotation via `android.graphics.Matrix`.
- **Desktop / iOS / Web** (one `skikoMain` actual): uses Skia `Image.makeFromEncoded`, then draws into a `Surface.makeRasterN32Premul` canvas with rotation transform. Same downscale-only density logic as Android (CMP-5657).
- All platforms decode at MDPI (160 dpi) target density with the resource density set to MDPI as well, so every file decodes at its own pixel size. The variant is picked by the `getSystemResourceEnvironment()` density, though, so density-qualified folders (`drawable-xxhdpi/`, …) are not supported: their sprites would change size from device to device. Other qualifiers (theme, language) are fine.

## SpriteResource vs DrawableResource
`DrawableResource` is the raw Compose resource handle. `SpriteResource` wraps it with an optional
`Rotation` (NONE/90/180/270). The same `DrawableResource` with different rotations is stored as
separate cache entries. Use `DrawableResource.toSpriteResource(rotation)` as the idiomatic
conversion. Calling `get(DrawableResource)` delegates to the `SpriteResource` overload through
`defaultSpriteResources`, a canonical rotation-NONE wrapper per `DrawableResource` — games reach
cached sprites through this overload from drawing code and `AnimatedSprite` callbacks, so it must not
allocate a wrapper per lookup.

## AnimatedSprite frame layout
Frames are packed row-first in a single sprite sheet `ImageBitmap`. Construction parameters:
- `frameSize: IntSize` — pixel size of one frame in the sheet (pre-rotation).
- `framesPerRow: Int` — number of columns in the sheet.
- `frameCount: Int` — total frames (last row may be partial).
- `orientation: SpriteResource.Rotation` — rotates the coordinate system used to compute
  `srcOffset`, so the sheet can be stored rotated without affecting draw output size.

`_frameIndex` is a `Float` accumulated by `stepForward`/`stepBackwards`; `frameIndex` (Int) is
`floor(_frameIndex)`. Animation speed formula: `delta * speed * framesPerSecond / 1000`. The
`getImageBitmap: () -> ImageBitmap?` lambda should capture `{ spriteManager.get(resource) }` so
`isLoaded` reflects real-time cache state.

## Drawing a sprite inside Visible.draw()
```kotlin
override fun DrawScope.draw() {
    animatedSprite.draw(this)  // no-op if not loaded yet
}
```
For static sprites: `spriteManager.get(resource)?.let { drawImage(it) }`. Both paths are
allocation-free when the bitmap is cached.

## Mip chains
`TextureMipChain` (built lazily, each level once, every level marked immutable through the engine's `markImmutable`) and
`TextureMipChainCache` (one chain per texture key, rebuilt only when the key's bitmap is replaced) moved here from
Tesselar. `SpriteManager.getMipChain` hands every caller one shared chain per resource, which its `Ready` state holds, so it goes with the sprite on `unload`. Chains
are not thread-safe: build and read them from the drawing thread. Tests replace the downscale and the immutable marking
through the internal constructor, so they need no Skia runtime.

## Atlases
`loadAtlas`/`loadSpriteAtlas` hand back a `SpriteAtlas` at once and do the rest on the manager's scope: every sprite is
loaded for the atlas itself (through the same retrying `loadUntilLoaded` as `get`, but never through the cache, so the
individual bitmaps are dropped once copied), then packed, then warmed up like a sprite (`pendingAtlases`, drawn by the same
`Composable`), and only then published, so `getRegion` stays null until a page can be drawn without a hitch. Pages are
packed once, after each sprite had a few tries (`ATLAS_ATTEMPTS`): one that keeps failing (a corrupt image) would
otherwise blank every sprite of the atlas, so it is packed without it, and the sprite keeps retrying and joins as a region
of its own bitmap (`withOwnBitmap`), since putting it on a page would mean packing every page again.
- **Layout works on sizes alone** (`AtlasPacker`, a skyline packer, tallest first, first page with room): it is what the
  pure tests cover. Pages are capped at 2048 (`DEFAULT_MAXIMUM_PAGE_SIZE`, the size every target takes as a texture) and
  only as large as what they hold; a sprite too large keeps its own bitmap as its region.
- **Padding is the sprite's own edge pixels** (`forEachAtlasBlit`: the sprite, four stretched edges, four stretched
  corners), copied with nearest sampling and `BlendMode.Src` after clearing the page (a new Skia bitmap is not zeroed).
  Two pixels by default, so level 1 of a page's mip chain doesn't mix neighbors either. A sheet is packed whole, so its
  frames touch as they do in the file.
- **Pages are marked immutable** once drawn; Skia would otherwise copy a drawn-into bitmap on every draw.
- Drawing into a page fails on Android for a hardware bitmap (which a custom `imageLoader` may return); the atlas then
  falls back to every sprite's own bitmap (`unpackedAtlas`) rather than never loading.
- `SpriteAtlas`'s state is one `StateFlow` (`Loading`, a `PackedAtlas`, or `Unloaded`): `publish` only moves it from
  `Loading`, so an `unloadAtlas` racing the warm-up always wins. `promoteAtlas` publishes before it takes the atlas off
  `pendingAtlases`, since `addOwnBitmap` only adds to a published atlas. The mip chains of an atlas's bitmaps live in its
  `PackedAtlas`, not in the manager, so they go with it however an unload races a draw; `getMipChain(region)` of
  a region on no loaded atlas is null rather than a chain built anew on every call.
- The pixel copy is tested with real Skia in this module's `desktopTest`, the one library test classpath besides the
  engine's that has the native runtime.
