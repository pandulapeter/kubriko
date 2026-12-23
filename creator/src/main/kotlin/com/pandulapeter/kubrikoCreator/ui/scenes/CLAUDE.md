<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# ui/scenes

The Scene editor's panel, canvas, and inspector. Every edit is a command.

- A Scene file that can't be read opens with `InvalidSceneNotice`, since no command can change it; Actors that couldn't
  be created are marked, and can still be removed.
- Dragging moves an Actor live and dispatches `move_actor` when let go, only for an Actor whose state saves a position
  (`canDragActor`); any other press pans, and a right-click that doesn't drag opens the menu of the Actor under it, or of
  the Scene. Such an Actor with a box has handles (`ActorFrame`, in Kubriko's own
  transform; those of a box too small on the screen to leave its middle free are taken only outside it), resizing it with the opposite edge staying and its pivot kept in proportion, as `set_actor_values` keeps a
  saved one, or rotating it around its pivot, as one `set_actors_values` when let go, which merges only what is
  typed into the inspector, so each drag is an undo step of its own. Moving, resizing, placing, and nudging snap to a grid (`SceneGrid`) whose size and default
  are Creator settings, since they are the user's habit rather than the project's; the header's switch holds for the
  open Scene only, and Alt turns it the other way while a drag lasts; a drag that doesn't snap lands on a tenth of a
  scene unit.
- A placed or duplicated Actor is selected, and so are those the user's undo or redo brings back
  (`CommandExecutor.broughtBack`, which an AI turn's undo leaves alone), since the selection is the editor's own state,
  which no command restores. `SceneSelection` selects them once the Scene shows them, and drops those the next load
  doesn't show (removed again meanwhile) and the Scene settings, so a stale one never takes the selection later. Several
  Actors can be selected; a change to them all (a drag, a nudge, a duplicate, a removal) is one command, a batch one for
  more than one, so it is one undo step. Duplicates are `restore_actors` with the copied states, which carry
  hand-written types' values too.
- The canvas and the Actor list offer the same menu (`sceneActorActions`), for the whole selection when it is opened on a
  selected Actor and otherwise for that one, which it selects. Only Actors are selected together in the list: the Scene
  settings open, and what the Scene gives a Manager type is selected alone.
- Several selected Actors show what they all have (`SharedActorValues`), saying "Mixed" (a dash in half a row) where
  they differ, and a change goes to all of them as one `set_actors_values`. Their names and hand-written values stay
  each one's own, and what the Scene gives a Manager type and the Scene settings never count as Actors there.
- Hiding and locking layers (`SceneLayerFilter`) is the editor's own state, never the Scene's. Hidden or locked layers'
  Actors are left out of picking, box selection, and selecting all, and out of the selection when the filter changes.
- An Actor of a type written by hand shows the values its state keeps besides its body as fields of their kinds
  (`HandWrittenStateFields`), each changed through `SetActorStateValue`, which merges what is typed into one field into
  one undo step; it is internal rather than a tool, since `set_actor_state` already gives the AI the same reach and the
  tool list has a token budget.
- A Marker draws nothing in the game, so the canvas's overlay draws it (`drawSceneMarkers`) at one size with its name,
  over every layer, and a click picks it within a few pixels whatever the zoom (`SceneView.actorIdAt`). It is offered
  last among what can be placed, and its inspector shows only its name and position.
- The Scene's edges, the dimming outside them, the cross at 0, 0, and what the game shows first are the overlay's
  (`SceneEdges`), never Actors. A Scene without settings has no edges of its own, so none are drawn for it, and what the
  game shows is drawn as the window a desktop game opens shows it wherever that depends on the window. An empty Scene
  opens zoomed to show them.
- What replaces a live Scene preview fades in (`fadeInOnChange`) rather than crossfading, which would keep two previews
  running.
- A picture of the Scene is recorded only for the frame after one is asked for, on the thread that draws, since a layer
  recorded every frame would cost every frame and race the capture.
