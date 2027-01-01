<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# project

The open project's files: who owns them, their format version, the watcher, the build files, and `gradle.properties`.

## Files and ownership

Everything under `.kubriko/` is Creator's, and a change made elsewhere is read again within a second. Rows say where the
details are.

| Path | Owner | Notes |
|---|---|---|
| `.kubriko/actors`, `managers`, `blocks`, `events`, `cast`, `conversations`, `converted` | Creator | `actors/store`; code regenerated |
| `.kubriko/sprites`, `fonts`, `palette.json` | Creator | `sprites` |
| `.kubriko/project.json` | Creator | read through `ProjectSettingsReader` alone, which names what is wrong in plain words: it stops the opening, or is reported while open |
| `.kubriko/scenes.json`, `saves.json`, `screenplay.json` | Creator | `scenes`, `actors/store`, `screenplay` |
| `.kubriko/entry-points.json` | Creator | `EntryPointSettings`: absent while the project keeps to what its build suggests |
| `.kubriko/local/` | Creator | this computer's (checkpoints, and definitions written over or dropped, `actors/store`); ignored by a `.gitignore` of its own, since a project Creator didn't make doesn't ignore it |
| `<package>/generated/*.kt`, `composeResources/values/generated_texts.xml` | Creator | a checksum mismatch stops the updates and offers to discard the edits; committed, so projects build without Creator |
| `composeResources/files/scenes` | Shared | `scenes` |
| Sprites, fonts, sounds, and music | Shared | changed only through `commands/resources` |
| `screenplay/**` | Shared | `screenplay` |
| Every other Markdown file | User | `screenplay` (documents) |
| `AGENTS.md`, and the `CLAUDE.md` importing it | Shared | read as a conversation starts, and kept by the agents |
| Hand-written Kotlin and resources | User | an open Scene is built again |
| Converted classes, custom Blocks' Kotlin bodies, and Composables | User after creation | `commands/actorTypes`, `commands/managerTypes` |
| Template files, and a target's own files | User after creation | `template` |
| The Kubriko entries of the build files | Creator | brought in line after every regeneration |
| The `game.*` keys of `gradle.properties` | Creator | edited line by line; a hand edit shows the next time Project settings opens |
| `PRODUCT_BUNDLE_IDENTIFIER` in `iosApp/Configuration/Config.xcconfig` | Creator | follows `game.applicationId`; the Xcode build fails while they differ |

## Rules

- Every file edited keeps its line breaks, line by line where someone may have written it (`withEachLineBreakOf`) and as a whole
  where Creator lays it out itself (`withLineBreaksOf`), and every walk of the whole project goes through `ProjectTree.walk`,
  or `walkWithStamps`, which reads each file's stamp on the way, for the watcher's and the checkpoints'. The two leave
  out the same folders.
- **Format versions** (`ProjectFormat`): until Creator's first release there is one format and no support for older
  ones. A change to what Creator persists (a new field, Block, Event, Condition, or Property kind) raises no version,
  gets no migration, and edits the one fixture project in place (`core/src/test/resources/format`, whose types
  `KUBRIKO_CREATOR_UPDATE_GOLDEN=true` rewrites; `FormatFixturesTest` limits its size), never a copy per version. After
  the release, a change an older Creator would misread raises the version with a `FormatMigration`, tested on a small
  project of its own showing only what it rewrites.
- A project whose version is newer opens read-only: every `WriteCommand` is rejected with the same message,
  and nothing regenerates code, syncs the build files, or offers an upgrade, while browsing,
  building, and playing still work.
- **Checkpoints** (`FileCheckpoints`, under `.kubriko/local/checkpoints`) keep a content only while a checkpoint holding
  it is held: its holder releases it when done, and a holder that only compares keeps a `forComparing()` copy, so that
  releasing a checkpoint never frees what another holder still reads, and one that needs a few files only keeps those
  (`keepOnly`). They hold nothing outside the project or in the folders the walk leaves out, which `covers` tells. What
  couldn't be read is noted (`unread`), never taken for missing, and left alone by `restore`; the run gate asks about
  it, naming it, unless it is a file whose size and time are as they were (`unreadChangesUntil`), and only ever compares
  moments that keep nothing (`takeForComparing`), so it needs no room on the disk. A file is read again only when its
  size or time changed, when it was written a moment before, or once a time ahead of now has come. What `restore` puts
  back is noted as written then (`OwnWrites.recordPutBack`), so the run gate and the other turns don't take it for an
  agent's.
- **The watcher** skips generated code and output folders outside `src` (any name inside it). A file Creator
  wrote since the last look (`OwnWrites`) is compared with how Creator left it, any other with the last look, so nothing
  someone else did to either goes unreported. The project opens on a look taken before its types are read, with
  `.kubriko/project.json` as it was before that was, but for a migration's own change. What a discard or undoing a turn put
  back is reported even if it is gone by then (`recordForWatcher`). What follows a change is `ProjectChanges`' table. A project folder that is gone
  (deleted, or moved while open) is reported as gone rather than as every file deleted.
- **One Kubriko Creator at a time per project** (`ProjectLock`, a file lock in `.kubriko/local/`, which the system
  releases when the process ends): it is taken before opening writes anything and released once closing wrote
  everything, without waiting for Gradle.
  A file system that can't lock opens the project unlocked rather than refusing it.
- **A write cut short leaves a file ending in `ATOMIC_WRITE_SUFFIX`**, deleted the next time the project opens
  (`InterruptedWrites`), so nothing may keep an only copy under it: a rename goes through `moveWithoutReplacing`,
  whose temporary name is given back instead.
- **Every write requires the project's folder** (`ProjectRoot.requirePresent`, in each store's writes, moves, and
  deletes), since a write creates the folders it needs and would build a project at the old path holding only itself.
- **Kubriko dependencies** (`KubrikoBuildFiles`): the build depends on exactly the Kubriko libraries the sources name
  (the engine and `tool-creator-api` always), in the module holding the game's code, and its `kubriko` version is raised to Creator's, since the generated code
  relies on the library's batched drawing (a newer one is kept and reported once). A catalog entry stays while anything
  else refers to it, libraries Creator doesn't know are never touched, nor `api` lines, which hand a library on to
  other modules, and what such a line of a module it depends on hands on isn't added again (`ModuleDependencies`, which reads the
  build files rather than waiting for Gradle). A build file without a block of its source set's dependencies is left alone
  entirely, saying what is missing, and so is a project that isn't opted in. The libraries in use (`LibraryInUse`) are the same ones, each with
  what needs it.
- **Project settings live where the build reads them**, so it builds the same without Creator. A key set twice is read
  and written at its last line, as Gradle reads it, and every change is one write (`GradlePropertiesFile.update`). A
  project whose build doesn't read a group (`isReadByBuild`) is offered the template upgrade.
- `GameSettings.of` parses exactly as `upgrades/GameSettings-10.gradle.kts.template` does, so the two change together;
  the viewport's width and height count only for the aspect ratios using them, and a value the build can't read shows
  its default and is written again when chosen.
- **Build files** (`BuildFiles`) run with the user's rights whenever Gradle starts, so what counts as one errs on the side
  of more: every file of an included build does, since projects keep their own plugins there. A module handed to KSP or
  kapt runs in a build too (`runModules`).
- A module is a folder with a build file, told by the files rather than asked from Gradle, so the sidebar's tree never
  waits for a build.
