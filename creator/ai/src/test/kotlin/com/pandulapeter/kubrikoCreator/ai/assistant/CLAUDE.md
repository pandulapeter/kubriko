<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ai/assistant (tests)

- `KUBRIKO_CREATOR_CLAUDE_AGENT=true` (`KUBRIKO_CREATOR_CLAUDE_CONFIG_DIR` picks a Claude Code configuration) runs the
  real Claude Agent on an existing login: `ClaudeAgentLiveTest`, and `AssistantLiveScenariosTest`'s headless
  conversations on the Breakout fixture, which check what the project became, not the words. They cost a few requests on
  the user's subscription, so run them (`./gradlew :creator:ai:test --tests "*AssistantLiveScenariosTest*" --rerun`)
  when the assistant's behaviour changed.
- `EvalSetLiveTest` has the agent answer every request of the eval set (`EvalSet`), each on a fresh fixture, refusing
  whatever the user would be asked to allow. Run it after the prompt, the guide, or a format agents write changed, and
  read what the agent did as well as whether it passed. `KUBRIKO_CREATOR_EVAL_REQUESTS` (request IDs, separated by
  commas) asks only those, so trying one doesn't spend requests on the rest.
