/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sprites

import androidx.compose.ui.graphics.ImageBitmap
import com.pandulapeter.kubriko.manager.Manager
import kotlinx.coroutines.flow.Flow
import org.jetbrains.compose.resources.DrawableResource

/**
 * Manager responsible for loading and caching sprite images.
 *
 * It handles the loading of [DrawableResource]s and [SpriteResource]s into [ImageBitmap]s.
 *
 * The first time a resource is requested, it is registered for loading.
 * To ensure a sprite is available immediately, use the [preload] or [preloadSprites] functions.
 *
 * Sprites are decoded at their file's pixel size (one image pixel per unit of the size the game draws them at), so
 * they must not use density qualifiers: keep them in `drawable/` (theme or language qualifiers such as `drawable-dark/`
 * are fine, as they do not change the pixel size). A density-qualified variant (`drawable-xxhdpi/` and so on) is chosen
 * by the screen's density and is not scaled back, so the sprite's size would change from device to device.
 *
 * @param isLoggingEnabled Whether to enable logging for this manager.
 * @param instanceNameForLogging Optional name for logging purposes.
 */
sealed class SpriteManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "SpriteManager",
) {

    /**
     * Returns a [Flow] representing the cumulative loading progress of the specified [drawableResources].
     */
    abstract fun getLoadingProgress(drawableResources: Collection<DrawableResource>): Flow<Float>

    /**
     * Preloads the specified [drawableResources] into memory.
     */
    abstract fun preload(vararg drawableResources: DrawableResource)

    /**
     * Preloads the specified [drawableResources] into memory.
     */
    abstract fun preload(drawableResources: Collection<DrawableResource>)

    /**
     * Retrieves the [ImageBitmap] for the given [drawableResource].
     * Returns null if the resource is not yet loaded. It has to be a raster image, such as a PNG or a WebP: vector ones never load.
     * A resource that fails to load is retried in the background until it loads or is unloaded, so the result stays
     * null meanwhile.
     */
    abstract fun get(drawableResource: DrawableResource): ImageBitmap?

    /**
     * Unloads the specified [drawableResource] from memory.
     */
    abstract fun unload(drawableResource: DrawableResource)

    /**
     * Returns a [Flow] representing the cumulative loading progress of the specified sprite [resources].
     */
    abstract fun getSpriteLoadingProgress(resources: Collection<SpriteResource>): Flow<Float>

    /**
     * Preloads the specified sprite [resources] into memory.
     */
    abstract fun preloadSprites(vararg resources: SpriteResource)

    /**
     * Preloads the specified sprite [resources] into memory.
     */
    abstract fun preloadSprites(resources: Collection<SpriteResource>)

    /**
     * Retrieves the [ImageBitmap] for the given sprite [resource].
     * Returns null if the resource is not yet loaded. It has to be a raster image, such as a PNG or a WebP: vector ones never load.
     * A resource that fails to load is retried in the background until it loads or is unloaded, so the result stays
     * null meanwhile.
     */
    abstract fun get(resource: SpriteResource): ImageBitmap?

    /**
     * Unloads the specified sprite [resource] from memory.
     */
    abstract fun unload(resource: SpriteResource)

    /**
     * The [TextureMipChain] of the given [drawableResource], for drawing it smaller than its own size, or null while
     * [get] would return null. Every caller is handed the same chain, so each level is built only once; it is dropped
     * when the resource is [unload]ed.
     */
    abstract fun getMipChain(drawableResource: DrawableResource): TextureMipChain?

    /**
     * The [TextureMipChain] of the given sprite [resource], for drawing it smaller than its own size, or null while
     * [get] would return null. Every caller is handed the same chain, so each level is built only once; it is dropped
     * when the resource is [unload]ed.
     */
    abstract fun getMipChain(resource: SpriteResource): TextureMipChain?

    /**
     * The [TextureMipChain] of the bitmap [region] lies on (an atlas page, usually), shared by every region of that
     * bitmap, so each level is built only once, or null when no loaded atlas holds that bitmap (a region kept after
     * [unloadAtlas], for example). Divide a region by `2^k` to find it on level `k`. The chain goes with its atlas when
     * that is unloaded. Allocates nothing once the chain exists, so it can be called every frame.
     */
    abstract fun getMipChain(region: SpriteRegion): TextureMipChain?

    /**
     * Declares the unrotated sprites of [drawableResources] as belonging together, and packs them onto shared pages
     * in the background: see [SpriteAtlas]. Each call packs an atlas of its own, which stays loaded until
     * [unloadAtlas]; the sprites are loaded for it on their own, so [get] still loads a sprite separately if asked. A
     * sprite that still fails after a few tries doesn't hold the others back: the atlas is packed without it, and it
     * joins once a retry loads it, as a region of its own bitmap.
     *
     * @param drawableResources The sprites to pack. A drawable listed more than once is packed once.
     * @param maximumPageSize The largest width and height a page may have, in pixels. The default suits every target.
     * @param paddingInPixels How many pixels of its own edges surround each sprite on its page.
     */
    abstract fun loadAtlas(
        drawableResources: Collection<DrawableResource>,
        maximumPageSize: Int = SpriteAtlas.DEFAULT_MAXIMUM_PAGE_SIZE,
        paddingInPixels: Int = SpriteAtlas.DEFAULT_PADDING_IN_PIXELS,
    ): SpriteAtlas

    /**
     * Declares the sprite [resources] as belonging together, and packs them onto shared pages in the background: see
     * [SpriteAtlas]. Each call packs an atlas of its own, which stays loaded until [unloadAtlas]; the sprites are
     * loaded for it on their own, so [get] still loads a sprite separately if asked. A sprite that still fails
     * after a few tries doesn't hold the others back: the atlas is packed without it, and it joins once a retry loads
     * it, as a region of its own bitmap.
     *
     * @param resources The sprites to pack. A sprite listed more than once is packed once.
     * @param maximumPageSize The largest width and height a page may have, in pixels. The default suits every target.
     * @param paddingInPixels How many pixels of its own edges surround each sprite on its page.
     */
    abstract fun loadSpriteAtlas(
        resources: Collection<SpriteResource>,
        maximumPageSize: Int = SpriteAtlas.DEFAULT_MAXIMUM_PAGE_SIZE,
        paddingInPixels: Int = SpriteAtlas.DEFAULT_PADDING_IN_PIXELS,
    ): SpriteAtlas

    /**
     * Stops loading [atlas], or releases its pages once loaded: its regions turn null, and the mip chains of its
     * bitmaps go with it.
     */
    abstract fun unloadAtlas(atlas: SpriteAtlas)

    /**
     * Where the unrotated sprite of [drawableResource] lies in the first loaded atlas holding it, or null while no such
     * atlas is loaded. Allocates nothing, so it can be called every frame.
     */
    abstract fun getRegion(drawableResource: DrawableResource): SpriteRegion?

    /**
     * Where the sprite [resource] lies in the first loaded atlas holding it, or null while no such atlas is loaded.
     * Allocates nothing, so it can be called every frame.
     */
    abstract fun getRegion(resource: SpriteResource): SpriteRegion?

    companion object {
        /**
         * Creates a new [SpriteManager] instance.
         *
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): SpriteManager = SpriteManagerImpl(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )

        /**
         * Creates a new [SpriteManager] instance that loads sprites with [imageLoader] instead of reading the drawables
         * through Compose resources: for resources the default loader can't reach, such as those of classes loaded by
         * another class loader.
         *
         * @param imageLoader Loads a sprite on the manager's coroutine scope, applying its [SpriteResource.rotation], and
         *   decoding it at its file's pixel size to match the default loader. Returning null (or throwing) is a failed
         *   load, which is retried like a failed default load.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            imageLoader: suspend (SpriteResource) -> ImageBitmap?,
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): SpriteManager = SpriteManagerImpl(
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
            imageLoader = imageLoader,
        )
    }
}
