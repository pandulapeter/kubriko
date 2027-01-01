<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/folders

- **Folders** are real directories. Names stay unique across folders, since generated code is flat in one package; a
  Scene is named by its path (`levels/1-1`). `delete_folder` cleans up after everything a folder holds at once
  (`deleteWithUsages`, so each Scene and type is written and kept for undo once, however much of what it names goes),
  then deletes each thing (`contentDeletesOf`: an Actor type's descendants first, the pages' own images last), then its
  folders deepest first, as one step; its confirmation and the AI's result list the contents (a page's images too) and
  only the usages outside the folder (`RelationSubject.Folder`), and a type in it with a child outside refuses it.
- **Custom Events' folders** are real ones of `.kubriko/events`, as a type's are of its kind's, and only a filing: no code and
  no reference names them, so nothing follows a move. What has such folders is a `FolderedKind`, so another kind of project-wide
  definition gets them by its arrangement (`DefinitionArrangement.InFolders`) and a `FolderGroup`.
- A folder the sidebar shows empty is deleted without asking, with only the folders in it (`keepsContents`), so a file or
  type put in it since is refused rather than taken; and restoring a folder accepts one still on disk, since a file nothing lists
  keeps its directory. What a system leaves behind by itself (`.DS_Store`) is nothing to either: it goes with the folder
  (`ProjectTree.deleteIfEmpty`), and no undo step follows it.
- Something new isn't put in a folder named like one that is there but for its capitals (`folderSpelledOtherwise`),
  whichever kind it is: a Mac and Windows have one folder for both, git and Linux two. Validating asks what the last scan
  found; `apply` looks on the disk, since nothing reports an empty folder made outside.
- What puts something in a real folder goes through `removingFoldersMade`, so its undo takes the folders it made along,
  and only those (`refreshFolders`); a new type goes through `putNewType`. `EveryWriteCommandTest` tries every command
  naming a folder on it.
- A Scene file that can't be moved (Windows refuses while the game has it open) fails the rename before anything else
  changes, and a folder rename moves the Scenes it moved back.
- **Sounds' and music's folders** are the real ones of the game's own `files` folders, every source set's together
  (`AudioFolders`), named from `files` (`sounds/enemies`), since the game reads audio by its path; a folder holding only
  the other kind's files, or inside one that does, isn't the group's (undoing takes any real one, since a rename can make it the other's), and the Scenes folder is no one's. Validating
  reads them from `FolderIndex` (the last scan and Creator's own changes since), never from the disk. Renaming one
  moves its files, finding them on disk (its undo comes before the next scan), and follows each as `rename_resource`
  would; deleting one deletes each file through `delete_resource`, both kinds, and its last step looks for audio on disk
  rather than in the scan the deletes before it left behind.
