<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands

Every change Creator's UI makes to a project is a command, dispatched rather than made by calling controllers. Agents
edit the project's files instead, and exactly the commands with a `description` are tools, generated from
`CommandRegistry.editor`.

- **What is a tool:** what runs or reads the game, what needs Creator's knowledge (the checks, the Kubriko API, usages),
  what talks to the user, what changes files that aren't text (sprites) or reaches outside the project (My Blocks), and a change that follows names across files,
  one tool per verb for every kind (`names/CLAUDE.md`). Everything else is the files, described where they are defined
  (`@Description`), and copying a Block, an Event, a type, or a Scene is editing files too. A new tool is filed under one
  of these in `CommandRegistryTest`, and takes its share of `TokenBudgetTest`'s budget.
- **Enforced by `CommandRegistryTest`:** every `EditorCommand` is registered, tool names are snake_case, every part of
  every tool's schema is described, and nothing outside `commands/` opts in to `@EditorMutation`, the marker on every
  controller and store function that changes the project.
- **Kinds:** a `ReadCommand` is never recorded. A `WriteCommand`'s `validate` returns a `Rejection` in the user's words:
  one entry per rule broken rather than a restatement of every rule (names are told apart through `NameFlaw`), and
  Events and Blocks named by their titles in the editor, with their IDs in brackets in `english`, which the AI reads.
