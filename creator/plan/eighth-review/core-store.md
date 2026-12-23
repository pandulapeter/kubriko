<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# core-store (core actors/store, project, screenplay, sprites, schema; foundation; git)

Paths are relative to `creator/`; CORE = `core/src/main/kotlin/com/pandulapeter/kubrikoCreator`. "verified" = traced in
the code (and measured where a number is given); nothing was run inside Creator. The numbers come from small standalone
Java programs on this Mac (APFS SSD) that imitate the file calls, not from Creator itself.

### CORE-STORE-1 A build file sync interrupted between its two writes leaves the project unbuildable for good
severity: high · kind: bug · effort: S · verified (by reading; no test run)
where: CORE/project/KubrikoBuildFiles.kt:52, 57, 60, 61
    val added = used.filter { !BuildScript.refersTo(buildText, accessors.getValue(it)) }
    VersionCatalog.withKubrikoLibraries(catalogText, added.filter { it !in aliases }, unusedAliases.values)
    write(BUILD_FILE, buildText, changedBuild)
    write(CATALOG_FILE, catalogText, changedCatalog)
scenario: the user adds the first Block that needs a plugin (collision, say). `build.gradle.kts` gets
`implementation(libs.kubriko.collision)`, then writing `libs.versions.toml` fails (disk full, held open on Windows) or
Creator is killed. The batch is retried (BlockTypeBatchWriter turns it into a failure plus `Regenerate`), but now
`refersTo(buildText, …)` is true, so `added` is empty and the catalog never gets the alias. The retry reports success, and
Gradle fails with "Unresolved reference" on every later sync, reopening included, until someone edits the catalog by hand.
Removals and the settings file do heal, since they are worked out from what is there.
fix: add to the catalog every used library without an alias, whether or not the build file names it already
(`used.filter { it !in aliases }`), and write the catalog before the build file when adding. Test in `KubrikoBuildFilesTest`:
start from a build file already naming `libs.kubriko.collision` with a catalog lacking it, sync, expect the entry.

### CORE-STORE-2 Editing a type while its file is found broken stops all saving of types, even after the file is fixed
severity: high · kind: bug · effort: M · verified (by reading; needs a race)
where: CORE/actors/store/BlockTypeStore.kt:141 (`unreadableFiles = …`, set only by `load`), :215
    if (file in unreadableFiles) throw IOException("${file.path} couldn't be read, so it isn't written over.")
CORE/actors/store/BlockTypesController.kt:361 and :374
    if (hasUnwritten) { isReloadRequested = true; return }
scenario: `Brick.json` becomes unreadable outside (merge conflict markers, an agent's half-made edit, a copy in a second
folder). The watcher starts `reload()`; while `repository.load()` runs on the IO dispatcher the user types into Brick, which
queues `Save(Brick)`. The store has marked the file unreadable, the controller drops the loaded result because
`typeGeneration` changed, and the save throws. It stays queued with everything behind it, so `hasUnwritten` stays true, so
no reload ever calls `load()` again, and only `load()` clears `unreadableFiles`. Fixing the file changes nothing: every
retry fails, no type is saved, builds and commits are refused, and quitting loses every edit made since. The only way out
found is deleting Brick (`withoutOverwrittenSaves` drops the save). The window is one `load()`, which grows with the
project (every definition and Kotlin file is read).
The ordinary undo path is safe: the undo is refused once the reload has landed.
fix: throw a dedicated `UnreadableDefinitionException`. On it the store reads that one file again and, if it decodes under the
right name and no other file holds it, takes it out of `unreadableFiles` and goes on; if it is still broken, the controller
drops the writes of that subject, says so in the console, and reloads. Same for `saveProjectBlock` (:151) and
`saveCustomEvent` (:163). Test: a store contract test (load a broken file, fix it on disk, save without a load) and a
controller test queuing a save while a gated `load()` reports the file unreadable.

### CORE-STORE-3 The first AI turn of every session forces a copy of every project file to the disk while holding the change lock
severity: high at the brief's scale, low for a small game · kind: performance · effort: S · verified (path), measured (cost)
where: CORE/project/FileCheckpoints.kt:258
    if (!file.exists()) file.writeBytesAtomically(content)
