<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# sprites

How sprites are filed in folders and cut into frames, and the project's palette.

- **Sprites' and fonts' folders are virtual** (`VirtualFolderStore`), since Compose resources make accessors only of the
  files right in `drawable` and `font`: moving a file between them or renaming one changes only `.kubriko/sprites` or
  `.kubriko/fonts`, never the file's path, so nothing that uses it follows. Two files of the same folder may not share
  an accessor (`areMixedUp`). A file without an entry is in no folder.
- A sprite's file also holds how it is cut into frames (`SpriteSheet`, set by `set_sprite_sheet`); a change to that,
  whoever made it, regenerates the types (`ProjectChanges.onSpriteSheets`).
- Actor types and texts take only the game module's own sprites and fonts (`gameResourcePaths`, `GameResources`), since
  the generated code looks them up in that module's `Res`.
- `.kubriko/palette.json` is written only through `set_palette`, and absent while it holds no color.
