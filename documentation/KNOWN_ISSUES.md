# Known issues
This page lists all the long-term, high-level issues that I'm aware of regarding Kubriko, and gives additional context on them. For smaller and more specific bugs see the [Issues page](https://github.com/pandulapeter/kubriko/issues).

## Web limitations
The [Kubriko Showcase web app](https://pandulapeter.com/kubriko/) has been used for testing.

### General performance and bugs
Despite Compose WASM support being in [Beta](https://kotlinlang.org/docs/wasm-overview.html), in general, I was pleasantly surprised by how stable the overall experience feels, especially on macOS and Windows.
- On desktop Chrome and Firefox the performance is almost comparable to JVM builds. I'm not aware of any issues on these browsers.
- Similarly, Chrome on Android works just fine, but the native Android app is more performant of course.
- Chrome on Android: there is a corner case bug of music playback sometimes getting stuck on configuration changes. This might be a WASM memory leak, I wasn't able to fix it on the Javascript/Kotlin level, but it happens rarely.
- Performance on macOS Safari is not as great as on Chrome and Firefox, and I sometimes encountered random freezes.
- iPad and iPhone browsers have significant issues. See the next section.

### Issues on iOS
[WASM garbage collection](https://webassembly.org/features/) support has only been recently introduced to WebKit and it shows. Kubriko web apps running on iPhones and iPads (both on Safari and Chrome) present some considerable problems. I don't have any control over these issues, but hopefully, with time, WASM support will get gradually optimized by Apple.
- Lower general performance compared to Android web browsers.
- Audio playback issues (sometimes the music or sound effects simply just don't start).
- Frequent app freezes that can last 10-20 seconds. Sudden jumps in the memory required by the app seems to trigger these problems, like loading screens.

### Gamepad support
The [Gamepad API](https://developer.mozilla.org/en-US/docs/Web/API/Gamepad_API) is more restricted than what the other platforms offer, so the [gamepad-input](https://github.com/pandulapeter/kubriko/tree/main/plugins/gamepad-input) plugin can do less on the web than elsewhere. These are browser-level decisions that no plugin can work around.
- Browsers hide gamepads from the page until one of their buttons has been pressed, as a fingerprinting countermeasure. A controller that is plugged in and switched on therefore doesn't exist as far as the game is concerned until the player uses it once, which is worth keeping in mind when writing a "press start" screen.
- Only controllers the browser can fit into its ["standard" mapping](https://w3c.github.io/gamepad/#remapping) are interpreted. Anything else reports its buttons and axes in an order that has no defined meaning, so the plugin ignores it rather than guessing.

## Android limitations
### Focused buttons take keys from the game
On Android, the [keyboard-input](https://github.com/pandulapeter/kubriko/tree/main/plugins/keyboard-input) plugin only hears the keys no focused Composable has a use for. If there are buttons around or on top of the `KubrikoViewport`, the first key pressed gives one of them the focus, after which the arrows move it, and Space and Enter press the button. Add `Modifier.focusProperties { canFocus = false }` to the buttons shown during gameplay to leave every key to the game.

## Desktop limitations
### Missing touchscreen and multi-touch support
Touchscreens on the JVM don't work on the Compose level ([CMP-1609](https://youtrack.jetbrains.com/issue/CMP-1609/Desktop.-Support-touch-screens-natively), [CMP-2209](https://youtrack.jetbrains.com/issue/CMP-2209/Desktop.-Unable-to-zoom-using-detectTransformGestures-in-Modifier.pointerInput-using-touch-screens)). The JetBrains Runtime turns a finger into mouse events: a tap becomes a click, and a drag becomes mouse wheel scrolling, which the [pointer-input](https://github.com/pandulapeter/kubriko/tree/main/plugins/pointer-input#touchscreens-on-desktop) plugin reports as zoom. Only one finger is passed on, so there is no multi-touch either. The plugin's README describes exactly what a game receives. I don't consider this such an important issue as on the web, as Windows / Linux systems with touch screens generally have other input methods as well.