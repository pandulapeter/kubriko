<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/game

The AI's tools for playing the game.

- `play` and `start_game` take the desktop when no `target` is given, not the user's choice, so the same call always
  plays in the same place. An `entryPoint` names what of the project is started, and where, unless a `target` does too.
- **`start_game` and `play` are gated by Creator itself** (`runsProjectCode`, `RunApprovals`), before the build and once
  more after it (`startUnlessRejected`): an agent may tell its client to allow every tool, so code an agent changed runs
  only once the user allowed it, played the game, or reloaded the Scene.
  `press_keys`, `wait`, and `take_screenshot` use the game it started, so they need no gate, and `build` runs only
  the build files and the modules they hand to a processor (`runsBuildFiles`), so only a change to those is asked about.
- `run_tool` is gated the same way, and `stop_tool` is a tool of its own since stopping needs no gate. Both name a tool as the
  console and the Tools menu do.
- A game played anywhere but the desktop is refused (`GameStep.Elsewhere`), since only the desktop's session answers.
- Every step brings the game's window to the front first, since Kubriko pauses unfocused games, and screenshots come
  from the game's own `SkiaLayer`, so they need no OS permission. `start_game` waits until the game has drawn Actors,
  where the session and the entry point can report them.
- What depends on the game's timing is one session command, since the game keeps running between commands: `press_keys`
  steps are played by one `PressKeySteps`, and `take_screenshot`'s `actorType` crop locates the Actors as it captures
  (`CaptureActors`), on the thread the game ticks on, since a body computes its bounds as they are read. Sessions older
  than protocol 4 play the steps one at a time, and get the whole view with a note in place of the crop.
