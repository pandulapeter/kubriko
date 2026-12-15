<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# commands/resources

The one way Creator adds, changes, renames, and deletes sprites, fonts, sounds, and music.

- Each is named by its path from `composeResources`, and a command acts on every source set's copy in the game's own
  module (the one new Scenes go to; another module's are another `Res`), found on disk, since the last scan may be a
  second old. A name any image of `drawable` already makes into an accessor is refused.
- A rename is recorded in `MovedFiles` as soon as the files moved, before anything tells that they did, or what shows
  one would take it for deleted.
- Undo steps check only the structure (`validateRestoring`) for the same reason, and each raises
  `CommandContext.filesRevision`, which the watcher never reports, so the tree is scanned again.
- A sprite's pixels change only through `editSpriteImage`, on its frames (`SpriteFrames`), and its undo writes the image
  back byte for byte (`ReplaceFiles`). Every write of a sprite's image raises `spriteImagesRevision`, so the Scene view
  and the playing game follow it as they follow one changed outside.
- A sprite's `.kubriko/sprites` file goes with its renames and deletes, in the same `ReplaceFiles` step, so undo puts it
  back. A sheet that doesn't fit the image is refused when it is set, which reads the image's size off the main thread.
