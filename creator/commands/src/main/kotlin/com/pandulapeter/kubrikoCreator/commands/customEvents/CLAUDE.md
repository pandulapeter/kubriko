<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/customEvents

- **Custom Events** are project-wide, so their commands change every type sending or receiving one as one `ReplaceTypes`
  step with the custom Events' own `ReplaceCustomEvents` (`changeCustomEvent`), a rename following the Kotlin calls of
  their generated send and queue functions too. A Send is refused where it would make a custom Event send itself again
  within the frame (`CustomEventGraph`), and a parameter's removal while a condition or Kotlin still reads it, as a
  custom Block's is; an Event with no receivers or no senders is a health finding, not a rejection, since a sender may
  come before its listeners. Their steps' target is the custom Event (`CommandTarget.CustomEvent`), which the editor
  shows in the custom Events' own selection (`WorkspaceSelection.CustomEvents`, revealing the one by
  `RevealedPlace.CustomEvent`).