called from `take()` under `changes.withLock` in `AssistantTurns.lookBeforeTurn` (commands/.../AssistantTurns.kt)
scenario: `take()` empties the store before a session's first checkpoint, so the first turn copies every distinct file, each
with `FileChannel.force(true)`. Measured with 1,500 files of 6 KB: 4.0 ms each forced, 0.26 ms each without. By that rate
the brief's 4,500 or so files take about 18 s against 1.2 s, and a 300-file game 1.2 s against 0.1 s. The lock is held
throughout, so every edit the user makes meanwhile waits. The durability buys nothing: a store that survives a power
loss is deleted before it is ever read.
fix: an `isDurable: Boolean = true` parameter on `writeAtomically` that skips `force`, false in `keep`; keep the rename, so a
failed copy never sits under its hash. `restore` writes into the project and stays forced. Test: the write function injected into
`FileCheckpoints`, asserting that `take` asks for non-durable writes and `restore` for durable ones.

### CORE-STORE-4 A checkpoint silently leaves out a folder that can't be listed, and undoing the turn then deletes its files
severity: medium (data loss, rare trigger) · kind: bug · effort: S · code path verified, trigger plausible
where: CORE/project/FileCheckpoints.kt:117 (`ProjectTree.walk(…)`), CORE/project/ProjectTree.kt (`root.walkTopDown().onEnter { … }`, no
`onFail`), `restore`: `val (written, created) = restored.partition { it in earlier }`, then `created.filterNot { … delete(path) }`
scenario: `File.listFiles()` returns null for a folder that can't be listed (permission denied, too many open files, a network
drive hiccup), which `walkTopDown` skips without a word. If that happens in the checkpoint before a turn but not in the one
after, the folder's files count as created by the turn, and Undo deletes them, files git ignores included. The code guards the root
against exactly this (`requirePresent`, with the reason in its KDoc), but no folder below it.
The same silence makes `BlockTypeStore.load` take an unlistable `.kubriko/actors` for a project without types and then
regenerate, which deletes generated files; that one heals once the folder can be read.
fix: `onFail { folder, exception -> if (folder.exists()) throw exception }` for `FileCheckpoints` and `definitionFiles`. A failed `take()`
already means "this turn can't be undone". Test: a folder with its read permission removed (POSIX only, `Assume`), expecting `take()` to throw.

### CORE-STORE-5 An Error thrown while writing types drops the batch and ends the writing loop
severity: medium · kind: bug · effort: S · code path verified, trigger plausible
where: CORE/actors/store/BlockTypesController.kt:184 (`catch (exception: Exception)` around `writePending()`), and the `finally` after :453
    val completed = result
    if (completed?.failure != null) { pendingWrites.addAll(0, …) } else if (completed != null) { … }
CORE/actors/store/BlockTypeBatchWriter.kt catches `Exception` only
scenario: a `StackOverflowError` (deeply nested Blocks; `DefinitionJson` recurses), an `OutOfMemoryError`, or a `TODO()` in code
generation passes both catches. `result` is null, so the batch is not put back; `inFlight` is emptied and the unwritten count goes to 0,
so closing believes all is saved. The coroutine ends, so no later change is written, and the next `awaitWrites()` waits forever, which in
`Commit` or a turn's checkpoint holds the change lock. `creator/CLAUDE.md` asks that no long-lived loop die on one exception, and
`ProjectChanges` catches `Throwable` for this reason. `GitController.kt:64` and `ProjectWatcher.kt:76` have the same `Exception`-only loops.
fix: catch `Throwable` (rethrowing `CancellationException`) in the batch writer, as a `BatchFailure`, and in the three loops. Test: a fake
repository whose `regenerate` throws `StackOverflowError` once: the edit stays queued, the retry writes it, `awaitWrites` returns.

