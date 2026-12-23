<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# app/desktop — Desktop JVM entry point

Compose Desktop (JVM) app launched via `fun main()` in `KubrikoShowcaseApp.kt`.

## Entry point and window setup

`application { ... }` block creates the Compose Desktop application. Initial window size is 860×660dp; minimum size is enforced via AWT `window.minimumSize = Dimension(400, 400)`, set in the window's `init` (`KubrikoShowcaseWindow.kt`), so once per window before it is shown, including the window the Windows fullscreen toggle recreates.

`windowState` is stored in a public top-level engine property (`com.pandulapeter.kubriko.implementation.windowState`), which `plugin-pointer-input` reads to move the cursor.

## Fullscreen handling

The window is `KubrikoShowcaseWindow` (`KubrikoShowcaseWindow.kt`); the fullscreen mode and the geometry it saves live in `DesktopFullscreenState`, remembered in `main()` so it survives the window being recreated. Fullscreen is platform-specific on Desktop:

- **Windows**: The `Window` Composable is recreated via `key(fullscreenState.isInFullscreenMode)` when toggling, because Windows requires `undecorated = true` + `resizable = false` for true fullscreen. `WindowPlacement.Fullscreen` alone is not sufficient on Windows.
- **macOS / Linux**: The window is never recreated; `windowState.placement = WindowPlacement.Fullscreen` is used directly, and `undecorated`/`resizable` remain unchanged.

When entering fullscreen, the previous `WindowPlacement`, `windowState.size`, `windowState.position`, window location, and AWT `window.bounds` are saved to restore them accurately on exit. On Windows the position is restored through `windowState.position`, because the window is recreated and reads it from there. On macOS / Linux the same window survives the toggle, so its location and `window.bounds` are restored directly; a 100ms `delay` is needed before restoring `window.bounds` on exit (race condition with the Compose window re-render).

A `WindowStateListener` syncs `isInFullscreenMode` with the window's placement (`DesktopFullscreenState.onWindowStateChanged`). On macOS / Linux it follows the OS both ways, so the green button or Escape on macOS updates the in-app control; a fullscreen the OS entered saves no geometry, and leaving it from the app only returns the placement to `Floating`, letting the OS restore the frame it remembers. While the window animates towards a placement `toggle()` requested, stale reports of the opposite state are ignored. On Windows, where only `toggle()` can enter fullscreen, only leaving is followed.

## Title bar

On macOS and Windows the window's content is laid out under the system title bar, keeping only the window buttons, so the Showcase's own surface is the title bar (`ExtendedTitleBar.kt`). The window is a `SwingWindow` so this can be set in `init`, before it is shown, since the JDK does not lay out the content again afterwards. Both use the JetBrains Runtime's custom title bar (`JBR.getWindowDecorations()` from `jbr-api`), which behaves like a title bar — dragging, and a double click that does what the system is set to do with one (zoom, fill, minimize or nothing on macOS) — only where nothing listens to the mouse. Compose's canvas listens everywhere, so a toolkit-wide AWT listener marks every mouse event over the strip as the title bar's (`forceHitTest(false)`), except in full screen, where there is no strip. macOS's transparent title bar client properties would lay the content out the same way, but let the double click through to the content, where it does nothing. The listener is removed when the window leaves the composition, since the Windows fullscreen toggle recreates the window. Linux keeps the window manager's title bar, as does a runtime other than the JetBrains Runtime, and the undecorated Windows fullscreen window has none.

