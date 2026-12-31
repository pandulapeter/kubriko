<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/actorTypes

The editor of Actor types and Manager types.

- The editor's state is remembered by the selection's identity (`BlockTypesController.selectionIdentity`), never by the
  type's name, so renaming the type shown keeps the Event, the tabs, and the scrolling; what belongs to the name itself
  (a rename being typed) is remembered by the name. What the workspace shows reads that name through `shownSelectionOf`,
  since the selection follows a rename a dispatch later.
- The type editor's selected Event is its `ListItemKeys` key, not its index (`EventSelectionState`), so it stays on the
  same Event through undo, redo, and the AI's Event changes; an added Event is selected only once its add succeeded,
  found by its key in the type as it is at that moment (an add may wait behind an AI tool call that changes the Events). One
  the project knows by its name (`storySubject`, a conversation or a beat) opens it for typing then (`keyToName`).
- A dragged Event or rule carries its `ListItemKeys` key, found again when let go, since the AI may change the list
  meanwhile.
- A Block dropped on another Event's row goes to that Event's end (`move_block`'s `targetEventIndex`, `BlockEventDrop`,
  which finds the Event by its key when let go, since the rows' indexes shift under it): a Block starting a section
  takes its whole section (`BlockNesting.movingBetweenEvents`), and an else or end Block stays in its Event, since alone
  it would end or split a section it doesn't belong to.
- **An Event's Blocks are one Tab stop with a selection** (`BlockListState`): a run of whole Blocks (`closedRange`; an else
  or end Block only alone) kept by `ListItemKeys` keys, which the keys, the menus, and `BlockRangeActions` act on, each
  as one undo step. The keys act only while the list itself holds the focus (`ListFocus.isHeld`), never while a field in a
  row does. What someone else removes is deselected rather than replaced by its neighbor, which the next Delete would
  take. Dragging still moves one Block.
- **Every change of a type goes through `BlockTypeEditorActions`, made anew for each definition shown**: an index means
  something only in the definition it was composed from, so a row hands both on together (`Asked`), and the change is made to
  the same thing wherever an AI's change moved it meanwhile. One refused only then shows where it was asked for, or once its type
  is shown again (`RefusedEdits`, the project's).
- What a list has to say of what was asked of it is an `EditorNote` in its `EditorNotes`: it stays if it quotes what was typed,
  until it is closed or the same field's next edit is made, and goes after a while otherwise.
- The Events are one Tab stop too (`EventListState`), also while there are none, whose place is the Event shown; Right and Left lead between them and
  the Blocks (`EditorLists`). Remove pressed right after someone else's change selected another Event does nothing once.
  A copy is added by `InsertEvent`, which has every field of an Event, unlike `AddEvent`.
- What is copied is text in the type files' own form (core's `BlockClipboard`), through `LocalTextClipboard`, which tests
  replace so that they never touch the machine's. A cut removes only what reached the clipboard and can be read back from it (`BlockClipboard.canBeRead`). What is on it may be
  anything, so it is parsed off the main thread, up to a length and a depth, once per text (`EditorClipboard`), and a
  paste of something that can't be read, or that a newer Kubriko Creator copied, says so.
- It folds its details, and then its palette, into tabs beside the Events (`BlockTypeEditorColumns`) before the Blocks
  lose their room, and Block parameters wrap. What folds shows the tab of the column worked in last.
- An Event's own fields are the first item of its Blocks' list (`EventBlocks`), so however tall they are they scroll away
  from the Blocks, and what counts the list's items (drops, scrolling to a Block) leaves that one out.
- An Event added to a child runs the parent's first if it takes the place of one (`AddEvent.Input.runsParentEvent`), and one
  that leaves the parent's out, however it came to, says so in the list (`isInsteadOfParents`).
- **A type is shown as cards or as a page** (`LocalPageViewSetting`): the page (`TypePage`) lists every Event's Blocks as
  their sentences, and the one worked on opens into its card, so editing, menus, keys, and drops have one path in both. The
  Event shown is the one the page's `BlockListState` follows, so what is done to a row of another Event shows that Event
  first (`TypePageState.show`), and Blocks' keys differ across a type's Events (`PagedEvent`).
- **A line is written between a page's rows** (`PageWriting`, `WrittenLine`), inside the item of the row it comes after, so the
  list's items stay the rows drops and scrolling count. What it can become is read in the scope of its own place
  (`writtenLineOffers`), where, unlike in the palette, nothing goes elsewhere. A line that is no sentence is never lost: it
  becomes a note, a custom Block, or a note the assistant is asked about, each one undo step (`InsertWritten`).
- **A pasted text is read before it changes anything**, on a page and among cards (`PastedPageDialog`, commands' `WrittenPageReader`):
  line by line and exactly, each line checked by the commands' own validation, so what the dialog shows is what is added, as one
  undo step. Who speaks in a script without being in the cast is only guessed, so nobody joins it unless an Actor type is chosen
  for them there (`PastedSpeakerRow`). Nothing it can't read makes what is under it run elsewhere: an unknown heading is left out with its lines,
  and what is in a section it can't read becomes notes. Blocks copied here are pasted as Blocks, never read.
- The palette shows one category at a time, so its search looks in all of them at once, each Block named by its category
  (`blocksOfEveryTab`); what it searches for is kept with the chosen tab in `PaletteState`, above the folding. Its tabs
  stay icons, the project's own categories two letters (`ownTabFaces`), since the palette is never wide enough for names.
  Until a tab is chosen it shows the one the Event's Blocks are most likely in, the Story one for conversations and beats.
- What the scope knows of the other types comes from their outlines (`TypeOutline`), without Blocks: whatever a choice names
  of a type (its beats) has to be kept in its outline, or it can't be chosen in the real editor.
- What is typed in the search and matches no title, here or elsewhere, is read as a sentence (`TypedSentences`): its Blocks
  are offered with the values typed in place, each reading as its whole sentence. A word many titles have would otherwise
  drown them in variants.
- Its search also offers what the Event shown can't have but the type can (`blocksElsewhere`), named by where it works and added
  there with a click; what the type can't have at all is never shown.
- The user's own Blocks (`LocalMyBlocks`) are offered as calls of a stand-in owner no Manager type can be called
  (`isOfMyBlock`), so clicking, dragging, and searching them works as for any call, and `BlockTypeEditorActions` (`addBlock`,
  `addEventWith`) turns such a call into the command copying it in (`CallMyBlock`). None may reach a definition. Their tab is
  there whenever there are any, so that none seem lost where none can go.
- The editor's scope holds no custom Block calls, which would go stale with the Blocks; only commands validate them.
- A kind of value that is fixed or a Property's is edited through `FixedOrPropertyField`.
- The Rules section offers only the places `RuleList.moved` accepts (`RuleDrops`), and its Move up and down go to the
  nearest such place, since the next gap may be inside a section holding several rules.
- Rows of the lists that aren't lazy (States, rules, local values, parameters, a Block's values) fade in through
  `Arrivals` and their list grows with `animateContentSize`, so only rows added after the list was shown fade.
