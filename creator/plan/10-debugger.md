<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Debugger

Seeing inside the running game, for the user and the AI alike, and retiring the debug menu once that covers it. The session
(`tools/creator-session`) grows commands for it; each is offered only to sessions that report the capability, so projects on an
older Kubriko keep working (`SessionProtocol`'s rules).

## Game time

- **Pause, step, and slow down** the running game through the session protocol, on a published engine addition to
  `TickSource`: a time scale applied to every tick's delta and a single step while stopped. It is justified as a game feature
  (slow motion), not editor convenience (`../CLAUDE.md` → Principle 4), and as a public engine API addition it is confirmed
  with the owner before it is built.
  - Pausing stops the instances' tick sources rather than `StateManager.updateIsRunning(false)`, which a game's own pause
    screen would show for.
  - A game of several instances (`CreatorEntryPoint.getRunningInstances`) is scaled and stepped through the instances whose
    source isn't `TickSource.manual()`: Tesselar's logic instance is ticked with its render instance's delta, so scaling both
    would square the scale.
  - A Property edited while paused is applied on the game's tick thread.
  - Tested with the session's unit tests over a manual-tick instance and over two instances driven as Tesselar's are.
- **A game tool for it**, so the agent can watch an effect that is over in half a second: slow the game or pause it, step it a frame
  at a time, and take screenshots, without changing the project. Today the agent changes Blocks to slow an effect down and changes
  them back, which leaves the game wrong if the turn stops in between.
- Buttons for the same next to Play.

## The debug agent

- In `tools/creator-session`, answering the session protocol: the Actor tree, live Property values (through `@Exposed`), and
  `MetadataManager`'s metrics, and editing a Property while paused. It reads the running `Kubriko` instances from `CreatorEntryPoint`.
- **Panels in Creator:** Actors, Inspector, and a frame-time graph, next to Play; the console already shows the logs. The
  Inspector shows an Actor's state and the rule that decided it this frame.
- **For the AI:** a game tool reading Actors' positions and states from the running game, through the session's `ReadActors`
  (`02-gameplay-in-words.md` → The state while playing), used in place of screenshots and logs where
  those say enough, which the system prompt and `take_screenshot`'s description say.

## Other targets

Android through `adb reverse`, iOS simulators, which reach Creator's localhost port directly, and the web through a WebSocket
variant of the protocol, for the games Play starts there, which then get the game tools and the console the desktop has. The
session, desktop-only today, gains Android, iOS, and web source sets for it, so the debug menu's in-game view is covered on every
platform it reached before it is retired. Tested with the session's unit tests per target and recorded outputs of `adb` and
`simctl`.

## IntelliJ users

A debug run configuration that puts `tool-creator-session` on a game's desktop classpath, written as a `.run` file
(`05-project-upkeep.md` → From IntelliJ), and Creator attaching to a session port the game prints at start.

## Retiring the debug menu

1. Ship `tools/debug-overlay` (FPS, frame time, Actor count, and recent logs) beside the debug agent.
2. Deprecate `tool-debug-menu`, `-api`, and `-noop` for one release, pointing to both replacements; move the Showcase to the overlay
   first.
3. Remove them in a later release.

## Order

Game time first, then the debug agent with its panels and AI tool, the other targets, IntelliJ users, and the debug menu last.
