<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# plugin-audio-playback

Streaming music and pooled SFX. Reliably works on Android and Desktop; iOS and Web have limitations.

## Key Files

- `src/commonMain/.../MusicManager.kt` / `MusicManagerImpl.kt` — streaming audio with volume/loop control
- `src/commonMain/.../SoundManager.kt` / `SoundManagerImpl.kt` — low-latency SFX with pooling
- `src/commonMain/.../implementation/MusicPlayer.kt` — interface and its `expect` factory, one `actual` per platform
- `src/commonMain/.../implementation/SoundPlayer.kt` — interface and its `expect` factory, one `actual` per platform
- `src/commonMain/.../implementation/AudioCache.kt` — loaded values of both managers, with one in-flight load per URI shared by `preload()` and `play()`

## Critical: Players Are Created in `Composable()`, Not `onInitialize()`

`MusicPlayer`/`SoundPlayer` instances are created inside `Manager.Composable()`, meaning **audio is unavailable until the first composition of `KubrikoViewport`**. Call `preload()` early to hide loading latency: it queues a load that starts once the player exists. `play()` before the first composition is ignored, but logged.

## Critical: A Disposed Track or Sound Ignores Every Call

Calls arrive from the game's thread and from coroutines, so any of them can meet a track that was just unloaded. Each platform's track or sound (`AndroidMusicPlayer`, `DesktopMusicPlayer`, `IosMusicPlayer`, `WebMusicPlayer`, `CachedSound`, `IosCachedSound`) knows that it is disposed, under its own lock where there are threads.

- Everything but loading and starting runs on the caller's thread: a coroutine of the manager's scope would be cancelled by a `dispose()` right after `unload()`, and a `stop()` that hasn't run yet would swallow the `play()` after it. What is slow about a disposal (`MediaPlayer.release()`, closing `Clip`s) goes to `GlobalScope`, never the manager's scope
- A platform `preload` whose result holds something to release goes through `withContextOrRelease`, since `withContext` drops the result of a cancelled load

## Platform Backends

| Platform | Music | SFX | Notes |
|---|---|---|---|
| Android | `MediaPlayer`, released after a playback error: the track then stays silent until it is unloaded | `SoundPool` | `musicPauseDelayOnFocusLoss = 0` |
| Desktop | JLayer (MP3 via `libs.jlayer`), `javax.sound.sampled` | `Clip` pool | Entire file buffered into `ByteArray` at load; volume applied by scaling `SampleBuffer` samples per frame |
| iOS | `AVAudioPlayer` + `AVAudioSessionCategoryAmbient` (only while the session is still at the system default `SoloAmbient`; a host-configured category is kept) | `AVAudioPlayer` clones | An alarm or a call interrupts the session, which pauses the players without the app losing the focus: `InterruptibleMusicPlayer` starts the tracks again that it cut off, unless the game paused them or lost the focus meanwhile, which is why `MusicManagerImpl` hands both to tracks that don't play too |
| Web | Web Audio API / `AudioContext` | `HTMLAudioElement` pool sharing one object URL; the file is fetched once at preload (a failed fetch is a failed load), so sound URIs must be same-origin or CORS-enabled, like music URIs | `musicPauseDelayOnFocusLoss = 100 ms`; music started before the first user gesture (autoplay policy) is resumed on the first gesture, and music that iOS Safari interrupted (a call, Siri) and left suspended at once (`statechange`), or as the page comes back into view or on the next gesture if that is refused, for which `WebAudioUnlocker` keeps every playing context; a mono source feeds both gains; Chrome Android bug: `dispose()` may not stop music — a 250 ms deferred second `dispose()` is used as workaround |

## MusicManager Internals

