<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Traits and templates

Kubriko's own Traits as settings of an Actor type, and the templates built on them. What gameplay in words needed of them is
done by then: sleeping while far off screen (`03-gameplay-in-words.md`) and the named Actor (`ActorNames`). A Trait
is one more feature `BlockCode` reports, and every addition lands with its command, its files described for the AI (`@Description`), a line in the digest, a tool only by `01-proof-and-foundations.md` → The AI's tools, generator tests, and a case in
the integration test's every-Block types.

## Kubriko Traits

A Traits section in the Actor type editor, each a toggle or a few fields with a sentence about what it does, generated into the
interfaces and overrides the examples write by hand. The plugins they need come and go with them (`PluginManagers`).

Generated Actors stay `Batched` through all of them, so a Scene of many Actors draws in a few native calls on every platform:
whatever changes how an Actor looks (drawing order, layer, the visible toggle, tints, particles as an appearance) becomes a
property of its look, or a new look the library gains for it, never drawing code. The only plain `Visible` is a type that draws
with Kotlin of its own (a drawing Event, whose Kotlin Block gets a `DrawScope`), which ends the run it sits in: the Event's
description says so, the Assistant reaches for it only for what no look can show, and the Scene editor's Actor list marks such
types. `Overlay` HUD pieces draw onto the screen, outside the runs.

| Trait | In Creator |
|---|---|
| `Unique` | "Only one at a time": adding another removes the first. The Scene editor warns when a Scene has two. |
| `Visible` | Drawing order and layer in the appearance, and Blocks that change them; a "visible" toggle each Actor keeps (and a Block to show or hide it); all of them properties of the generated batched look (`core/.../actors/CLAUDE.md`). Clip to bounds only for a type that draws with code of its own, a plain `Visible`, since a look never reaches past its body. |
| `Overlay` | "Draw on the screen": the Actor is drawn in screen space, for HUD pieces that are Actors. |
| `Group` | Compound Actor types: an Actor type made of other Actors placed relative to it (a prefab), added and removed together. |
| `PointerInputAware` | Pointer Events: clicked or touched (this Actor), pressed, released, and moved anywhere. |
| `GamepadInputAware` | Gamepad Events (button pressed and released, sticks) and conditions. |
| `RigidBody` (physics) | A Physics section: shape (from the shape), mass, friction, bounciness, fixed or moving; Blocks for forces and impulses. Collision Events then come from physics. |
| `ParticleEmitter` | Particle effects as an appearance or a Block ("burst of sparks"), with their settings: a burst with a count, speeds, colors, and a lifetime is one Block, where an explosion takes extra Actor types and Kotlin today. |
| `Shader` | Scene effects, as Actors placed in a Scene with the built-in shaders' settings. |
| `Disposable`, `Serializable`, `Editable` | Generated as needed; never shown. |

- `RigidBody`'s and collision's shapes follow every Block that changes size or scale (the masks' sizes change in place, and a
  body's mass follows them), pinned by behavior tests.
- `Group` (prefabs) is designed before it is built: where its children are edited, how a Scene saves one, and what removing a
  child alone does.

## Templates

**Platformer** and **top-down** starters (physics or collision, keyboard and gamepad input), built on the Traits above, and a **village** starter from the Village fixture
(`01-proof-and-foundations.md`): characters with states and routines, a conversation, and a short storyline.
