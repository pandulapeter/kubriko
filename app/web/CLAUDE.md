<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# app/web — Web (Kotlin/Wasm) entry point

Kotlin/Wasm browser application. `fun main()` in `KubrikoShowcaseApp.kt` is the entry point.

## Entry point

`ComposeViewport(viewportContainerId = "composeViewport", configure = { isA11YEnabled = false }) { ... }` mounts the Compose tree into the full-page `#composeViewport` element of `index.html`. It gets its own container because `ComposeViewport` clears whatever element it mounts into, and the loading screen has to outlive the mount. Accessibility is disabled because it causes significant performance degradation on the Wasm target.

## Browser history / deeplink integration

The web target is the only platform that drives browser navigation. `KubrikoShowcase`'s `deeplink` and `onDestinationChanged` parameters are wired to the browser's History API:
- Navigation to an entry: `pushState` if the user was at the root, otherwise `replaceState`.
- Navigation back to root: `history.back()` if the session started at root (so the browser back button works naturally), otherwise `replaceState`.
- A `popstate` event listener syncs `currentPath` when the user presses the browser back/forward buttons.
- `WEB_ROOT_PATH_NAME` (from `BuildConfig`) is stripped from all paths before processing, allowing deployment under a sub-path.
- Exiting fullscreen is triggered on every destination change to avoid the fullscreen state persisting across entries.

## Fullscreen handling

`isInFullscreenMode` is `null` on iPhone browsers (fullscreen is not supported / meaningful), and `false` otherwise. The `onFullscreenModeToggled` callback calls `document.documentElement?.requestFullscreen()` / `document.exitFullscreen()`. A `fullscreenchange` event listener syncs the state if the user exits fullscreen via the browser's own UI. If the browser refuses the request (the returned promise rejects, or the method is missing and throws), the state is set back to `false`.

## Build / run

```bash
./gradlew :app:web:wasmJsBrowserDevelopmentRun   # Dev server
./gradlew :app:web:wasmJsBrowserDistribution      # Production build
```

## Load time

The production distribution is post-processed by the `injectWebPreloads` task in `build.gradle.kts`, which adds `<link rel="preload">` tags to the distributed `index.html` for the two wasm binaries and every resource the first frame waits for (fonts, string tables, icons, the welcome-screen and isometric-demo images). The app requests those resources strictly one after the other, so without preloading each one costs a network round trip. The preload set is defined by `webPreloadPatterns`; every pattern must match at least one file, so renaming or removing a preloaded resource fails the build until the pattern is updated. A pattern covering a module that `gradle.properties` can swap for a `-noop` blank is only listed when that module is in the build, so the `test-*` examples' pattern drops out of the set when `showcase.areTestExamplesEnabled` is `false` instead of failing a production build. The task also injects the uncompressed size of each preloaded file as `window.kubrikoResourceSizes`, and wraps everything it injects in marker comments so that re-running it replaces the block instead of duplicating it. The dev server does not get the preloads. Production webpack source maps are disabled since they are never deployed.

The loading screen in `index.html` shows a progress bar driven by a `window.fetch` wrapper that streams every fetched resource listed in the size table through a byte counter, so the wasm binaries stay on the streaming compilation path. Sizes have to come from the build because the host compresses the responses, which makes `Content-Length` useless; without the table (on the dev server) the bar stays hidden. The screen sits above the canvas, so nothing but `hideLoadingScreen()` can dismiss it; the only other change it goes through is the error state described below. The Kotlin entry point calls it through `KubrikoShowcase`'s `onFirstFrameDrawn` callback, which fires two frames into the composition — the second frame only resumes once the first has been presented, so the handover lands on content that is already on screen. That callback has to stay **outside** `KubrikoTheme`, which withholds its content until every Showcase entry's resources have loaded: wiring it inside kept the static loading screen up for the whole resource phase, hid Compose's own progress indicator behind it, and never dismissed it at all if a single resource stalled. Everything below the screen is painted `#6060AA` (`KubrikoColors.brandPrimary`) so the handover is seamless in either direction. The logo uses `metadata/logo.webp`; keep that image small since it competes with the wasm download for bandwidth.

Before loading `web.js` (appended from the inline script rather than through a static tag, after the fetch wrapper and regardless of whether a size table exists), the page validates a minimal module using a Wasm GC struct type and a legacy exception-handling tag with `try` / `catch_all`. When that fails it shows an "unsupported browser" message and never loads the app. While loading, `error` and `unhandledrejection` listeners (and a `web.js` load error) switch the screen to a sticky "couldn't start" message with a Reload button; errors without a thrown object (ResizeObserver notices, sanitized "Script error."), from another origin, or with an extension stack are ignored, and `hideLoadingScreen()` removes the listeners and still hides the screen even in the error state. The probe matches the binaries' **legacy** exception handling: if the build ever moves to the new exception proposal (`exnref` / `try_table`, e.g. a Kotlin default change or `-Xwasm-use-new-exception-proposal`), the probe's body must change with it. The production preloads in `<head>` still download the wasm on a browser that fails the probe.

After the Wasm probe, and still before `web.js`, the page asks a throwaway canvas for a WebGL 2 context and releases it at once. Without one, `ComposeViewport` writes a line of its own into its container and returns without an error, so nothing would ever dismiss or replace the loading screen. A browser that fails it is told that WebGL 2 graphics are off or unavailable on the device and that turning on hardware acceleration may help, not to update, since it may well be recent. The preloads download the wasm on such a browser too. Both failures go through `showUnsupported`, which lays the message out as a title, the reason, the minimum browser versions (the old-browser case only: the releases that first shipped Wasm GC with the legacy exception handling), what to try, and links to the native Showcase on Google Play, the App Store, and Steam; it has no Reload button, since reloading cannot help and costs the whole download. The screen scrolls from its top when such a message is taller than the window.

The wasm binaries dominate the download; the host serves them gzipped, and the file names are content hashes so revalidation after the host's short cache lifetime is a cheap 304.

Known limitations: iOS browsers have significant issues (performance, audio, frequent freezes). Chrome/Firefox desktop is near-JVM quality.