- `AudioCache` keeps every URI in one atomically updated map (loading or loaded); `preload()` and `play()` share its single load per URI, a load that finishes after `unload()`/`unloadAll()`/`detach()` is disposed instead of stored, and every player is disposed exactly once
- A platform `preload` returns `null` on failure and never throws (except `CancellationException`); `AudioCache` records a failed URI as settled (non-null in its `entries`, so `getLoadingProgress` still reaches 1), logs it at `HIGH`, and retries it on the next `preload()`/`play()` while it keeps counting as settled
- `play()` checks the focus only once the track is loaded, and is silently dropped if the game is unfocused then
- `lastCommands` holds what was last asked of each URI. A `play()` only starts while it is still the last command, and checks again after starting, to carry out a `pause()`, `stop()`, or focus loss that found nothing playing yet; `startMutex` keeps two starts from overlapping
- `pause()`, `stop()`, and `unload()` thereby also call off a `play()` still waiting for its load; losing focus doesn't, so music asked for during a short focus change still starts
- `stop()` rewinds a loaded track whether it is playing, paused or was never started; `play(shouldRestart = true)` rewinds a paused track too
- On focus loss, music is paused via `debounce(musicPauseDelayOnFocusLoss)`. Focus regain does **not** auto-resume — the game must call `play()` again
- `setVolume(uri, volume)` stores per-URI volume; applied at once to a loaded track, and just before each start; the player gets it through `playableVolume` (clamped to 0 to 1, NaN as 0), since Android ignores any other and keeps the volume before
- `unloadAll()` disposes every loaded player (stopping any that play) and clears the cache, without disposing the manager; `play()` after it triggers a fresh load

## SoundManager Internals

- `maximumSimultaneousStreamsOfTheSameSound` (default 5): per-sound limit on every platform — a ring of the last N stream ids per sample on Android (the `SoundPool` itself allows 32 streams in total), pre-created `Clip` count on Desktop, `AVAudioPlayer`/`HTMLAudioElement` clone count on iOS/Web
- Android: `SoundPool` reports no end of stream, so the N+1th play of a sound cuts off its oldest stream, as iOS does (Desktop and Web drop the new one instead)
- Desktop clips return to pool via `LineEvent.Type.STOP`. If all clips are busy, the sound is **silently dropped** (no queuing)
- Desktop: a clip whose audio device went away (a restarted sound server, an unplugged card) never stops, and keeps its thread spinning. While a sound plays, `CachedSound` looks at its clips every 2 s, and replaces the ones whose frame position stood still between two looks after their sound should have been over, along with the idle ones; neither sign is enough alone, as a healthy clip stands still too while the computer sleeps or the sound server stalls. A sound without a single frame gets no clips, since one would never stop. Lines are opened, read, and closed off the caller's thread, since each may wait for the device
- Desktop: a sound none of whose clips opens (a format the mixer rejects, exhausted mixer lines) is a failed load, logged and retried; on a system with no Clip line at all (no audio device) it stays loaded and its plays are dropped until one is there
- `play()` checks `stateManager.isFocused.value` — suppressed when unfocused
- `play(uri, volume)` sets each play's volume (0 to 1, clamped) on the stream or player it takes: `SoundPool.play`'s volumes on Android, a pooled `Clip`'s master gain on Desktop (set before every start, since a clip keeps the gain of its last play; `gainInDecibelsOf` maps the amplitude factor into the control's range, its minimum for silence, and a mixer without the control plays as recorded), `AVAudioPlayer.volume` on iOS, and the element's `volume` on Web. There is no loop control in SFX; use `MusicManager` for that

## Neither Manager Overrides `onUpdate`

All logic is coroutine- or callback-driven. Zero per-frame cost.

## Gotchas

- Audio formats: SFX → WAV (sample rate at most 48 kHz, for Android 10; `check_wav_files.py` holds the repository's own to it); Music → MP3 (max 320 kbps)
- Desktop: each music playback job builds its own `Decoder + MusicOutput + Bitstream` chain and closes it when it ends, so a cancelled job never touches the one that replaced it. `MusicOutput` writes to the `SourceDataLine` itself: a write that takes less than it was given is the only sign of a lost device, and JLayer's own device ignores it, which leaves a looped track decoding at full speed. From then on `SilentPlayback` paces the decoding by the frames' own length and has another line tried at most a second after the last try failed, on a coroutine of its own (only the start of a track waits for its device, 5 s at most), so a track without a device, looped or not, is where it would have been, ends when it would have, and is heard from there once a device is back. It must not wait at its position instead: a game waiting for a track to end would wait forever. The end of a track is waited for 5 s at most, since one whose device is lost then may never tell. What keeps a track from being heard is logged through `onProblem`, once per loss
- Web: iOS Safari has significant audio issues (see root CLAUDE.md)