- A rejection says what to use instead, so the AI fixes the call without another read: a name that doesn't exist
  (`LookupProblem`) offers the close ones (`SimilarNames`, through a `_SIMILAR` reason of its own, since a reason's
  arguments can't carry English) or says the name is of the other kind of type, and an index the ones there are.
- Its `apply` returns the inverse `Invocation` (none for git operations, which can't be undone, nor for a change that
  found nothing to change, which says `isUnchanged` and records no step, or keeps the one it stepped); one that rewrites
  files without an inverse (discarding changes, the template upgrade) says `isRewritingFiles`, which clears the history,
  or, when it names its `rewrittenPaths`, drops only the steps touching what those files hold, matched by type, Scene,
  page, or file without Event, Block, or Actor (`HistoryPruning.kt`), and the steps touching what a dropped one touches.
- A `RoutingCommand` (`rename`, `delete`) leads to the command of its input's kind, routed under the change lock, and
  everything after sees only that one.
- Nothing waits for the game under the change lock: what a `WriteCommand` needs of it (a screenshot) it gets in
  `prepared`, before.
- An `ActionCommand` (build, play) runs outside the change lock (one that starts nothing and touches no file, such as
  `ask_user`, says `leavesEverythingAsItWas`, so its tool is marked read-only and an agent's read-only mode lets it
  run); a `ReadCommand` runs under it, so an AI never reads a change half made (one that reads only Creator's own
  knowledge says `readsProject = false`, so a download doesn't hold up edits).
- **`CommandExecutor`** (one per workspace) applies changes one at a time, none before the block-built types were first
  read (`BlockTypes.awaitLoaded`), since an AI client may call as the project opens. Consecutive changes with the same
  `mergeKey` and `Applied.mergePart` (typing into one field: the fields a whole edited value differs in,
  `changedFieldsOf`, or a list's item) are one undo step, while a choice (a switch, a menu) never merges; steps of
  different conversations, or of an AI client and the user, never merge. A step whose type,
  Scene, page, or file changed outside Kubriko Creator since (each step keeps a hash of what it touches, every file it
  writes or moves named in its `targets`; only what every other file follows, the template and build files, is
  `CommandTarget.Project`, which has none, and a Scene's description is a target of its own, so that changing one of the
  file they share refuses no step about another; a Scene that can't be read right now isn't compared), is dropped, with the
  older steps that touch what it touches, whose hashes it would otherwise fail. One that no longer validates, or that
  finds something new where it left nothing, stays the first time, since what is in its way may be cleared
  and it may hold the only copy of what was deleted, and is dropped the same way when stepped again in vain
  (`UndoHistory.keepsRefused`). One that fails while applying stays so only if the hashes prove that it changed nothing
  (`UndoHistory.isUntouched`): stepping a half-made one again would record a wrong inverse. A change that holds the lock is never
  cut short (`NonCancellable`): a cancelled caller ends cancelled once it is made whole, and a closing workspace
  (`closeAndAwaitIdle`) refuses new changes and waits for those requested before, and only then cancels its scope. What
  may wait for the user (a commit's signature) is an `Applied.completion`, run without the lock and recorded only after.
- **The history** keeps at most 200 steps and about 64 MiB (`HistoryBudget.kt`), the oldest dropped first and the newest
  kept however large, since a step may hold whole files: a command whose input holds files, texts, states, or
  definitions counts them (`WriteCommand.retainedBytes`, which has no default, so that none forgets to). The redoable
  steps get what the undoable ones leave, checked after every undo and redo too, since a stepped step holds both the old
  and the new content.
- **Every write is attributed:** a change sets `OwnWrites.writer` (its conversation, `OUTSIDE_CLIENT`, or `USER`; undo
  and redo are the user's) while it holds the lock, and a block-built type's write, made later by its controller, is made
  as the writers that queued it (`BlockTypeRepository.writingAs`), so a turn's Undo keeps every file someone else wrote.
  The code regenerated after a batch counts as its writers', and what only follows other files (the Blocks calling a
  renamed function, `FollowKotlinWords`, and the build files synced) as Creator's own, which a turn's Undo puts back as it
  does generated code. `TurnWritersTest` says for each writer whether Undo leaves the file, whose its mistakes are, and
  whether running asks; a new one answers there. What a command changes in place that the watcher has to report (the build files, `gradle.properties`) goes
  through `CommandContext.editing`.
- What reads the project's files asks first that every change is written, through the `awaitWrites` that takes what to do
  if some can't be: refuse with the reason it is given, or say in a comment why going on is right.
- A command that throws is rejected with the reason and leaves nothing half made: one that writes several files in place
  goes through `OwnWrites.allOrNothing` (`CommandContext.editing` does), and commands that change
  several Scenes write them all or none (`SceneStore.writeAll`), putting their type change back when the Scenes can't be
  written. `dispatch` starts undispatched, so in-memory changes show before it returns, and rejections of dispatched
  changes and undo steps go to the console.
- **A change the user asks for by an index follows what it is about** (`Invocation.asked`): once it holds the lock, its
  `WriteCommand.followed` finds the Event, Block, or text shown at that index where it is now, by its `Place`, and the change
  is refused (`CHANGED_MEANWHILE`) only when that is gone. A command naming a type, or taking an index in one, has to override it
  (`CommandFollowingTest`), and only the first part of `asOneStep` may take one. An edit is merged
  field by field into what the thing is now (`withChangesOf`), so it keeps what an AI changed beside it.
- Fields that mean something only with one another are never merged from two sides but refused: say which in the class's
  `@FieldsTogether` (`FieldsTogetherTest`); only the user's own go together, since an edit asked
  for before the ones ahead of it showed is put onto what those asked for first (`UserEdits`).
- `CompositeCommand` makes several invocations one undo step and rolls back the done ones when a later one fails; a part
  the rollback can't undo fails the change as `CHANGE_PARTLY_UNDONE`, since it stays with no undo step, while one that
  changed nothing is left out of the rollback and the undo. Like
  `ReplaceTypes` and `ReplaceScenes`, it isn't a tool.
- **An undo puts back what was replaced** (`keepingTypes`, `keepingScenes`, `replacing`) rather than an inverse worked
  out by hand, which loses what its author didn't think of; only what puts one value in place of another (`EditBlock`,
  `EditText`) is its own. What changes a Scene's Actors gives back those, with the Scene's text beside them when Creator
  would have laid that out otherwise (`keepingLayoutOf`). A rename or move undone or redone moves only the thing itself
  (`WriteCommand.restore`), the steps beside it putting back what followed it: following again would take along what
  named the other name before. What has come to name it since (an agent's file edit) follows it then, unless it did so
  before the change (`undoneByFollowing`), which every command renaming or moving something wraps itself in. A rename
  made in memory shows before the disk is read for that (`FollowedPlaces.onDisk`). `EveryReferenceTest` renames,
  deletes, and undoes everything `EveryBlockTypes` names, in every place. `EveryWriteCommandTest` undoes and redoes
  every command, whose files have to come back byte for byte; a new one joins it.
- **Undo and redo restore:** their steps are `isRestoring` and validated by `WriteCommand.validateRestoring`, since what
  they bring back may name types, Scenes, or sounds deleted since; restoring checks only the structure (the type, Event,
  or Block exists, the name is free). A type's name may be one Creator wouldn't give, and may be shared with a custom
  Event or a class only if it was already when the type lost it (`isTypeNameTakenElsewhere`); a custom Event's comes
  back by the same rule (`ReplaceDefinitions.Input.returning`).
- **Renames** check `validateRenamed` first: the same name is refused in one way everywhere, and so is a folder's name
  differing only in capital letters, which a disk ignoring them takes for the same folder, while the folder's rename
  moves Scenes, sprites, audio, and pages. A type or custom Event may change only its case (its name is code, where case
  is the point): its files move to the new name rather than being written beside the old ones and deleted.
- **The AI's own rules:** the pages an agent's turn changed are held to the screenplay's writing rules
  (`newStyleMistakes`, handed back with the turn's other mistakes), which the user sees only as quiet hints, since the
  design is theirs. A write tool's result names the pages mentioning what it changed (`mentionedIn`), looked up before
  the change too, since a delete leaves nothing to find them by.
- **AI input:** an input that doesn't decode is rejected with `InputProblem`'s one sentence.
- **Addressing:** types and Scenes by name, Events, Blocks, and texts by index, Scene Actors by ID. The Event, Block,
  and Property commands take either kind of type (`actorType` names an Actor type or a Manager type).
- **Batches** (`place_actors`, `remove_actors`, `restore_actors`, `set_actors_values`, `set_actors_state`) are one undo
  step each, and name no Actor twice and at least one.
- What the AI reads is never a UI string: changes are named by their tool names, and the UI maps names and model enums
  to its strings (`ui/CommandTitles.kt`, `ui/actorTypes/KindTitles.kt`).
- **Round trips cost most:** every call re-reads the whole conversation, so the tools a session uses most are loaded
  from the start (`CommandRegistry.alwaysLoaded`, sent as `anthropic/alwaysLoad`, since a schema the model looks up
  stays in the conversation anyway), and a tool used in long runs takes many at once (`press_keys` steps with a
  screenshot).
- **Running an agent's code:** an `ActionCommand` that `runsProjectCode` (`start_game`, `play`) asks the user first,
  through `RunApprovals`, when an agent changed more than screenplay pages since the user last played, reloaded the
  Scene, or allowed a run, whatever the agent's own permission mode. An outside client's own prompts cover its tools, so
  it runs anything else, but what waits for the user since a turn is refused (`RUN_WAITS_FOR_USER`). A file counts as
  the user's only while every write since was the user's or Creator's, Creator found nothing in it that someone else
  wrote (`OwnWrites.noteFound`, called before every change to a definition or Scene, which keeps what the file held),
  and it is as Creator left it, so code Creator regenerates is written as the writers whose types it follows. A file an
  agent said it edited where no checkpoint sees it (`node_modules`, outside the project; `UncoveredEdits`) can't be
  compared, so it is asked about until allowed, undone turn or not. So is a folder that can't be listed, at every run,
  and a file that can't be read, once its size or time changed. Comparing keeps nothing, so it works on a full disk too
  (`FileCheckpoints.takeForComparing`); where the project can't be listed, every run is asked about, and nothing but the
  run allowed goes on. What changed while the project was built is asked about once more before the game starts (the
  `RunPermission` given to `ActionCommand.run`), and after the answer it is built and compared again. A call left in the
  background that went silent makes every run compare until it ends or its conversation does (`mustCompare`). What can't
  be told never takes back what the user allowed while an agent merely runs, only once one wrote or said it edits
  something since (`RunMoments.hasAgentWrittenSince`), so allowing it is never in vain. One that `runsBuildFiles`
  (`build`) asks only when an agent changed a build file since the last approval, or any code while a build script hands
  one of the project's modules to a processor (`BuildFiles.runModules`), and once more when its turn to build came. A
  request nobody answered is declined when its turn or conversation ends, and one that would come later is never shown.
  Opening a project starts with nothing to approve, what waited when it was closed included: opening is itself the user's
  choice to run what the folder holds, and what anyone changed while it was closed can't be told apart from an agent's.
  What an agent may only ask the user for is refused through `WriteCommand.validateCall`, which only tool calls run:
  `add_page_image` copies no file from outside the project.
- **Questions:** `ask_user` waits in `UserQuestions` without holding up changes, until the user answers, or its turn is
  stopped or its conversation ends, which takes the question away. An agent may stop waiting without telling the server
  (Claude Code's timeout sends no cancellation), so a question whose call or turn ended (`isLate`) is answered as the
  user's next message, never into a call nobody reads.