### CORE-STORE-6 Commits always fail where git is set to sign them, and no git failure says why
severity: medium · kind: bug/ux · effort: S for the reason, M for signing · verified (JGit 7.8.1 run on its own)
where: git/src/main/kotlin/com/pandulapeter/kubrikoCreator/git/GitController.kt:141-145 (three `catch (_: …) { null }`), GitStatus.kt:19
(`FAILED("The version control operation failed.")`); JGitRepository.commitAll
scenario: with `commit.gpgsign = true`, JGit without a signer module throws `UnsupportedSigningFormatException: No signer for openpgp
signatures…`; I got it for both `openpgp` and `ssh`. Such a user can never commit from Creator and reads only "The version control operation
failed." Start version control fails after `Git.init`, leaving a repository with everything staged and no commit, while the panel still says there is
none until its next refresh. A refusing commit hook, a locked index, and a full disk are equally nameless, for the AI too.
fix: have `perform` return the exception's message, add it as an argument to `FAILED`, and refresh after a failure. For signing, either run
the `git` program when signing is on or commit unsigned and say so: a decision for the owner, since it changes what lands in history.
Test in `GitRepositoryContract`'s real run: a repository with `commit.gpgsign=true`, expecting the chosen behavior and a reason.

### CORE-STORE-7 A type saved within about a second of an outside change to its file overwrites that change without a word
severity: medium · kind: bug · effort: M · verified (by reading)
where: CORE/actors/store/BlockTypeStore.kt, `save`: `ownWrites.noteFound(file)` then `file.writeTextAtomically(text.withLineBreaksOf(file))`;
CORE/actors/store/BlockTypesController.kt:361 (a reload waits for the pending writes)
scenario: an agent edits `Brick.json` with its own file tool while the user drags a value of Brick. The watcher looks once a second, and the
reload waits until nothing is unwritten, so `Save(Brick)` puts the version from memory over the agent's. `noteFound` hashes what was there, for the
run approvals only: nothing keeps it, and the console says nothing. The `reloadFromDisk` KDoc accepts that a *failing* write wins over an outside
change; I found no mention of the ordinary one. Commands made through tools are safe, as they share the change lock and memory.
fix: in `save`, when the file is neither as last loaded nor as last written, keep the found text under `.kubriko/local/` and report the type in
the console. Merging isn't worth it. Test: load, change the file outside, save, expect the report and the kept text.

### CORE-STORE-8 Renaming a shared custom Block or a custom Event deletes the only copy on disk before the new one is written
severity: medium · kind: bug · effort: S · verified (by reading)
where: CORE/actors/store/ProjectDefinitions.kt:116-117 (deletes queued before saves);
commands/.../customEvents/ReplaceCustomEvents.kt:44-45 (`input.delete.forEach(…)`, then `input.put.forEach(…)`)
scenario: the delete succeeds and the save fails (disk full, no permission, a virus scanner on Windows), or Creator is killed in between. The Block's
definition is then only in memory, and is lost if Creator ends before a retry succeeds. Types avoid this on purpose: "a renamed type's
old file is deleted only once the new ones are written". `actors/store/CLAUDE.md` documents this order for custom Events because of renames that differ
only in case, but that reason covers only those renames.
fix: queue the saves first and then the deletes, keeping delete-first only for a name equal to a saved one ignoring case. Test: a repository whose
first save fails, expecting the old file to be still there.

### CORE-STORE-9 The watcher spends a steady share of a core on large projects, about half of it avoidable
severity: medium at scale · kind: performance · effort: S · verified (path), measured (imitation)
where: CORE/project/ProjectWatcher.kt:93-97: `walkTopDown`, then `isFile`, `length()`, and `lastModified()` for each file, once a second
scenario: 10,000 files took 118-148 ms of wall time per walk in a Java imitation of these calls, so roughly 12-15% of one core all the time, idle
included; the brief's 5,000 or so files would be about half that. `Files.walkFileTree`, which hands over the attributes it
already read, took 39-65 ms once warm. My imitation leaves out `areaOf` and `classify`, so Creator's own cost is probably higher.
fix: a `ProjectTree.walkWithStamps` on `Files.walkFileTree` (following links as now, which also reports link cycles instead of descending into them),
used by the watcher and by `FileCheckpoints`. The existing watcher tests pin the behavior; add a linked folder.

