<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Handover

Where the next session starts: what to do next and what hasn't been verified in the real app yet. Each session rewrites it before it ends.
The rules are in `../CLAUDE.md`, what is planned in the other files here. A session that finished an item notes here whether its
review (`README.md`) ran and what it fixed; one that stopped before the review says so under Next, so the next session starts with it.

## Status

- Ask before every push (`git log origin/main..HEAD` shows what would go).
- `library.version` is 0.9.1 (raised on 2026-11-16, after 0.9.0; 0.8.0 is the last this file knew on Maven Central, so check there
  which of 0.9.0's changes are released). 0.9.0 holds library changes Creator uses: `Logger.log` building
  its list once, the `SpriteManager.newInstance(imageLoader, …)` overload, and session protocol 4 (`PressKeySteps`, `CaptureActors`),
  which `press_keys` steps and `take_screenshot`'s `actorType` use. It also has `KeyboardInputManager.isKeyPressed` no
  longer boxing the `Key` (75aa099c6), which Move with keys calls every frame, a nearest-sampled sprite region no longer
  showing a column of the texture beside it (919d4b60c, `LookEmitter`), and `SoundManager.play(uri, volume)` (b8aac7c97,
  85dc81c4c: a volume per play, NaN silent), which a Creator game's `playSound` calls only on a Kubriko that has it
  (`AudioCodeGenerator.takesSoundVolume`), and `BoxCollisionMask.size` resizing a box in place with a physics body's mass
  following any mask's `shapeRevision` (b437b5956, c254ebb80), and `EllipseCollisionMask` (10a7eb60e, b9752253b), which round
  Actors that may not stay round collide as, which the size and scale Blocks need and Animate's scale uses
  where the Kubriko has it (`SizeCode.hasResizableBoxMasks`). Kubriko has to be on Maven Central before a Creator
  release relies on any of them.
- `README.md` → Roadmap is in dependency order as of 2026-11-09: every file depends only on the ones before it, so work goes
  file by file from `01`. What waits on something outside this repository is under its file's Waiting on others.

## Next

The roadmap was reordered on 2026-12-01, at the user's request, around one goal: Creator as the editor Tesselar's gameplay
is written in, close to how a person would say it (NPC movement, story progression, character interactions), and then the
only tool Tesselar's development needs, while staying a tool for any game (`README.md` → Roadmap). Four files are new and
nothing in them is started: `02-gameplay-in-words.md`, `03-story.md`, `05-kotlin-in-creator.md`, and
`07-tesselar-gameplay.md`; the Traits and templates moved to `13-traits-and-templates.md`. This replaces the same day's
earlier ask for a beginner's MVP as what decides the order.

Custom Blocks in `01-reuse-and-traits.md` are done up to what that file still lists under Custom Blocks (shared custom
Blocks' timers and Kotlin bodies, their own sidebar rows, a sprite parameter, placement, and "Turn into a Block"); next in
its order are custom Events. Everything below landed on 2026-12-01, each with its tests, goldens, and a format raise:

- How a custom Block reads (format 28): a sentence with its parameters as fields, a palette category (one of the palette's
  or the project's own, a tab of its own), and an icon (`set_custom_block_details`).
- Results (format 29): number, text, and toggle results ended by a Result Block, read by number and text values and a
  condition; every call shares one shape (`CallsCustomBlock`), which recursion checks, renames, and deletes go through.
- Local values on every Event (format 30, `set_local_value`).
- Actor type, sound, and music parameters (format 31), then Scene and key ones (format 32, parameters only, read by the go
  to Scene Block and the key held condition, which now take values).
- Kotlin bodies (format 33, `set_custom_block_kotlin_body`): an extension function in `blocks/<Type><Name>.kt` whose
  signature follows the custom Block and its type's renames, for types in no family.
- Shared custom Blocks (format 34): `.kubriko/blocks/<name>.json`, generated into every Actor type that calls one rather
  than as top-level functions on an interface (decided that day: the calling class already has the Managers and fields
  its Blocks need), edited through the "Shared custom Blocks" row of the Actor types group, and changed by every Event,
  Block, and custom Block command through the `project` stand-in type (`actors/CLAUDE.md`). The integration project calls
  them, and its real build passed.

Five medium reviews ran (the fourth over the shared custom Blocks' store and commands, the fifth over their UI, the
fourth's fixes, and the AI); every finding is fixed, each with a test.

Not verified in the real app yet (all covered by unit and offscreen tests, none by a person or a live agent):

- Custom Blocks in the real app: adding one from the Events list, renaming it and its parameters in the section above its
  Blocks, its sentence, category tabs, icon, result, local values, and Kotlin body, a shared one made from the sidebar's
  row and called from two Actor types, calling one from the Palette, and a played game running it, a result read as a
  value included (the integration test compiles every case and
  `GeneratedCodeGoldenTest` pins the code, but nothing plays one; `PlayingBlocksTest` could); and the AI making one
  through `add_event`, `set_custom_block_details`, and `callBlock`.

- Converting an Actor type to code in the real app: the header's button, the changed-by-hand notice's offer, the dialog's
  Commit first, and the project opened in IntelliJ afterwards; and the AI doing it through the two tools.
- The Paddle template from Creator's start screen, and its sounds heard (they are checked as WAV files, never played).

- The Scene editor's handles, grid, multi-select, nudging, duplicating, layers, Add an Actor, and hand-written values in the
  real app: dragging handles on a rotated and a scaled Actor, Alt flipping snapping mid-drag, a held arrow key's repeats,
  a hidden layer in a real game's Scene, a hand-written type placed from a real project's classes (and refused while they
  build), and the drag chip's sprite.

- Dragging a Block, and an if Block with its section, onto another Event's row in the real app (the drop and the
  rows' look are covered offscreen by `BlockTypeEditorBlockDropTest`).
- A game drawing a text in a font file on each platform, and the web showing the default face for a moment first; and
  adding a font by dropping it from Finder (covered by unit, command, and offscreen tests, and by the integration build).
- Making, opening, and showing a Composable in the real app, and a played game drawing it on top of the texts.
- The sprite editor in the real app: drawing with each tool and both mouse buttons, the selection with copy, cut, and
  paste, the Image menu, Save and the question on leaving (switching sprites, closing the project, and quitting), the frame
  strip's dragging, the onion skin, the preview, pinching on a trackpad, and a drawn sprite reaching the playing game; and
  the Assistant drawing a sprite with `create_sprite`, `draw_pixels`, and `edit_sprite_frames` (the alienshooter
  conversation that asked for a ship).
- The Frames dialog and the playing thumbnail in the real app (a sheet's frames changing in a played game is checked by
  `UpgradingAndPlayingTest`).
- Adding sprites, sounds, and music by dropping them from Finder onto the sidebar, through the file chooser, and by pasting
  a copied image or copied files; and the game playing one added that way (a Compose resource accessor appears only once the
  game builds, which Play does).
- A project created from an idea, through to the room's first questions, in the real app (an end-to-end scenario could cover
  it under Xvfb, but it needs a signed-in agent).
- Pasting an image from the system clipboard, and dropping one from Finder, onto a page.
- A real agent other than Claude Agent switched to its read-only mode, and one that edits without asking being marked
  (Codex's `read-only` sandbox once it has quota again, after Nov 21, 2026).
- Google Antigravity's tools turned off through Creator itself rather than a hand-written ACP client (the same `_meta`;
  the binary Creator downloaded is in the settings folder's `tools/agents`).
- Codex started as a `codex-work` alias's account signing in to that `CODEX_HOME` (running `codex-acp` fetched from npm wasn't
  allowed in this session; it is listed under Codex's profile in `ai-assistant.md`).
- No live run has tried the agents' standing job of keeping the project organized in folders (`McpToolServer.INSTRUCTIONS`).
- Find usages, quick open, and the Search panel are covered by offscreen UI tests of the whole workspace
  (`WorkspaceScreenTest`), but no person has used them in the real app yet.
- Searching conversations against a real agent: continuing a found conversation through `session/load` and scrolling to
  the message once its history arrives (`jumpIndexOf`) is tested with transcripts written by hand, not a replayed one.
- The number value field in the real app (switching kinds, typing a range, choosing a Property or an edge), and a played
  game drawing random numbers and placing an Actor at an edge (the integration test compiles every kind, but nothing runs
  one); an end-to-end scenario under Xvfb could add a Brick at the right edge and check by pixels where it lands.
- A played game showing a text only while its condition holds, in each font, and a Scene giving a Manager type values
  (the integration test compiles both, but nothing plays them); `PlayingBlocksTest` could add a Manager whose text shows
  while a toggle is on and a Scene setting it.
- A played game with color Properties (Set the color from one, Animate between two) and with an Actor type reference
  Property (a spawner adding the type it keeps); the integration test compiles every case.
- A played game with the size and scale Blocks: an Actor growing around its middle and its sprite's origin, a collision
  happening only once a box has grown into another, and Change the scale keeping a placed Actor's proportions; the
  integration test compiles every case, `SizeCodeTest` pins the code, but nothing plays them.
- A played game with the camera Blocks: following an Actor across a Scene change, a shake while paused and after a
  Kotlin Block moves the camera, a zoom kept across Scenes, and a Scene that fits the view restarting; the integration test
  compiles them, `CameraCodeTest` pins the generated code, but nothing plays them.
- The eval set has no request using `find_usages` or `search_project`, nor the new resource tools, `move_folder`,
  `set_sprite_sheet`, or the animation Blocks yet; record one (`EvalSetLiveTest` with `KUBRIKO_CREATOR_EVAL_RECORD=true`
  and `KUBRIKO_CREATOR_EVAL_REQUESTS` naming it) once a live run can be spent on it.

## Before a release

What only the user can check, needing something no agent has (a high refresh rate panel, a real Windows machine, a browser
sign-in, an OS keychain prompt, a vendor's quota). One line each; the user goes through it once a larger feature set is ready,
never item by item.

- Every frame the display shows (Project settings → Game) on a 120 Hz screen.
- The macOS title bar's controls following Creator's light and dark theme.
- Continuing a sign-in in the system's terminal: Terminal on macOS, PowerShell on a real Windows machine, and a Linux
  desktop's terminal emulator opening the script, and the panel carrying on once it signs in.
- The packaged game and its installers on macOS, Windows, and Linux: the version, vendor, and a name with an accent, and one in another script (Игра), reaching them.
- The web build in a browser (`wasmJsBrowserDevelopmentRun`): the page's title from `game.name`, a fixed aspect ratio, and web
  audio; and Play in the browser opening the system's browser on macOS, Windows, and Linux (`xdg-open`).
- Hearing a played game: music and sounds from Blocks, music pausing and resuming with the window's focus, a non-looping music
  played again, going between Scenes with the same and different music, sounds and music at a volume, and a sound or music
  Property's file playing.
- A game with Android and iOS turned on running on a phone or tablet of each (the integration test builds both apps but never
  launches them), and Play on a real Android phone and emulator: an emulator started from the menu, the console's logs, Stop,
  unplugging the phone mid-game, and a phone that hasn't allowed debugging yet; and Play on an iOS simulator with a real game:
  DeviceHub (or the Simulator app) showing it, Log Blocks in the console, starting from a Scene, and Stop, and one made in
  the New simulator dialog against a real Xcode (its tests replay `simctl`'s recorded lists, but never ran `create`); and a real phone
  connected through ADB appearing in the Android submenu, including one that hasn't allowed debugging yet.
- The Scene editor's middle-button pan and scroll pan with a real mouse wheel.
- A real Claude sign-in through the browser (with a scratch `CLAUDE_CONFIG_DIR`) and a real API key in the macOS keychain.
- The Linux (`secret-tool`) and Windows (Credential Locker) secret stores.
- On a real Windows machine: Claude Agent through `npx.cmd`, Stop ending `node` and `claude` too, renaming a Scene the running
  game holds open, and crash-safe writes over a file another program holds; and on any system, writes to a network drive.
- Connecting Claude Desktop, the Claude Code app, Cursor, Codex (out of quota until Nov 21, 2026), and fish aliases with a real
  fish; and a real non-Claude agent (Google Antigravity) starting.

## Working with the live app

- **Only headless.** The end-to-end checks and anything else that opens Creator's or a game's window never run on the user's Mac,
  where they would take the screen and the focus while the user works. Run them under Xvfb on Linux: publish to Maven Local as
  `:creator:run` does (`./gradlew :publishCreatorLibraries -Pcreator.localKubriko=true`), then `KUBRIKO_CREATOR_E2E=true
  KUBRIKO_CREATOR_VERSION=0.9.1-creator xvfb-run -a -s "-screen 0 1920x1080x24" ./gradlew :creator:test --tests "*endToEnd*" --rerun`,
  and look at `creator/build/end-to-end/<scenario>`; or dispatch `Tests`, whose `creator-end-to-end` job keeps the images as an
  artifact. On this Mac, a Linux container under Colima works: an `eclipse-temurin:21-jdk` image with `xvfb`, `libgl1`,
  `libfontconfig1`, and the X libraries, the repository copied into a volume (`docker cp`, never the host's build folders), a
  JetBrains Runtime 21 for linux-aarch64 unpacked and named in `org.gradle.java.installations.paths` (foojay has none for it),
  `-Pkotlin.internal.mpp.allowMultiplatformPublicationsOnUnsupportedHost=true` on the publish (Kotlin/Native has no
  linux-aarch64 host) with CI's three `publish…ToMavenLocal` tasks, and Playwright's Chromium in `KUBRIKO_CREATOR_CHROME` for
  the web step. Unit tests and offscreen snapshots (`uiTest`) open no window and run anywhere.
- Never recompile `:creator` while the user has `:creator:run` up.
- The integration test, which builds but opens no window: `KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=0.9.1-creator
  ./gradlew :creator:template:test --tests "*ProjectTemplateIntegrationTest*" --rerun` (after `./gradlew :publishCreatorLibraries
  -Pcreator.localKubriko=true`, until 0.9.1 is on Maven Central; `everyTargetBuilds` also needs the Android SDK and Xcode).
