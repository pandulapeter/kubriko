<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Audio Playback Plugin

The `audio-playback` plugin provides high-level managers for playing sound effects and background music in a Kubriko game. It abstracts away platform-specific audio APIs and provides a unified interface for loading and playing audio files.

## Features

- **SoundManager**: Optimized for low-latency playback of short sound effects (SFX). Supports preloading and simultaneous playback of multiple instances of the same sound.
- **MusicManager**: Optimized for streaming larger background music tracks. Supports looping, pausing, and volume control.
- **Platform Support**: Works on Android, Desktop (JVM), iOS, and the web, where audio starts with the page's first user gesture, as browsers require.

## Usage

### 1. Register the Manager

To use audio in your game, register the `SoundManager` and/or `MusicManager` with your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    SoundManager.newInstance(),
    MusicManager.newInstance(),
    // ... other managers
)
```

### 2. Add the Files

Put the files under `composeResources/files/`. `Res.getUri` takes the path from `composeResources`, so it starts with `files/`.

### 3. Play Sound Effects

Use the `SoundManager` for short, repetitive sounds like jumps or explosions:

```kotlin
val soundManager = kubriko.get<SoundManager>()

// Play a sound effect
soundManager.play(Res.getUri("files/sounds/jump.wav"))
```

### 4. Play Background Music

Use the `MusicManager` for larger background music tracks:

```kotlin
val musicManager = kubriko.get<MusicManager>()

// Play background music
musicManager.play(Res.getUri("files/music/theme.mp3"), shouldLoop = true)
```

Both managers ignore `play()` until `KubrikoViewport` has first shown the game (so also in `onInitialize`), and while the game isn't focused. Music is paused when the focus is lost, and isn't resumed by itself. To start it as soon as possible and resume it with the focus, preload it, and play it from a Manager's `onInitialize` like this:

```kotlin
musicManager.preload(musicUri)
combine(
    stateManager.isFocused,
    musicManager.getLoadingProgress(musicUri),
) { isFocused, progress -> isFocused && progress == 1f }
    .filter { it }
    .onEach { musicManager.play(uri = musicUri, shouldLoop = true) }
    .launchIn(scope)
```

### 5. Files That Fail to Load

`Res.getUri()` itself throws a `MissingResourceException` on Android and Desktop when there is no file at the path, such as one without the `files/` prefix. A URI that turns out to be missing or undecodable when it is loaded doesn't crash the game: the failure is logged (if the manager was created with `isLoggingEnabled = true`), the file counts as settled in `getLoadingProgress()` (so a loading screen gated on it still finishes), and playing it again retries the load.

On the web, every audio file is fetched, so its URI has to be same-origin or served with CORS headers; a cross-origin file without CORS fails to load. Compose Resources URIs (`Res.getUri(...)`) are same-origin.

## Technical Details

### Supported Formats
- **SFX**: Use WAV files with a sample rate of at most 48 kHz: Android 10 loads none above it. Android also plays only the first megabyte of a sound decoded to 16 bits (about 5.9 seconds of 44.1 kHz stereo, twice that in mono), so play longer ones with `MusicManager`.
- **Music**: MP3 files at a maximum of 320 kbps are recommended.

### Volume Control
`MusicManager` supports per-track volume control as well as a default volume setting.

### iOS audio session
Kubriko sets the `Ambient` audio session category (it mixes with other apps' audio and follows the silent switch) unless
the app has already set its own category before the first composition of `KubrikoViewport`, in which case that category
is kept. For example, to play game audio even with the silent switch on:
`AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryPlayback, error = null)`

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-audio-playback`
