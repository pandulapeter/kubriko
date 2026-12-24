<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# actors.sentences (Blocks in words)

What Events, Blocks, conditions, and values read as. The model knows nothing of it.

- **A sentence says everything its Block holds**, leaving out only what is as a new Block has it or what changes
  nothing (a facing within a full turn), so the Rules section, a type's page, and the AI's digest all show the same
  words, and a sentence can be read back into its Block. A field added to a Block is added to its sentence.
- `SentenceWriterTest` lists the sentence of every kind of Block and Event as a literal: a sentence that changes is
  changed there on purpose, together with the words and the order of the Block's fields on its card, which say the same.
- The texts are `DomainText`s (`BlockPhrase`, `EventPhrase`, `ConditionPhrase`, `ValuePhrase`), whose English is also what
  is read back. Names of the project's own and quoted texts are never translated.
