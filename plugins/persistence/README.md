<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Persistence Plugin

The `persistence` plugin provides a simple way to persist game data across sessions. It uses a key-value store and exposes data through `MutableStateFlow`s that automatically save their values whenever they are updated.

## Features

- **Automatic Synchronization**: Changes to the provided `MutableStateFlow`s are automatically persisted to local storage.
- **Type Safety**: Supports `Boolean`, `Int`, `Float`, `String`, enums, and custom generic types.
- **Platform Agnostic**: Works across all supported Kubriko platforms.

## Usage

### 1. Register the Manager

Add the `PersistenceManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    PersistenceManager.newInstance(fileName = "com.example.mygame"),
    // ... other managers
)
```

Pick a `fileName` that is unique to your game, such as a reverse-domain name: on desktop and the web the storage is shared with every other program of the same user or every page of the same origin, so two games using the same name (including the default `"kubrikoPreferences"`) overwrite each other's values. The name must not contain `/`, should be at most 80 characters long, and should not change between releases, as changing it loses the previously saved values.

On iOS and the web, values saved by versions before 0.10.1 are read once and stored under new names from then on, so a game that goes back to an older version finds its save as it was at the update.

### 2. Access Persisted Values

You can retrieve a `MutableStateFlow` for a specific key. If the key doesn't exist, the `defaultValue` will be used and eventually persisted when the value changes.

```kotlin
val persistenceManager = kubriko.get<PersistenceManager>()

// Get or create a persisted integer (e.g., high score)
val highScoreFlow = persistenceManager.int(key = "high_score", defaultValue = 0)

// Update the value (this will automatically save it to disk)
highScoreFlow.value = 1000

// Collect the value like any other Flow
scope.launch {
    highScoreFlow.collect { score ->
        println("Current high score: $score")
    }
}
```

The storage is opened when `KubrikoViewport` first shows the game, and read in the background. Until then a flow holds its
`defaultValue`, and a value set before the storage is opened is lost, so collect the flow rather than reading it once at startup.

### 3. Enums

An enum is stored by the name of its entry; a stored name that no longer matches any entry reads as the default:

```kotlin
val difficultyFlow = persistenceManager.enum("difficulty", Difficulty.NORMAL)
```

### 4. Custom Types

For types not supported out of the box, use the `generic` function by providing a serializer and deserializer:

```kotlin
val userProfileFlow = persistenceManager.generic(
    key = "user_profile",
    defaultValue = UserProfile(name = "Player 1"),
    serializer = { Json.encodeToString(it) },
    deserializer = { Json.decodeFromString<UserProfile>(it) }
)
```

The deserializer only ever sees previously stored values; when nothing is stored, or when it throws, the flow falls back to `defaultValue`.

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-persistence`
