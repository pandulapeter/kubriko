<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

Kubriko is a 2D game engine built on Compose Multiplatform, targeting **Android, Desktop (Windows/Linux/macOS), iOS, and Web (Kotlin/Wasm)**. The repo contains the engine library, its plugins and tools (all published to Maven Central under `io.github.pandulapeter.kubriko`), and the "Kubriko Showcase" demo app that exercises them.

## Build, run, test

Requires **JDK 21** (the Kotlin Multiplatform toolchain pins language version 21; the `gradle/build-logic` build itself compiles against JDK 17). Use the `./gradlew` wrapper.

```bash
./gradlew build                       # Build everything
./gradlew :engine:build               # Build a single module (path = Gradle project path)
./gradlew :app:desktop:run            # Run the Showcase app on Desktop (JVM)
./gradlew :app:web:wasmJsBrowserDevelopmentRun   # Run the Showcase app in a browser
./gradlew :app:android:installDebug   # Install the Showcase app on a connected Android device/emulator
./gradlew desktopTest                 # Run the unit tests of every module on the desktop JVM
./gradlew :creator:run                # Run Kubriko Creator against this repository's libraries, published to Maven Local first (settings.gradle.kts adds that to any run of it, from the root or creator/)
./gradlew :creator:allTests           # Run every Kubriko Creator module's unit tests (plain JVM modules, so not part of desktopTest); :creator:<module>:test runs one
                                      # KUBRIKO_CREATOR_INTEGRATION=true also builds every project template for real (see creator/template/src/test/.../template/CLAUDE.md)
node engine/src/webMain/checkTriangleBridge.mjs  # Check the bridge's embedded JS
./gradlew :engine:desktopTest --tests "com.pandulapeter.kubriko.KubrikoTest"   # Single test
./gradlew publishToMavenCentral --no-configuration-cache   # Publish (CI uses this)
```

iOS runs from Xcode / the IDE run configuration (Mac only); there is no `gradlew` run task for it.

`.run/` holds the shared IDE run configurations, the Showcase's for every platform (Android, plus a debug and a release one each for Desktop, iOS, and Web) and Kubriko Creator's (no license header, the IDE would drop it), and they are the only ones a clone gets: the Kotlin Multiplatform plugin's own generated ones are switched off in the committed `.idea/kmp-plugin-settings.xml`, the shared Android one keeps Android Studio from adding its default, and the shared Xcode schemes keep Xcode from adding `iosApp`. The rest of `.idea/` stays untracked but `xcode.xml`, which points the iOS configurations at the Xcode project. The pre-commit hook refuses a commit that deletes any of them, which the IDE does now and then.

## Build configuration flags

`gradle.properties` holds flags that change what gets compiled into the Showcase app (toggled at the buildscript level so excluded code/resources never enter the build):

- `showcase.areTestExamplesEnabled` — include the `test-*` example modules vs. their `-noop` blanks
- `showcase.isDebugMenuEnabled`, `showcase.isSceneEditorEnabled` — swap real tool modules for `-noop` ones
- `showcase.shouldShowUnfinishedGames`
- `library.version` — the published artifact version
- `showcase.versionName`, `showcase.buildNumber` — the Showcase app's version, shared by every platform; the build number is Android's version code and the iOS `CFBundleVersion`, and has to be raised for every release

**Testing**: `commonTest` runs on the desktop JVM (the Wasm and iOS test tasks are disabled), and, in the nightly tests, in headless Chrome and on an iOS simulator as well (`-Pkubriko.runCommonTestsEverywhere=true` with `wasmJsBrowserTest` or `iosSimulatorArm64Test`), so what needs the JVM, a second thread, or a bitmap's pixels goes in `desktopTest`. What only a browser shows (the triangle bridge's and the shaders' pixels, `localStorage`, the mouse capture) goes in `webTest`, which only those nightly tests run. Every module's `desktopTest` already depends on `:tools:test-fixtures` (manual-tick instance, `awaitProcessed`, counting actors, allocation measurement, `registerSkiaGraphics`) — use it instead of hand-rolling a harness. A test classpath has the native Skia runtime only where its module adds `compose.desktop.currentOs`, as those that compose a viewport offscreen or read pixels do; a test elsewhere must not create a real `ImageBitmap` or draw. Compose registers its Skia graphics only when a window or an offscreen scene starts, so a test that creates a bitmap, canvas, or paint without one calls `registerSkiaGraphics()` (test fixtures) first. `KUBRIKO_STRESS=1 ./gradlew :engine:desktopTest` runs the long randomized suites (`ActorLifecycleChurnTest`), as the nightly CI job does, with Kubriko Creator's `ProjectOrderRandomTest` and `RandomWindowTest`. `Tests` (`.github/workflows/tests.yml`) runs `desktopTest` and `:creator:allTests` on every pull request and every push to `main` (except documentation-only ones), and nightly with `KUBRIKO_STRESS=1`; it also builds every published artifact for every platform on Linux, as the release does (`publishToMavenLocal` under a throwaway version, everything a release does but signing and uploading), and, nightly on macOS, whose Xcode the templates' iOS builds need, compiles every Kubriko Creator project template against such a publish (`ProjectTemplateIntegrationTest`), and the Village fixture (`VillageBuildIntegrationTest`), and plays the starter's web build in headless Chrome (`WebGameIntegrationTest`), and runs Kubriko Creator's end-to-end checks under Xvfb on Linux (`creator-end-to-end`), and the Showcase's release build on Android emulators, every entry of it (`android_smoke.sh`). `[Library] Publish` and `[Showcase] Publish all` publish nothing before every test passed on their very commit, the library's asking for everything the nightly run does (`full`), whichever run ran it: they run only what no run of the commit has passed yet (`release_tests.py`), so a release of a commit whose full `Tests` run is green needs no macOS runner for its tests. `[Showcase] Publish all` (`.github/workflows/showcase-publish-all.yml`) is the Showcase's release: after the tests it calls the Android, iOS, web and desktop publishing workflows side by side, each of which can still be dispatched alone. A release that lacked a runner finishes itself: its last job (`release-finished.yml`) starts `finish-release.yml`, which runs its failed jobs again, for a day, unless something failed for real (`release_outcome.py`); so every publishing job has to stay safe to run again, and a failed Maven Central upload is left to a person.