The strip (28dp on macOS, 32dp on Windows) reaches the shared UI as a top system bar inset (`TitleBarInsets`, which overrides Compose Desktop's internal `LocalPlatformWindowInsets`), so `WindowInsets.safeDrawing` keeps content clear of it, as it does for a phone's status bar. A window in `WindowPlacement.Fullscreen` gets no inset. `TitleBarAppearance` draws the buttons for the current system theme (`apple.awt.windowAppearance`, `controls.dark`), polled the same way `KubrikoTheme` polls it. Both properties exist only in the JetBrains Runtime.

What a fast resize uncovers before the next frame fills it is kept on the theme's surface color, reported by `KubrikoShowcase`'s `onBackgroundColorChanged` (`setUndrawnAreaColor`): the window's own background and that of the heavyweight surface the content is rendered into, which does not follow the window's, and on Windows that of every component of the window, since Swing repaints the uncovered edge with the opaque panels between the two, in the look and feel's panel gray.

## Touchscreens

A finger on a Windows or Linux touchscreen reaches Compose as a touch through `TouchScreen.kt`, ported from Campfire, whose `app/desktop/CLAUDE.md` describes it in full. The JetBrains Runtime hands a finger on as mouse wheel events of three scroll types of its own (`sun.awt.event.TouchEvent`: 2 down, 3 for each move past a 10 px radius, 4 up), then a mouse click for a finger that never left the radius, so Compose read a drag as wheel notches. An `EventQueue` takes those events first and sends the window's `ComposeScene` a `PointerType.Touch` press, moves, and release at the finger's position, dropping the click that follows a tap. The menu's lists then drag and fling as on a phone.

The scene is found once, on the first touch, by type among the window's Compose objects through reflection, and is only trusted when its size is the content pane's in pixels; otherwise the app prints that touchscreen input is left to Compose and behaves as it would without this. One queue serves every window and is never popped, because `EventQueue.pop` removes the topmost queue whoever pushed it, and the Windows fullscreen toggle recreates the window. Only the primary finger is passed on by the runtime, so there is no multitouch, and `plugin-pointer-input` still only handles pointer id 0 on desktop, so the games do not react to these touches. Check it after every Compose update: on a Mac, posting `MouseWheelEvent`s of those scroll types from a temporary in-app driver exercises the whole path.

## Scene Editors

The desktop app registers scene editors for examples that support them. These launch as separate windows (handled by the scene-editor tool) and write scenes directly into source directories:
- `AnnoyedPenguinsGameSceneEditor` → `examples/game-annoyed-penguins/.../files/scenes`
- `BlockysJourneyGameSceneEditor` → `examples/game-blockys-journey/.../files/scenes`
- `PerformanceDemoSceneEditor` → `examples/demo-performance/.../files/scenes`
- `PhysicsDemoSceneEditor` → `examples/demo-physics/.../files/scenes`

Each editor window takes its example's `SceneEditorConnection` from `ShowcaseSceneEditorConnections` (`app/shared`), the same instance the Showcase's session hands to that example's state holder: the in-game button and the window's close button both go through it, and it lives as long as the process, so an open window survives the user leaving the example.

Scene editors are only compiled when `showcase.isSceneEditorEnabled = true` in `gradle.properties`; otherwise the `-noop` implementation is linked.

## Build configuration

- macOS: `.dmg` distribution; requires code signing identity `"PETER PANDULA"` and notarization env vars (`NOTARIZATION_APPLE_ID`, `NOTARIZATION_PASSWORD`, `NOTARIZATION_TEAM_ID`).
- Windows: `.exe` distribution; icon from `icon.ico`.
- Linux: `.deb` distribution; icon from `icon.png`.
- ProGuard (minification + obfuscation) is enabled for release builds. The Compose plugin's bundled default rules cover Skiko/coroutines/serialization; `proguard-rules.pro` adds what they miss (the engine's keeps on `Manager` and `Actor` classes, which Android gets from its consumer rules; JLayer reflection; enums; attributes) and has to stay wired in through `configurationFiles` — without it JLayer's `ServiceLoader`-resolved audio device factory gets shrunk away and music playback dies while sounds keep working. `javaHome` points the toolchain at the JetBrains Runtime 21, which the title bar needs (see above) and which `run` and every package use. ProGuard needs the `jmods` to resolve `java.**` references. The `jbrsdk` build that Gradle provisions has them, but Android Studio's bundled JBR doesn't, so never point `javaHome` at that. `proguard-rules.pro` keeps `com.jetbrains.**` by name, since the runtime binds the `jbr-api` interfaces by name. No obfuscation mapping file is written, so release crash reports cannot be de-obfuscated.
- Packaging tasks (`createReleaseDistributable` etc.) need `JAVA_HOME` to point at a full JDK with `jpackage`; the Android Studio JBR lacks it.
- Steam releases come from `.github/workflows/showcase-publish-desktop.yml`, which uploads the bare `createReleaseDistributable` output of all three platforms rather than the installers. The launch options in Steamworks point into that layout (`Kubriko Showcase.exe`, `Kubriko Showcase.app`, `bin/Kubriko Showcase`), so changing `packageName` breaks them. The macOS build is arm64 only, as that is what the runner and `compose.desktop.currentOs` produce.
- That macOS build is signed with the Developer ID Application certificate of the key in the `DEVELOPER_ID_SIGNING_KEY` secret, which holds the key alone, as unencrypted PEM text, and is kept apart from the App Store signing key (`APPLE_SIGNING_KEY`, see `app/ios`): `.github/scripts/app_store_signing.py` finds the certificate through the App Store Connect API by its public key and creates a new one for the same key when the newest has less than 180 days left. Apple may keep creating a Developer ID certificate to the Account Holder, in which case the run warns with the steps to upload a certificate request made from the same key by hand, and the secret stays as it is. **The certificate is never revoked**: that stops every copy already shipped from launching. Expiring only stops new builds, as notarized copies keep launching.
- `System.setProperty("apple.awt.application.name", "Kubriko Showcase")` sets the macOS menu bar app name.
