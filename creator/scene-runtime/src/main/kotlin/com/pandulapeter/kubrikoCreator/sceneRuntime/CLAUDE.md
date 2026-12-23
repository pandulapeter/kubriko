<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# sceneRuntime

Runs the project's own Actor classes next to Creator's to draw a Scene. This is Creator's own Scene editor, never a
window of its own and not `tools/scene-editor`.

- It works only when the project's Kubriko version equals Creator's and its Compose and Kotlin are no newer major or
  minor version (`SharedLibraries`, which gates the `androidx.compose` modules holding Compose's runtime too; another
  newer shared library loads with a console warning, and is named as what may be missing once a class doesn't link,
  `isLinkFailure`): the project's classes load into a class loader whose parent is
  Creator's (Kubriko, Compose, and Kotlin shared, so every published Kubriko module a project could use is on Creator's
  classpath through `scene-runtime/build.gradle.kts`; the project's jars are copied and the class files of its folders
  read before anything loads, so a rebuild can replace them while they are in use; a reload reads only the class files
  that changed, `ClassFileCache`), and `SceneView` creates the Actors
  in a Kubriko instance that never runs. Another version gets a notice instead (`SceneEditingState.Unsupported`), and a
  failed build or entry point a notice with Try again (`SceneEditingState.Failed`); both are tried again by themselves
  when the project changes.
- Creating a `SceneView` runs the project's code, so it happens off the main thread, and what that code throws (a
  `NoClassDefFoundError` too) fails the Scene, or leaves the older classes shown as outdated. A load cancelled midway
  closes what it loaded. Loaded classes are counted (`SceneClasses`): the controller holds them for what it loaded and for
  what it shows, and each view for itself, as an older view can stay on screen for good. They are closed a few seconds
  after the last of them let go, on `releaseScope`, which outlives the workspace.
- Compose resources are read through Creator's class loader, which can't see the project's, so `SpriteLoadingEntryPoint`
  swaps in a `SpriteManager` whose `ProjectSpriteLoader` reads sprites from disk, matching resources by ID
  (`drawable:<accessor>`, which is what Compose resources are equal by).
- After each command the Scene is read again (`SceneStore` parses it in the background while the project builds, so the
  first one doesn't parse on the main thread, and once more if it changed during that build) and `ScenePatch` applies only what changed. A changed Actor is created
  again, and Kubriko draws Actors of one layer and drawing order in the order they were added, so `SceneView` also
  creates again the Actors after it in the Scene that share its layer and drawing order, keeping it in its place among
  them (re-adding the same instances could split their removal and addition between batches, disposing them first; 2,000
  test Actors take about 40 ms, off the main thread).
- Hidden layers are left out of drawing by `LayerFilterManager`, since a Manager's layer Modifier is the one way to do
  it without an engine change.
- **Code an agent changed isn't loaded by itself** (`mayLoadChangedCode`): a change then leaves the open Scene on its
  classes as outdated and waiting, a Scene opened meanwhile shows the classes already loaded or, with none, waits
  (`SceneProblem.WAITING_FOR_APPROVAL`), and Reload loads the change without compiling from scratch; Reload's approval
  is for that one load. What an agent changed while the classes were built keeps them from being loaded
  (`SceneClassesBuild.buildAndRead`). They are read while no other build runs, but run only after that, since project
  code that hangs would hold up every build. What `prepare` loads as the project opens isn't asked about.
- Loaded classes are kept across Scenes until a type or a source changes (`markOutdated`), Reload, or the workspace
  closes. A change while a Scene is open builds again in the background, and a change during that build builds once more
  after it rather than cancelling it; the new `SceneView` creates its Actors while the old one is still shown, then
  takes over its camera. A failed build keeps the old classes until a build works.
- Until newer classes are swapped in, Actors of block-built types whose look (`ActorTypeLook`) changed are drawn by
  Creator itself (`PreviewActor`, through the same batched look as their generated class), following the types in
  memory, so a change shows before it is even written, and reading a sprite again once its file changes.
- **An open Scene is ticked only when something changed** (`SceneFrames`), since every tick redraws every Actor: whatever
  changes what the Scene looks like has to be among what `SceneView.drawFrames` follows, or call `requestFrame`. The
  project's Actors hear the pointer and the keyboard here as they do in the game, so input draws a Scene that has any
  listening (`SceneInputFrames`). It ticks without the focus too, since a Scene swapped in while Creator is in the
  background would otherwise draw nothing until it is focused. A project's Manager or shader that moves by itself stands
  still between changes.