**Checks**: `.github/scripts` holds quick checks with their own Python tests (`python3 -m unittest discover -s .github/scripts -p 'test_*.py'`): `check_license_headers.py` (the MPL-2.0 header on every source file, script, workflow and `CLAUDE.md`), `check_sizes.py` (main Kotlin files at most 500 lines, functions at most 120 (members of classes and objects too); a change may not push a file, function, or constructor past its limit or grow one already past it; primary constructors at most 12 parameters, data classes exempt; a `CLAUDE.md` past its word budget only gets a note), `check_regexes.py` (regular expression braces Android's ICU refuses), `check_wav_files.py` (WAV files Android 10 can't load, or any Android cuts short), and `check_doc_names.py` (names a `CLAUDE.md` quotes that the code no longer has; `--staged` judges only added lines, with paths it lists every stale name for a sweep). Formatting is ktlint through Spotless (`./gradlew spotlessApply` fixes, `spotlessCheck` checks), with the rules `.editorconfig` leaves enabled; the `kubriko-style` convention plugin sets it up, applied by both library plugins and by every other module itself. `.githooks`, once enabled per clone with `git config core.hooksPath .githooks`, runs the checks and the unit tests before a commit; a Claude Code session changes product code in a worktree and lands it with `.githooks/land`, and builds with `.githooks/gradle` in place of `./gradlew` (`commit-messages` skill). `Tests` runs them too, all but `check_doc_names.py`. `[Library] Publish` refuses a release whose tag isn't `library.version`, or whose version is already on Maven Central, before anything builds. Every workflow sets up the JDK and Gradle through `.github/actions/setup-jdk`. Every workflow's Gradle build but the Maven Central upload runs through `.github/scripts/gradlew_retrying.sh`, which runs it again (up to three times, a minute apart, then two) when its output names a failed download: Maven Central answers the runners' shared addresses with 429 now and then, which Gradle doesn't retry, so the runs again, and the Gradle builds their tests start, read Google's mirror of it first, and Central only for what the mirror doesn't have yet (`maven_central_mirror.init.gradle`, put into the Gradle user home for them); a daemon that died under it is run again at once, the JVM's crash report summarized in the log first. Any other failure ends the step at once. The upload isn't retried, so that a failed upload is never sent twice; everything is built and signed before it, retried. A job that can run on macOS (the nightly `Templates and shared tests on macOS`, the iOS build, and the desktop build's legs) gets two more tries when GitHub finds no runner for it and cancels it without a step run: `find-unacquired.yml`, called after it and after its second try (`-again`, then `-third`), asks the API whether it never started (`unacquired_jobs.py`) and waits (20, then 60 minutes) first, since a retry made at once is cancelled too. The cancelled job still fails its run, and a caller may not be handed a called workflow's result or outputs after it, so what jobs did is always read from the API (`job_states.py`), and a job that is tried again has a name no other job of the run has. A caller of these workflows grants them `actions: read`.

## Module layout

Top-level Gradle areas (each has its own README with details):

- `engine/` — core: the `Kubriko` instance, `KubrikoViewport`, default Managers, the Actor/Trait system, geometry types. Artifact: `io.github.pandulapeter.kubriko:engine`
- `plugins/` — opt-in feature modules; each exposes a Manager (sometimes new Traits). Artifacts: `io.github.pandulapeter.kubriko:plugin-<name>`
- `tools/` — development-time modules not meant to ship to players. Artifacts: `io.github.pandulapeter.kubriko:tool-<name>`
- `examples/` — the games/demos/tests embedded in the Showcase app; canonical "how to use Kubriko" references.
- `creator/` — Kubriko Creator, a standalone desktop game editor (in progress): Actor types built from Events and Blocks, generated into plain Kotlin, embedded Scene editing, git, and an AI assistant. `creator/CLAUDE.md` and each package's own hold its rules, `creator/plan/` what is planned. Split into Gradle modules under `creator/` (`creator/CLAUDE.md` → Modules); the app is `:creator`. Not published as a library, and nothing under `engine/`, `plugins/`, or `tools/` may depend on it.
- `app/` — the Showcase shell (menu system + per-platform entry points: `android`, `desktop`, `ios`, `web`, `shared`). Intentionally atypical (runs many Kubriko instances in parallel), so not a best-practices source.
- `gradle/build-logic/` — an `includeBuild` of convention plugins. **All module build files apply these, not raw Compose/KMP plugins** (Kubriko Creator's modules apply `kubriko-creator-module`, its app only `kubriko-style`).

## Core architecture

The engine is a small core extended granularly by plugins. The key objects:

### `Kubriko` (`engine/.../Kubriko.kt`)
A `sealed interface` created via:
```kotlin
val kubriko = Kubriko.newInstance(
    vararg manager: Manager,
    tickSource: TickSource = TickSource.viewportFrames(),
    isLoggingEnabled: Boolean = false,
    instanceNameForLogging: String? = null,
)
```
- Owns all Managers and thus the entire game state.
- `kubriko.dispose()` stops the TickSource, disposes all Managers (actors still in the scene receive `Disposable.dispose()`, but not `onRemoved()`), cancels the coroutine scope.
- `kubriko.get<T: Manager>()` retrieves a Manager by type (throws if not registered or disposed).
- The internal Manager set is deduplicated by class; the last instance of a class wins, in its own place in the order. Default Managers (see below) are auto-added unless explicitly overridden.
- Custom subclasses of the four built-in `Manager` sealed classes are **not** supported; always use `.newInstance()`.
- Persist the `Kubriko` instance across configuration changes (e.g. in a `remember {}` or ViewModel).

### `KubrikoViewport` (`engine/.../KubrikoViewport.kt`)
```kotlin
KubrikoViewport(modifier, kubriko, windowInsets = WindowInsets.safeDrawing)
```
The Composable that renders the game canvas. With the default `TickSource.viewportFrames()`, Managers are fully initialized after the first composition. The viewport also feeds focus state to `StateManager`.

### Managers (`manager/Manager.kt`)
Abstract base for all game-global state and logic. Key contract:
- Created with the `Kubriko` instance; cannot be added or removed at runtime.
- Lifecycle: `onInitialize(kubriko)` → `onUpdate(deltaTimeInMilliseconds: Int)` (every tick) → `onDispose()`.
- Default built-in Managers are initialized first; custom Manager initialization order follows registration order.
- `scope` (the Kubriko `CoroutineScope`) and the `manager<T>()` delegate are only valid after `onInitialize`.
- `manager<T>()` / `manager(T::class)` — lazy delegate that resolves another Manager at init time. Throws if that Manager was not registered.
- `autoInitializingLazy { }` — lazy property initialized during `onInitialize`.
- `Flow<T>.asStateFlow(initialValue)` / `asStateFlowOnMainThread(initialValue)` — convenience to pin a Flow to the Manager's scope.
- `Composable(windowInsets)` — optional override to render UI inside the viewport.
- `processModifier(modifier, layerIndex, gameTime)` / `processOverlayModifier(modifier)` — optional override to inject Compose modifiers into game world layers or the overlay.
- `log(message, details, importance)` — guarded by `isLoggingEnabled`.

### Default Managers (auto-created unless overridden)

**`ActorManager`**
```kotlin
ActorManager.newInstance(
    initialActors: List<Actor> = emptyList(),
    shouldUpdateActorsWhileNotRunning: Boolean = false,
    shouldPutFarAwayActorsToSleep: Boolean = true,
    farAwayActorSleepMargin: SceneUnit? = null,
    invisibleActorMinimumRefreshTimeInMillis: Long = 100,
    shouldComposeLayers: Boolean = true,
)
```
- `add(vararg Actor)` / `add(Collection<Actor>)` — batched, background-thread addition; `Actor.onAdded(kubriko)` fires just before, on that same background thread (for operations issued before `start()`: synchronously on the thread calling `start()`); adding an actor that is already present is a no-op.
- `addAllowingEquals(Collection<Actor>)` — `add`, but one that only equals an actor in the scene is added too (membership otherwise goes by `equals`, so of two equal data-class actors `add` leaves one out).
- `remove(vararg Actor)` / `remove(Collection<Actor>)` / `removeAll()` — batched, background-thread removal; `Actor.onRemoved()` fires just after, on that same background thread (for operations issued before `start()`: synchronously on the thread calling `start()`).
- `allActors: StateFlow<ImmutableList<Actor>>`, `visibleActorsWithinViewport`, `activeDynamicActors` — observable collections.
- `actorsOfType<T>()` — a `StateFlow` of the actors of one type (a trait or an interface of the game's own too), maintained from what each batch changed: use it instead of filtering `allActors`, which scans the whole scene on every change. A type stays tracked for good, so ask for a fixed handful.
- `shouldPutFarAwayActorsToSleep` — `Dynamic` actors outside the viewport stop receiving `update()` unless `isAlwaysActive = true` (not applied while the viewport has no size).

**`StateManager`**
```kotlin
StateManager.newInstance(
    shouldAutoStart: Boolean = true,
    focusDebounce: Long = platform default,
)
```
- `isFocused: StateFlow<Boolean>` — set by the engine, true while any viewport showing the instance is focused; false once the last viewport showing the instance leaves composition (a never-shown, headless instance stays focused). On Android and iOS alike, false in the background and while the system covers the game (notification shade, Control Center), but not behind the app's own dialogs and keyboard, or next to another app in split screen.
- `isRunning: StateFlow<Boolean>` — false when paused or not focused.
- `updateIsRunning(Boolean)` — pause/resume; only effective while `isFocused` is true.

**`ViewportManager`**
```kotlin
ViewportManager.newInstance(
    aspectRatioMode: AspectRatioMode = Dynamic,
    initialScaleFactor: Float = 1f,
    minimumScaleFactor: Float = 0.2f,
    maximumScaleFactor: Float = 5f,
    viewportEdgeBuffer: SceneUnit = 0f.sceneUnit,
    initialTargetFrameRate: TargetFrameRate = TargetFrameRate.Limit(60),
)
```
- `AspectRatioMode` variants: `Dynamic` (matches screen), `FitHorizontal(width)`, `FitVertical(height)`, `Fixed(ratio, width, alignment)`, `Stretched(size)`. `aspectRatioMode: StateFlow<AspectRatioMode>` / `setAspectRatioMode(AspectRatioMode)` change it at runtime.
- `cameraPosition`, `size` (pixels), `scaleFactor`, `topLeft`, `bottomRight` — observable state.
- `setCameraPosition(SceneOffset)`, `addToCameraPosition(Offset)`, `setScaleFactor(Float)`, `multiplyScaleFactor(Float)` — camera control.
- `setHeadlessSize(Size)` — a viewport size for an instance no `KubrikoViewport` shows (one a test ticks by hand), whose size is otherwise zero.
- `targetFrameRate: StateFlow<TargetFrameRate>` / `setTargetFrameRate(TargetFrameRate)` — runtime update-rate control. `TargetFrameRate.Limit(fps)` (default `Limit(60)`) caps to an absolute, refresh-rate-independent rate; `TargetFrameRate.DisplayDefault` ticks every display frame (device maximum); `TargetFrameRate.DisplayDivider(divisor)` ticks every `divisor`-th display frame (the classic frame-divider behavior, so the rate scales with the panel's refresh rate). A throttled target sleeps through the display frames between its ticks rather than awaiting each one, so a low `Limit` no longer costs a redraw per vsync on the Skia-backed platforms (see `engine/CLAUDE.md` → Tick Dispatch).
- Coordinate conversion (scene ↔ screen) is handled internally; use `topLeft`/`bottomRight` for world-space bounds.

**`MetadataManager`**
- `fps`, `totalRuntimeInMilliseconds`, `activeRuntimeInMilliseconds` — perf counters, plain primitive values that allocate nothing (never `StateFlow`s, which box every value). Backed by Compose snapshot state: a Composable or a draw block reading one follows it, and `snapshotFlow { metadataManager.fps }` observes one from a coroutine while a Compose UI runs.
- `maximumDisplayRefreshRate: StateFlow<Float?>` — the panel's own ceiling in Hz (not the rate it currently runs at, so an engine refresh-rate hint doesn't move it), `null` on the web, capped at 60 on an iPhone whose `Info.plist` lacks `CADisableMinimumFrameDurationOnPhone`. Targets that divide it evenly are the ones a variable-refresh panel can settle on and present with even pacing, so it is what a frame rate menu should be built from.
- `platform: Platform` — sealed hierarchy: `Android`, `Desktop.MacOS/Linux/Windows`, `IOS`, `Web`.

### Actors (`actor/Actor.kt`)
```kotlin
interface Actor {
    fun onAdded(kubriko: Kubriko) = Unit   // batch processor thread (before start(): the thread calling start()), right before addition
    fun onRemoved() = Unit                  // batch processor thread (before start(): the thread calling start()), right after removal
}
```
In-game objects or responsibilities. Added/removed at runtime via `ActorManager`. Capabilities come entirely from Traits.

### Actor Traits (engine)

| Trait | Purpose |
|---|---|
| `Visible : Positionable, LayerAware` | Has a visual representation; must implement `DrawScope.draw()`. Requires `BoxBody`. `drawingOrder` controls paint order (lower = drawn on top). `shouldClip` clips to body bounds. `isVisible` can hide without removing. |
| `Dynamic` | Hooks into the game loop: `update(deltaTimeInMilliseconds: Int)`. `isAlwaysActive = true` to update even when off-screen. |
| `Positionable` | Has a `body: PointBody` (position in scene). |
| `LayerAware` | Belongs to a rendering layer via `layerIndex: Int?` (default `0`; layers drawn in increasing order). |
| `Overlay : LayerAware` | Draws directly onto the viewport (not world-space): `DrawScope.drawToViewport()`. `overlayDrawingOrder` controls paint order. |
| `Disposable` | `dispose()` is called by the engine before `onRemoved()`, and (without `onRemoved()`) for every actor still in the scene when the Kubriko instance is disposed. Use for resource cleanup. |
| `Group` | Contains `actors: List<Actor>`; adding/removing a `Group` adds/removes all its children simultaneously. |
| `Identifiable` | Optional `name: String?`; auto-assigned if null when added. Names are **not** enforced unique. |
| `Unique` | Marker interface — ensures only one instance of this type exists at a time. Adding a second automatically removes the first. |
| `Batched : Visible` | Describes a `look` instead of drawing: `RectangleLook`, `EllipseLook`, `SpriteLook` (texture region, tint, filter), or a `CustomLook` emitting into a `TriangleBatch` in body coordinates. Consecutive batched actors of a layer draw as runs, one native call each, in the exact `drawingOrder`; geometry is rebuilt only when the body or the look's `revision` changes (`CustomLook.invalidate()`). Give each actor its own look. `draw()` still works for direct callers (the scene editor). |

### Actor Bodies

- `PointBody` — position only; used by `Positionable`.
- `BoxBody : PointBody` — adds `size: SceneSize`, `pivot: SceneOffset` (rotation/scale center, clamped to `[0, size]`), `scale: Scale`, `rotation: AngleRadians`. Computes an `AxisAlignedBoundingBox` lazily (dirtied on any property change). Used by `Visible`.

### `TickSource` (`helpers/TickSource.kt`)
Decouples the update loop from the viewport. Passed to `Kubriko.newInstance()`.

| Factory | Behavior |
|---|---|
| `TickSource.viewportFrames()` | Default. Started by `KubrikoViewport`; ticks from Compose frames while visible and focused. Pauses on focus loss by default; `shouldPauseOnFocusLoss = false` keeps it ticking, but `StateManager.isRunning` still turns false, so Dynamic actors also need `ActorManager`'s `shouldUpdateActorsWhileNotRunning = true`. |
| `TickSource.fixedRate(intervalInMilliseconds)` | Coroutine-based; delta = configured interval. First tick delta = 0. Requires explicit `start()`. |
| `TickSource.fixedFrequency(ticksPerSecond)` | Coroutine-based; delta = measured elapsed time. Re-syncs if behind; a gap over 2 s restarts the timeline with a 0 delta. First tick delta = 0. Requires explicit `start()`. |
| `TickSource.manual()` | Advances only on explicit `tick(deltaTimeInMilliseconds)`. Deterministic; use for tests/replay. Requires `start()`. |

Lifecycle: `start()` initializes Kubriko if needed, applies queued actor operations, and begins emitting ticks; `stop()` suspends ticks; `kubriko.dispose()` stops and disposes everything. Calling `start()`/`stop()` multiple times is safe, from any thread (`onStart()`/`onStop()` never overlap).

Custom TickSource: extend `TickSource`, call `emitTick(delta)` from any timing source (never concurrently with itself). Override `onStart()`/`onStop()`/`onDispose()` for resource management. Use `onInitialize(kubriko)` if you need the Kubriko instance before start. `emitTick()` is safe to call before `start()`.

### Coordinate system
Two parallel systems, both share Compose's convention (X left→right, Y top→down):
- **Scene units** (`SceneUnit`, `SceneOffset`, `SceneSize`, `Scale`, `AngleRadians`/`AngleDegrees`) — resolution-independent; used for all game logic and positioning. All are `@JvmInline value class` wrappers.
- **Screen pixels** (`Float`, `Offset`, `Size`) — Compose units; used for final rendering and raw input.

Create scene types with extension properties: `1f.sceneUnit`, `SceneOffset(x, y)`, `SceneSize(w, h)`. Extension helpers live in `helpers/extensions/`.

`SceneOffset` direction constants: `Zero`, `Left`, `Right`, `Up`, `Down`, `UpLeft`, `UpRight`, `DownLeft`, `DownRight`.

`Scale` holds independent `horizontal` and `vertical` float factors. `Scale.Unit = Scale(1f, 1f)`.

### `Timer` (`helpers/Timer.kt`)
Utility for time-based callbacks:
```kotlin
val timer = Timer(timeInMilliseconds = 500L, shouldTriggerMultipleTimes = false) { /* onDone */ }
// In Dynamic.update():
timer.update(deltaTimeInMilliseconds)
```
A repeating timer carries the overshoot into its next period (firing at most once per `update`), a zero/negative-duration one-shot fires on its first `update`, and negative deltas are ignored.

### `TriangleBatch` (`helpers/TriangleBatch.kt`)
Accumulates triangles, quads, lines and strokes from many actors into flat vertex/index arrays and rasterizes them with a single native `drawVertices` call, instead of one canvas operation per shape. A scene built from many small shapes is the case this exists for — per-shape canvas calls are what makes such a scene unusable on the web and expensive on Android.

**Every game reaches it through `Batched` actors** (see the Actor Traits), which need no batch code at all: the engine fills one reused batch per run of them. A plain `Visible` still draws through its own `DrawScope` exactly as before, so nothing changes for a game that doesn't opt in. Filling a batch by hand stays available for geometry a look cannot express, as in `demo-isometric-graphics`; `demo-performance` switches between plain and batched actors.

- Fill it during `draw`, then `flush(canvas)`; painter's order is emission order, so anything that has to go through another code path (a bitmap, a different paint) means flushing first.
- Buffers are reused across frames and steady-state filling does not allocate. Vertices are shared through an index array; `addVertex`/`addTexturedVertex` return indices for geometry whose shapes share corners.
- `texture` modulates the vertex colors by a texture sampled per vertex, tiled or clamped (`textureTileMode`), filtered, nearest-neighbor, or mipmapped (`textureFilterQuality`; not on Android, nor in software rendering); `TriangleBatchSupport.isTextureSampledPerVertex()` reports whether the device honors that at all (some Android drivers silently drop the coordinates — the probe is the only way to know, and it is cached per process).
- `shader` paints a batch in place of `texture`: any platform shader, a runtime shader included, so one batch can sample several images in painter's order. It gets the texture coordinates unchanged as its local coordinates on every platform (texels to an image shader) and is modulated by the vertex colors the same way. Its sampling is its own on the Skia targets, while on Android an image shader without a filter mode of its own is filtered by the paint. The draw paths keep one paint for it, repointed only when the shader changes and released by the next batch drawn without one, so swapping prebuilt shaders does not allocate and a dropped shader does not stay reachable. `TriangleBatchSupport.isRuntimeShaderSampledPerVertex()` reads a runtime shader probe back (Android's hardware pipeline; elsewhere the batch's own draw call into a CPU surface, which does not vouch for GPU backends) and, unlike the texture probe, answers false when it cannot ask, without remembering that answer.
- A batch holds at most `TriangleBatch.MAX_INDEXED_VERTICES` unique vertices between resets. An owner that keeps one persistent batch instead of flushing per frame must check `willOverflow` and roll over.
- `replace = true` composites source-replace instead of source-over, for a translucent group drawn into its own offscreen layer.

Platform draw paths live in `implementation/TriangleMesh.android.kt` and, shared by the Skia targets, `TriangleMesh.skiko.kt`; the web adds its fast path in `TriangleMesh.web.kt`: Android passes counts and draws straight from the batch's arrays; the Skia targets have no count parameter, so `TriangleMeshBuffers` trims into per-size bucket mirrors. **Web additionally routes through `WasmTriangleBridge`**, which stages the mesh in linear memory and copies it into Skia's heap in one call — Skiko's public path crosses the Wasm boundary once per scalar, which dominates the frame on any real batch. The bridge validates Skiko's expected exports and draw arity and falls back to the public path, so a Skiko upgrade degrades rather than breaks; it cannot detect a same-signature semantic change, so re-verify it (and confirm the fast path is still taken) whenever Skiko or Kotlin/Wasm is bumped. `engine/src/webMain/checkTriangleBridge.mjs` exercises the JavaScript it embeds without any dependencies; `engine/src/webMain/README.md` says when it is worth running and what it cannot catch.

The bridge is the only place in the engine that calls `drawVertices`, so it accelerates batched drawing and nothing else.

Alongside it: `ImageBitmap.markImmutable()` (mark every bitmap you draw into once it is finished, or Skia copies it on every draw), `ImageBitmap.meanArgb()`, `imageBitmapFromArgb` (an immutable bitmap from a procedurally generated ARGB `IntArray` in one call; written straight into Skia's memory on the web), `RenderWarmUp` (times the drawing until its cost stops falling, so a loading screen can wait for a smooth game, and then tells what a frame costs the CPU, `settledFrameWorkInMilliseconds`, for a game to pick its quality by), `BackgroundPass` (a heavy field computed off the frame thread from a snapshot of what it reads), and `WorkSlicer` (paces a long job by time; never cut work up with a bare `yield()`, since the web's dispatcher runs sixteen of them before the browser gets a turn).

`RetainedDrawing` (`helpers/RetainedDrawing.kt`) keeps what was drawn between `beginRecording` and `endRecording` and replays it into any canvas with `draw`: for a part of a scene too large to emit every frame that stays the same for many of them (flushing a `TriangleBatch` into the recording canvas keeps its geometry on the native side, so a replay copies nothing). Recording again replaces the content, and `clear` frees it at once rather than at the next garbage collection. It is a Skia picture on the Skia targets and a `Picture` on Android, behind the internal `PlatformDrawingRecording`.

## Plugins

Each plugin requires its Manager to be passed to `Kubriko.newInstance()`. Omitting the Manager means the plugin's Traits will not function.

| Plugin | Manager(s) | Traits | Artifact |
|---|---|---|---|
| `audio-playback` | `MusicManager` (streaming, looping, volume), `SoundManager` (low-latency SFX, simultaneous, a volume per play) | — | `plugin-audio-playback` |
| `collision` | `CollisionManager` | `Collidable` (defines `CollisionMask`), `CollisionDetector : Collidable` (receives `onCollisionDetected`) | `plugin-collision` |
| `gamepad-input` | `GamepadInputManager` | `GamepadInputAware` (`handleGamepadState`, `onGamepadButtonPressed`/`Released`, `onGamepadConnected`/`Disconnected`) | `plugin-gamepad-input` |
| `keyboard-input` | `KeyboardInputManager` | `KeyboardInputAware` (`onKeyPressed`, `onKeyReleased`, `handleActiveKeys`) | `plugin-keyboard-input` |
| `navigation` | `NavigationManager` | `NavigationObstacle : Collidable` (is in the way of others while it stands still) | `plugin-navigation` |
| `particles` | `ParticleManager(cacheSize)` | `ParticleEmitter<S>` (continuous or burst emission, pooled `ParticleState`) | `plugin-particles` |
| `persistence` | `PersistenceManager(fileName)` | — | `plugin-persistence` |
| `physics` | `PhysicsManager(initialGravity)` | `RigidBody` (mass, friction, forces/impulses), `JointWrapper` | `plugin-physics` |
| `pointer-input` | `PointerInputManager` | `PointerInputAware` (`onPointerPressed/Released` per `PointerButton`, `onPointerOffsetChanged`, zoom/drag) | `plugin-pointer-input` |
| `serialization` | `SerializationManager` (via `SerializableMetadata.newSerializationManagerInstance(...)`) | `Serializable<T>` (save/restore state as string) | `plugin-serialization` |
| `shaders` | `ShaderManager` | `Shader` (SKSL, layer-based), `ContentShader` (reads existing scene as input) | `plugin-shaders` |
| `sprites` | `SpriteManager` | — | `plugin-sprites` |

**Collision masks**: `PointCollisionMask`, `CircleCollisionMask`, `BoxCollisionMask` (rotatable), `EllipseCollisionMask` (an oval, as a 16-sided polygon), `PolygonCollisionMask`. A circle's `radius` and a box's or ellipse's `size` change in place without allocating, and a physics body's mass follows them.

**Navigation**: an actor keeps a `Navigator` (`navigationManager.newNavigator(radius)`) and goes straight to what its `update(position, destination, maximumStep, deltaTimeInMilliseconds)` returns on every frame, around the `NavigationObstacle`s; `hasArrived` tells it is there, or as near as it gets. A `NavigationGround` blocks what no mask shows. Built on the collision plugin's masks, without needing its Manager.

**Audio formats**: SFX → WAV (sample rate at most 48 kHz, for Android 10). Music → MP3 (max 320 kbps). Audio plays on every platform; on the web it starts with the page's first user gesture, which browsers require.

**Gamepads**: up to four controllers, reported through one layout on all four platforms. Face buttons are named by position (`SOUTH`/`EAST`/`WEST`/`NORTH`), sticks use the engine's Y-down convention. Desktop support comes from Jamepad (the libGDX SDL2 binding), the only third-party runtime dependency in `plugins/`.

**Shaders**: Written in SKSL. Built-in collection in `com.pandulapeter.kubriko.shaders.collection`: `BlurShader`, `ChromaticAberrationShader`, `RippleShader`, `VignetteShader`, `ComicShader`, `SmoothPixelationShader`. Shaders are Actors.

**Persistence**: Returns `MutableStateFlow`s that auto-persist on value change. Types: `boolean`, `int`, `float`, `string`, `enum` (stored by entry name), `generic(serializer, deserializer)`.

**Sprites**: `SpriteManager.get(resource)` returns null while loading (triggers load on first call). `AnimatedSprite` handles frame-based animation from sprite sheets. Preload with `spriteManager.preload(...)`. `SpriteManager.newInstance(imageLoader = …)` replaces the loading itself, for resources Compose can't reach (Kubriko Creator's embedded Scene editor). `SpriteManager.getMipChain(resource)` (or a `TextureMipChainCache` keyed by anything) hands out one shared `TextureMipChain` per texture, whose `forScale(scale)` picks a pre-halved level, so a sprite drawn smaller than its size neither shimmers nor samples more than it shows. `SpriteManager.loadAtlas(resources)` packs sprites that belong together onto shared pages in the background (`SpriteAtlas`, regions null until packed): `SpriteManager.getRegion(resource)` names a sprite's `SpriteRegion`, `SpriteLook.setRegion(region)` shows it, and `AnimatedSprite.fromAtlas` / `applyTo(look)` animate a packed sheet, so batched sprites of one page draw in one run.

**Physics**: Based on KPhysics/JPhysics. Bodies can be circular or polygonal. Supports joints, ray casting, and explosion forces.

## Tools

Not for production builds. Swapped in/out via `gradle.properties` flags (`isDebugMenuEnabled`, `isSceneEditorEnabled`).

- **`debug-menu`** (`tool-debug-menu`) — in-game overlay: log viewer, actor inspector, perf metrics. Wrap `KubrikoViewport` with `DebugMenu(kubriko, isEnabled) { ... }`. Toggle with `DebugMenu.toggleVisibility()`.
- **`debug-menu-api`** / **`debug-menu-noop`** — public API surface and blank noop; consumers depend on these, not on `debug-menu` directly.
- **`scene-editor`** (`tool-scene-editor`, Desktop only) — visual scene editor: property inspector, transform tools, serialization to/from JSON. Launch as standalone window with `SceneEditor.show(...)`, open its window from a Composable with `SceneEditor(...)`, or draw it into another app's layout with `SceneEditor.Content(...)`. Actors must implement `Editable` and use `@Exposed` annotation on setters to appear in the editor.
- **`scene-editor-api`** / **`scene-editor-noop`** — same -api/-noop split as debug-menu.
- **`logger`** (`tool-logger`) — `Logger.log(message, details, source, importance)`. Observable via `Logger.logs: StateFlow`. Already part of the engine's API; no separate dependency needed for basic logging.
- **`ui-components`** — Compose components for the Kubriko visual style, shared by tools and the Showcase app.
- **`creator-api`** (`tool-creator-api`) — `CreatorEntryPoint`, found through `ServiceLoader`: how an opted-in game hands Kubriko Creator its `SerializationManager`, the Managers its placeable Actors need, and the Kubriko instances it is running. Members are only ever added with default implementations.
- **`creator-session`** (`tool-creator-session`, Desktop only) — the session process Kubriko Creator starts from a project's own classpath through a Gradle init script, at the project's Kubriko version, to play the game through its own `main`, streaming `Logger` entries back over a localhost line protocol (`SessionProtocol`); since protocol 2, play sessions also take commands from Creator (press keys, capture the window, bring it to the front, since protocol 3, wait until Actors are drawn, and since protocol 4, play several key holds in one command and capture the window with where an Actor type's Actors are in it, and since protocol 5, read what every Actor is doing and what the game as a whole remembers, and draw the Actors' states above them, as the entry point's `describeActor` and `describeGame` tell them). The protocol only grows: each side skips what it doesn't know and uses what the lower of the two versions has. Projects never declare it.
- **`game-testing`** (`tool-game-testing`, Desktop only) — the game test kit (Common patterns → Testing a game), built on the input plugins' and `ViewportManager`'s headless hooks (`pressKey`, `pressPointer`, `connectVirtualGamepad`, `setHeadlessSize`).
- **`test-fixtures`** (unpublished) — JVM helpers for this repository's own unit tests; every module's `desktopTest` depends on it.

The `Editable` trait from `scene-editor-api` can be combined with `Serializable` for full scene save/load integration.

## Conventions

- **Public API stability**: Kubriko is a published library (`io.github.pandulapeter.kubriko` on Maven Central). The public API surface — public/protected signatures, types, defaults, and the observable behavior of public `StateFlow`s and functions — MUST NOT change for the sake of internal improvements. External consumers may depend on anything public (even members that look unused inside this repo, e.g. `ActorManager.visibleActorsWithinViewport`). Optimize under the hood only; if a change would alter the API or its observable behavior, stop and confirm first. Every published module's binary API is checked against the dumps committed in its `api/` folder (`checkKotlinAbi`, which `Tests` runs); `./gradlew updateKotlinAbi` rewrites them when it changes on purpose, and that diff is reviewed.
- **Shrinker rules ship with the artifact**: what consumers' R8 needs to keep the engine working lives in `engine/consumer-rules.pro`, published inside the Android artifact, so games need no rules of their own on Android. Desktop ProGuard reads no consumer rules, so each such rule is mirrored in `app/desktop/proguard-rules.pro`, the reference the README points desktop consumers to. Anything new that depends on runtime class identity or names (reflection, `::class` of an instance) needs a rule in both. A `-keep` without `allowoptimization` is what rules out class merging.
- **Convention plugins**: module build files apply `kubriko-library`, `kubriko-compose-library`, and/or `kubriko-public-artifact` (defined in `gradle/build-logic/`); Kubriko Creator's modules apply `kubriko-creator-module`. A published module sets its artifact via `artifactMetadata { artifactId = "..." }`. When adding a module, mirror an existing sibling's build file rather than re-deriving KMP/Compose setup.
- **Type-safe project accessors** are enabled — depend on modules with `projects.engine`, `projects.plugins.physics`, etc., not string paths.
- **`-api` / `-noop` split**: `scene-editor` and `debug-menu` each have an `-api` module (public surface) plus a `-noop` blank implementation, swapped in via the `gradle.properties` flags so tools are excluded from production builds. The `examples/test-*` modules follow the same pattern with `test-*-noop`.
- New modules must be registered in `settings.gradle.kts`.
- Kubriko Creator bundles this file's Core architecture, Plugins, and Common patterns sections as its AI's overview of Kubriko (`KubrikoApi`, which finds them by their headings and the ones that follow them), so keep those headings and the Tools and Performance ones (`KubrikoApiTest` checks them).
- Every source file starts with the MPL-2.0 license header (the project is licensed MPL-2.0; derivative engines/forks must stay open source); `check_license_headers.py` enforces it.
- Geometry uses custom value types (`SceneUnit`, `SceneOffset`, `SceneSize`, `Scale`, `AngleRadians`/`AngleDegrees`) rather than raw floats/Compose units — use them and their extension helpers in `helpers/extensions/`.
- **Comments and documentation**: see the `code-style` skill (`.claude/skills/code-style/SKILL.md`). In short: public API is fully documented with KDoc; implementation comments are used sparingly for genuinely non-obvious "why", and clear naming is preferred over narration. Do not leave comments that explain bugs already fixed.
- **User-facing strings**: every string shown on screen lives in a `composeResources/values/strings.xml` and is read via `stringResource(Res.string.…)` — never inline string literals in UI code. Use parameterized resources for strings built from dynamic parts. See the `code-style` skill for the full rule (keys, exemptions, and the `StringResource`-at-call-site pattern for enums/factory lambdas).

## Common patterns

**Typical Actor**:
```kotlin
class MyActor : Actor, Visible, Dynamic, Unique {
    override val body = BoxBody(
        initialPosition = SceneOffset.Zero,
        initialSize = SceneSize(100f.sceneUnit, 100f.sceneUnit),
    )
    override val layerIndex = 0
    private lateinit var stateManager: StateManager

    override fun onAdded(kubriko: Kubriko) {
        stateManager = kubriko.get()
    }
    override fun update(deltaTimeInMilliseconds: Int) { /* game logic */ }
    override fun DrawScope.draw() { drawRect(Color.Red, size = body.size.raw) }
}
```

**Typical batched Actor** (no `draw()`; the engine draws its look in a run with its neighbors):
```kotlin
class Coin(position: SceneOffset, texture: ImageBitmap) : Actor, Batched, Dynamic {
    override val body = BoxBody(initialPosition = position, initialSize = SceneSize(16f.sceneUnit, 16f.sceneUnit))
    override val look = SpriteLook(texture, filterQuality = FilterQuality.None)

    override fun update(deltaTimeInMilliseconds: Int) {
        body.rotation += (deltaTimeInMilliseconds * 0.002f).rad
    }
}
```

**Typical custom Manager**:
```kotlin
class MyManager : Manager() {
    private val actorManager by manager<ActorManager>()     // resolved at init
    private val myState by autoInitializingLazy { /* computed after init */ }

    override fun onInitialize(kubriko: Kubriko) { /* setup */ }
    override fun onUpdate(deltaTimeInMilliseconds: Int) { /* per-frame logic */ }
    override fun onDispose() { /* cleanup */ }
}
```

**Testing a game** (`tool-game-testing`, in desktop tests): `gameTest(…managers) { }` plays the game without a window, on time the test moves (`advanceFrames`, `advanceBy`, `advanceUntil { }`), with input from the test (`press`/`release`/`hold` for keys, `pressPointer` at a `SceneOffset`, `gamepad()`), Actors readable as soon as they are added (`actor<T>()`, `actors<T>()`), a 1920 × 1080 viewport, and a 10 s timeout; `measureAllocatedBytesPerFrame()` holds a game's frames to zero allocation.
```kotlin
@Test
fun thePlayerWalksRight() = gameTest(KeyboardInputManager.newInstance(), ScoreManager()) {
    val player = Player().also { add(it) }
    hold(Key.DirectionRight, milliseconds = 500)
    assertTrue(player.body.position.x.raw > 0f)
}
```

**Multiple Kubriko instances**: valid (e.g. a background layer and a game layer sharing some Managers). Each instance has its own Manager set. A Manager can be passed to several instances, with these rules: it is initialized by — and its `scope` and `manager<T>()` delegates belong to — the first instance that starts (for a Manager of one of the four built-in types, which every instance initializes in its constructor: the first instance created); it receives `onUpdate` on every tick of every instance it belongs to; it is disposed as soon as any of those instances is disposed, so dispose them together. Share only Managers that tolerate this — such as `MusicManager`, `SoundManager`, `SpriteManager`, or a custom Manager holding no per-instance state; never share an `ActorManager`, `PhysicsManager`, or other per-scene state.

## Performance

Performance is of paramount importance in this codebase. The engine runs every frame and must sustain smooth frame rates across all target platforms, including lower-end Android and Web (Wasm) targets.

Concrete rules:
- **Zero per-frame allocation in hot paths.** Code that executes every tick (inside `onUpdate`, `draw`, comparators, filters on actor lists) must not allocate heap objects. This rules out lambdas that capture, boxed primitives (e.g. `List<Int>` instead of `IntArray`, `List<Float>` instead of `FloatArray`), unnecessary `map`/`filter` chains that produce intermediate lists, and any approach that trades allocations for code simplicity.
- **Sort in place.** Prefer `sortWith` on existing `ArrayList`s over `sortedWith`/`sortedByDescending`, which always allocate a new list.
- **Prefer primitives.** Use `FloatArray`, `IntArray`, etc. wherever a sequence of primitive values is needed. Kotlin generic collections box primitives.
- **Per-frame scalar providers are primitive-returning `fun interface`s**, never Kotlin function types: a `() -> Float` is generic underneath and boxes its result on every call, while `fun interface FloatSource { fun value(): Float }` returns a raw `float`.
- **Snapshot keys correctly without boxing.** When a sort key must be captured once (e.g. to fix a `-0.0f` vs `+0.0f` comparator inconsistency), prefer a targeted fix (e.g. `+ 0f` inside the comparator) over a snapshot approach that allocates intermediate collections.

## Known platform limitations

- **Web (Wasm)**: iOS browsers have significant issues (performance, audio, frequent freezes). Chrome/Firefox desktop is near-JVM quality.
- **Desktop (JVM)**: no multi-touch support (Compose limitation).
- **Shaders**: SKSL only; behavior may differ across platforms if GPU support varies.
