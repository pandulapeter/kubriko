<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-persistence

Key-value store with per-platform backends. Values are exposed as `MutableStateFlow`s that auto-persist on change.

## Key Files

- `src/commonMain/.../PersistenceManagerImpl.kt` — implementation; initialization deferred to `Composable()`
- `src/commonMain/.../implementation/PersistedPropertyWrapper.kt` — typed wrappers owning `MutableStateFlow`
- `src/commonMain/.../implementation/KeyValuePersistenceManager.kt` — interface and its `expect` factory, one `actual` per platform

## Critical: Storage Not Available Until First Composition

`createKeyValuePersistenceManager` is `@Composable` and called from `PersistenceManager.Composable()`. **Values are at `defaultValue` until after `KubrikoViewport` first composes.** Observe the flow; do not read `.value` eagerly at startup.

## Flow Creation and Caching

Call `persistenceManager.boolean(key, default)` (or `int`, `float`, `string`, `enum`, `generic`) during `Manager.onInitialize` — not inside hot paths. Each `key` maps to exactly one `PersistedPropertyWrapper` in `wrappers`, a persistent map swapped atomically, since values are registered, loaded, and saved on different threads. A wrapper is loaded once per storage, by whichever of `connect()` and its own registration claims it (`claimFor`); a change made while the stored value is being read wins over it. Calling the same key+type twice returns the same `MutableStateFlow` instance.

## Auto-Persist Mechanism

Every `MutableStateFlow.value` change triggers a coroutine write on `Dispatchers.Default` via `flow.onEach { save(...) }.launchIn(scope + dispatcher)`. `kubriko.dispose()` cancels that, so `onDispose` saves what has changed since the last save itself, on the calling thread, and never a value that wasn't loaded yet, whose default would overwrite the stored one. It runs in registration order, so a value another Manager sets in its own `onDispose` is only saved if that Manager was registered before the `PersistenceManager`. `save` writes again until the value it wrote is still the current one, so saves running side by side leave the latest value whatever order they end in. **There is no debounce.** For high-frequency values (score, position), keep a local variable and push to the flow only on meaningful events (level end, pause).

## Storage Backends

| Platform | Backend | Key scoping |
|---|---|---|
| Android | `SharedPreferences` (MODE_PRIVATE) | `fileName` = prefs file name; bare key names safe |
| Desktop | `java.util.prefs.Preferences.userRoot().node(fileName)` | bare key names safe within the node; the node is shared by every JVM program of the user |
| iOS | `NSUserDefaults.standardUserDefaults` | one storage for every file; names from `SharedStorageNames.kt` |
| Web | `localStorage` | the same names; shared by every page of the same origin |

On desktop and the web, `fileName` is the whole namespace outside the app, so it has to be unique per game (a reverse-domain name); two games keeping the default `"kubrikoPreferences"` overwrite each other's values. Changing `fileName` silently loses all previously saved data on every platform (Android selects another `SharedPreferences` file, desktop another node, iOS and the web another key prefix).

iOS and the web name an entry `kubriko/<length of fileName>/<fileName>/<key>`, so no two files share one, whatever characters the names hold. While that entry is missing, the `${fileName}_$key` of versions before 0.10.1 is read, and for iOS strings (and so `generic` values) the bare key of the oldest ones; the save that follows every load then stores the value under the current name. So this matters only the first time a key is loaded after the update:

- An older name can be another file's ("game" + "level_score" is also "game_level" + "score") or, if bare, the host app's. They can't be told apart: both files import whichever wrote last, as they always read it, and are apart from then on.
- Older entries stay, since they may be another file's: a game going back to an older version finds its save as it was at the update. On the web they cost quota, so a write that doesn't fit removes the older entries of its own value and of the file's values that have a current one, one by one until it fits, and puts them back if it never does. Those only this file can own (one underscore in the name) go first; if one that another file shares has to go too, a value that file hasn't loaded since the update is lost, as there is no room for both.

## `generic` Type

```kotlin
persistenceManager.generic("key", defaultValue, serializer = { it.toJson() }, deserializer = { it.fromJson() })
```

Stored as a `String`. The deserializer is only called with a previously stored string: nothing stored yields `defaultValue` without calling it, and a deserializer that returns null or throws also falls back to `defaultValue`. Every load and save is non-throwing — failures are logged (when logging is enabled) and a failed save leaves storage as it was, while the next change is attempted again. Prefer `kotlinx.serialization` JSON. The `enum` extension is `generic` storing the entry's `name`, falling back to the default for a name no entry has.

## Typical Usage

```kotlin
class PrefsManager(private val persistenceManager: PersistenceManager) : Manager() {
    private lateinit var _soundEnabled: MutableStateFlow<Boolean>
    val soundEnabled get() = _soundEnabled.asStateFlow()

    override fun onInitialize(kubriko: Kubriko) {
        _soundEnabled = persistenceManager.boolean("soundEnabled", true)
    }
    fun toggleSound() { _soundEnabled.update { !it } }
}
```

## Gotchas

- `fileName` must not contain `/` (Android's `getSharedPreferences` throws, `java.util.prefs` makes nested nodes of it, or throws if one is at the end or doubled) and should be at most 80 characters: with a longer one desktop persists nothing, and only the log tells
- Multiple `Kubriko` instances sharing one `PersistenceManager` share the same key namespace — use distinct key prefixes per game area
- Desktop's `java.util.prefs` rejects keys over 80 characters and values over 8192 characters, and the browser's `localStorage` has a quota — such values are silently not persisted (the in-memory flow still holds them)
- Do not call `persistenceManager.boolean(...)` inside `onUpdate` — each call allocates a wrapper if the key is new