### CORE-STORE-10 Every reload decodes every definition again, and every scan opens every Kotlin file
severity: low (medium for AI turns on a large project) · kind: performance · effort: S · path verified, cost not measured
where: CORE/actors/store/BlockTypeStore.kt, `load`: `decode(kind, file.readText())` for each file; CORE/project/ResourceScanner.kt,
`groupResources`: `KotlinPackages.of(file, relativePath)` opens each Kotlin file
scenario: `CommandContext.catchUpWithFiles` does both, under the change lock, for every routing command, usage lookup, and health check; the watcher does
both after any Kotlin file changes. With 500 types and 2,000 Kotlin files that is 2,500 files read to learn that one changed.
fix: keep decoded definitions and packages by `FileStamp`, as `KotlinWordFiles`, `SceneMusicCache`, and `SpriteSheetFiles` do, with the last one's
care for files written in the last seconds. Test: count reads through an injected reader. Measure with `CreatorBenchmarkTest` first.

### CORE-STORE-11 The stores of sprite folders, font folders, and the palette write without checking that the project's folder is there
severity: low · kind: bug · effort: S · verified (by reading; about a one-second window)
where: CORE/project/VirtualFolderStore.kt:67, 87, 113, 135; CORE/sprites/SpriteFolderStore.kt:54; CORE/sprites/SpritePalette.kt:55
scenario: `project/CLAUDE.md` says every store's write calls `ProjectRoot.requirePresent`; these don't. If the project folder is moved and a sprite is filed
before the watcher notices, `mkdirs` creates the old path again holding only `.kubriko/sprites`. The watcher then finds the root present and
every other file deleted, which is what the rule exists to prevent.
fix: `requirePresent` at the start of each, mapped to the commands' existing `IOException` failures (`createFolder` and `moveFolder` need their callers
checked). Test: delete the root, call each, expect `ProjectFolderGoneException` and no folder.

### CORE-STORE-12 Temporary files left by a killed Creator are never deleted, and the next commit includes them
severity: low · kind: bug · effort: S · verified (by reading)
where: foundation/.../AtomicFileWrites.kt:47 (`.Name.json.<id>.creator-write.tmp`, next to the target); JGitRepository.commitAll (`addFilepattern(".")`)
scenario: a kill or power loss during a write leaves the file. The watcher and the checkpoints skip the suffix, so nothing in Creator mentions it,
but no code deletes it, and git status and `commitAll` don't filter it.
fix: delete files with the suffix older than a minute when a project opens, after `ProjectLock` is taken. Test: an old and a fresh leftover.

## Checked and found solid

By reading, unless said otherwise:
- `writeAtomically` / `moveReplacing`: a full disk or a kill leaves the old content; the retries on Windows refusals are bounded.
- `JsonFileStore`: broken content is set aside, and an unreadable file is never replaced.
- `PendingWrite.withoutOverwrittenSaves`, `CaseRenames`, and what `BatchResult.unwrittenPartOf` puts back after a failure.
- `BlockTypesController`'s state is touched only from its scope; disk work goes through `ioDispatcher`, and `writing` keeps conversions and batches apart.
- What a keystroke costs: one debounced batch; unchanged generated files are only stat-ed; type code, words, sheets, Scene music, and used libraries are
  cached by stamp. A change to a type's Properties or appearance changes `ProjectShape` and generates every type again, as documented.
- `ProjectLock`, `LatestRequests`, `LocalProjectStore`, `ProcessFolders`.
- `ScreenplayStore`, `DocumentStore`, and `MovedFiles`: non-UTF-8 files are left alone, and scans racing own writes are handled. `MentionIndex` is linear.
- Git at scale: from the JGit 7.8.1 source, `AddCommand` filters by the index, so unchanged files should not be hashed again on commit (not timed);
  refreshes are coalesced and run off the main thread.

Not covered in depth: the Kotlin parsing in `KotlinClass` and `KotlinWordReader`, `GameSettings` and `GameIdentity` parsing, `PageLinks` and `PageText`,
`sprites/pixels`, `NameMatching`, and the console types. I skimmed or skipped these, so their absence above says nothing about them.
