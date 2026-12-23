<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/actorTypes

Commands on Actor types and, since they take either kind of type, the Events, Blocks, Properties, and custom Blocks of
Manager types too.

- A type created or renamed takes no type ID of an Actor type written by hand (`takenTypeNames`: of the loaded
  classes, and of the Kotlin files, since classes written during a turn load only after it), whose Actors in
  Scenes would otherwise pass for the type's and be renamed or deleted with it.

- Removing a Property keeps its Scene values (undo brings them back); adding one drops a leftover value of another kind,
  which wouldn't load, and renaming one onto a leftover's name drops every leftover (undo puts those states back); a
  Property's kind can't change. Renaming a Property renames it through the family of the Actor
  type that declares it, and is refused on one that only inherits it; adding a Property or a parent is refused when a
  descendant has one of that name of another kind.
- **Custom Blocks** are known by their owner (`customBlockOwnerOf`: the topmost type of a family declaring one, or a
  Manager type), as Timers are by their family, so asking through any type of the family reaches the same one. A change
  to one (`rename_custom_block`, the parameter commands) changes every type declaring it, which all take the same
  parameters, and every call reaching it, as one `ReplaceTypes` step; deleting one is `deleteWithUsages`, taking the
  children's replacements and the calls with it, a value reading its result becoming its kind's default and a condition
  checking it going as a deleted Property's does. Its result changes only while no Result Block of the old kind is left
  in it and nothing reads it (`validateResultChange`), so a change never leaves a value reading what isn't there.

- **States** are known through any type of their family, as Timers are: renaming one renames it in every type, and
  deleting one (`deleteWithUsages`) takes its Events and Switch to Blocks, and the checks of it, an and losing its
  section and an or only the check, before taking it out of the types declaring it. A new Event about a state is about
  the type's first unless it names one.
- No change (moving, removing, or deleting a state, a parent, or `set_carried_actor`) may leave a carrying state the one
  a family member's Actors start in (`validateFamilyWith`), or take from an Event the carried Actor its Blocks
  or Kotlin reach (`validateCarryingKept`, as a custom Event keeps its sender). Deleting a carried Actor's type leaves
  its state carrying nothing and removes the Events reaching it, as a collision Event goes with the type it collides with.

- **A custom Block's Kotlin body** (`<package>/blocks/<Type><Name>.kt`) is made by `set_custom_block_kotlin_body`, never
  over a file, and undone as a Composable's is. The commands changing the custom Block rewrite only its declaration,
  renaming its parameters in the body and the file with it or its type (never onto another file); it is deleted with its
  type, and left alone once it no longer declares it so. A type with one is never converted to code, and none is made by
  creating a type.
- **Converting to code** (`convert_to_code`) makes a block-built Actor type the user's own
  Kotlin, one way: its generated class moves into the game's package, `GameSerialization.kt` (the user's, so shown as a
  diff and confirmed, offering a commit first, or left to the user when it lost the template's line) registers its
  metadata, and its definition and generated class go, so the history is cleared. Hand-written Kotlin importing the
  class from the generated package is listed for the user to change, never rewritten (Principle 2). It is refused while
  another type's Blocks, Events, texts, or Kotlin, or a Scene's saved reference, name it, since their generated code
  would lose it, and for a family's member, whose base class stays generated.
- The class is written once, never over a file, as the generated one without its header, importing by name the generated
  classes it uses (`ConvertedCode`).
