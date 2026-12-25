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
- `WordedBlocks` lists the sentence of every kind of Block as a literal, and `SentenceWriterTest` every Event's: a sentence that changes is
  changed there on purpose, together with the words and the order of the Block's fields on its card, which say the same.
- The texts are `DomainText`s (`BlockPhrase`, `EventPhrase`, `ConditionPhrase`, `ValuePhrase`), whose English is also what
  is read back. Names of the project's own and quoted texts are never translated.
- `SentenceReader` reads a sentence back from the same texts: a `form` is a text with a rule for each place in it, so a
  Block's sentence is changed in one place, its `form` in `BlockForms`, `ConditionForms`, or `ValueForms` naming the same
  phrase as its wording. A new Block gets both, and its sentence in `WordedBlocks`, which the tests write and read.
- **A whole line is read exactly** (`read`): one that names something that isn't there is no Block, so that a pasted page
  never holds a reference to nothing. **A line being typed is read loosely** (`matching`): it may stop anywhere and leave
  out words and quotes, each at a cost, and what costs least comes first. Shorthand of its own (`hp < 3`, `log …`) is a
  `form` beside the sentence's.
- Rules remember what they read at each word (`SentenceLine.read`), by the rule itself, so a rule is made once and kept,
  never while a line is read.
- A conversation also reads what scripts written elsewhere have, without quotes and with speakers by their titles
  (`ScriptSpeakers`), always further from the line than the sentence itself, so that a copied page is read back as it was.
  Whether a name that isn't in the cast is a speaker's is only ever a guess (`SpeakerNames`), to be offered, never acted on.
