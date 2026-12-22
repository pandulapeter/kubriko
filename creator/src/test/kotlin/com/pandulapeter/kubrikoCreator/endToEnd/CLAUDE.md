<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# endToEnd

- `KUBRIKO_CREATOR_E2E=true KUBRIKO_CREATOR_VERSION=<version>` (the end-to-end checks, `endToEnd/` in `:creator`'s
  tests; `./gradlew :creator:test --tests "*endToEnd*" --rerun`) needs a display nobody is using (never the user's own,
  whose screen and focus the game tools take): on Linux, `xvfb-run -s "-screen 0 1920x1080x24"`, where Skiko falls back
  to software rendering. Each scenario starts the real Creator in a JVM of its own (the app's runtime classpath, which
  the test task hands over, with a settings folder of its own through `kubriko.creator.settingsDirectory` and its MCP
  server on) on a fresh, committed copy of `BreakoutProject` (or the project a scenario makes), drives it through its commands, all offered as MCP
  tools there, and judges what it left: files, console, Creator's window (from the screen), and the game's (through
  `take_screenshot`), by pixels at known places rather than by eye. Every image is saved under
  `creator/build/end-to-end/<scenario>`, and whoever runs a scenario looks at them before calling a change done. The
  fixture stays at template version 7, so every template upgrade runs on it; never upgrade its files. Synthetic input to
  the window is only for what no tool can do. For an unreleased `library.version`, publish to Maven Local first, as
  `:creator:run` does (`-Pcreator.localKubriko=true`). `Tests` runs them nightly (and on a manual dispatch) in its
  `creator-end-to-end` job, keeping the images as an artifact.
- Unit tests and snapshots come first and cover all they can reach; an end-to-end scenario costs a real Creator, a
  Gradle build, and the agent's time looking at images, so one is added only for what they can't reach and could really
  break or be built wrong (a real build of an upgraded project, a played game's behaviour, processes and windows working
  together), never for a label, a menu entry, a field's validation, or a layout, and a scenario checks several things in
  one Creator start.
