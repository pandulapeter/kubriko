<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Tesselar in Creator

Working on Tesselar (`~/Projects/Tesselar`) entirely inside Creator, so that nothing in its development needs another tool:
every target played, its own editors inside, and its rendering on the engine's rather than private copies of it. Its gameplay
is already written in Creator by then (`08-tesselar-gameplay.md`), its Kotlin edited there (`06-kotlin-in-creator.md`), and
its tests, version control, and debugging are Creator's (`07-rehearsals.md`, `09-git.md`, `10-debugger.md`). Tesselar is the
advanced reference project: two Kubriko instances, a world authored as regions, its own cuboid model format, a version
catalog, and code in `:gameplay` with `:app:desktop` beside the desktop `:editor:model` and `:editor:region` tools.

**Every item here that changes Tesselar makes that change as part of the item**, never as a follow-up: the item is done only once
Tesselar uses what it added, built and run against a `publishToMavenLocal` of this repository, in commits of its own following that
repository's conventions. The Showcase's `demo-isometric-graphics` keeps Tesselar's drawing rather than diverging from it, since the
flattened Tesselar game replaces it.

## Playing it

Its `:app:web`, `:app:android`, and `app/ios/iosApp` (with the shared `[iOS] Tesselar` scheme) and its four shared IntelliJ run
configurations play from Creator through Entry points (`05-project-upkeep.md`), which tells `:editor:model` and `:editor:region` apart
as tools that run from the Tools menu. Checked by playing each target and running each tool from Creator.

## Its editors inside Creator

**An asset editor extension point:** a project or plugin registers an editor for its own resource type, running with the project's
classes, and Creator shows it in the center for that resource. A library change (in `tool-creator-api`, members added only with
default implementations), released before Creator relies on it. Tesselar's model and region editors are the first editors it hosts,
in place of running them as tools. Hosted, the region editor places the project's Actor types and cast members from the
sidebar as the Scene editor does, and the model editor's models and animations are what a type's Kotlin parent shows, so a
species is made end to end without leaving the window: its model, its behavior, and where it lives.

Scene editing is not planned for Tesselar: its levels are regions, edited in its own region editor.

## Its rendering on the engine's

Tesselar draws its scene into one `TriangleBatch` of its own. Moving it onto the engine's batched looks (`Batched`, `CustomLook`,
atlases) takes three steps, each of which is engine work first where Tesselar's case shows the engine lacks something:

1. **Textured faces in the batch.** They flush the batch and draw one by one today, for two reasons. The batch's texture is the ground
   grain, sampled repeating over unbounded coordinates, so it can't share an atlas page with the face textures; move the grain out of
   the batch's texture (drawn as untextured geometry, or as a pass of its own), then put the face textures on one page with an opaque
   white texel for `TriangleBatch.defaultU`/`defaultV`. And faces are shaded through a `ColorFilter` blending toward the ground mist,
   an added color that vertex colors, which only multiply, cannot carry; draw the mist as an overlay quad in its color at its share
   instead.
2. **The always-visible overlay**, which draws a second time into an offscreen `saveLayer`: give a layer's run a way to draw into an
   offscreen layer of its own (`TriangleBatch`'s `replace` mode composites such a group), or keep the overlay outside the batched
   looks.
3. **Cuboids as looks.** Its geometry follows the camera (orbit, tilt, and zoom are baked into the projection) rather than an engine
   body, so each `VolumetricCuboidRenderer` becomes a `CustomLook` whose revision folds in the camera basis, the shared states, and its
   own animation, and the scene pass keeps only the painter-order refinement, the terrain merge, and the overlay.

Its cuboid, terrain, shadow, water, and weather code stays its own.

## All of its development

The last check, repeated until it passes: an agent does each of these on Tesselar through Creator alone (its UI and its
assistant's tools, headlessly), and anything that sends it to another tool becomes an item of the plan file it belongs to,
done before the check runs again.

- A new species, from its model and animations to its behavior and where the region places it.
- A new side story with its cast, conversations, and beats, tried from each beat, with its rehearsals.
- A change to how something is drawn (a shader's look, the grass, a light), tuned while the game plays.
- A change to a mechanic behind a word (the path search, the car's handling), with its unit tests and a measurement.
- A new settings entry in its Compose UI, with its strings.
- A region painted and populated, and a model's variation added.
- A Kubriko version raise through its version catalog.
- The tests run, a failure read and fixed, the change committed on a branch, pushed, and merged.
- The game played on the desktop, the web, an Android emulator, and an iOS simulator, with a problem found on one of them
  looked into through the debugger.
- Release builds exported for every target.

## Order

Playing it first, then the asset editor extension point, then the rendering steps in order, then the check of all of its
development, once `13-export.md` is done.
