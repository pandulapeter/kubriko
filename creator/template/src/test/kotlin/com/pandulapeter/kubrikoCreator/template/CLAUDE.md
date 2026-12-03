<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# template (tests)

- `ProjectTemplateIntegrationTest` (`KUBRIKO_CREATOR_INTEGRATION=true KUBRIKO_CREATOR_VERSION=<version>`) generates
  every template for real and builds it for desktop and web, with types using every Event and Block, and resolves the
  desktop runtime classpath as playing does (compiling alone misses a library whose repository is missing). For an
  unreleased `library.version`, run it after a `:creator:run` with `<library.version>-creator`. `Tests` runs it nightly
  (and on a manual dispatch) in its `publish-check` job, against that job's `0.0.0-check` publish. Its
  `everyTargetBuilds` turns every target on and builds the Android app and, through `xcodebuild` for the simulator, the
  iOS app; it needs the Android SDK and a Mac with Xcode.
- `KUBRIKO_CREATOR_INTEGRATION=true` with Chrome or Chromium (`HeadlessChrome.find`, or `KUBRIKO_CREATOR_CHROME`) also
  runs `WebGameIntegrationTest`, which builds the starter's web distribution, serves it as Creator does, and drives a
  headless page through the DevTools protocol (no window, so it runs on any machine): the Scene its address names is
  drawn, and a change once built reloads the page. The page's focus is emulated, since Kubriko starts a game only once
  its page is focused, which a headless one never is; what it showed is left in `template/build/web-game`.
