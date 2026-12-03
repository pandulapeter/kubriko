<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# actors (the Block model and code generation)

- `actors` is the model, `actors.codegen` turns it into Kotlin, `actors.store` reads and writes `.kubriko/`; the model never
  imports the other two (`PackageLayeringTest`), so what both need, such as `GeneratedNames` and `DefinitionPaths`, is model.
- Generated Kotlin compiles for every combination of Events and Blocks (unknown collision targets are left out, Kotlin Blocks
  get their own `run { }` scope inside a function per kind of Event, so a `return` ends only that Event's Blocks, and their
  leading import lines, like Kotlin UI's (`KotlinUi`), become the file's imports; misplaced Blocks and unchosen choices
  become comments) and follows the engine's no-allocation rules.
- A new Block is its `BlockDefinition` subclass, its `BlockKind` entry (every fact that is the same for each Block of the kind,
  such as `onlyIn`, and the `PlacementProblem`s saying why a Manager type or another Event can't have it), and its emission in `BlockCodeGenerator`, which returns its lines with what they need
  (`BlockCode`: the members the class declares, its imports, and the Manager types it reaches), so every lookup, import, and
  Trait of the generated class follows from the code itself. Every `when` over Blocks names each one, so the
  compiler then names every remaining place (references, validation, notation, the editor row, its icon), and
  `theIntegrationProjectUsesEveryBlockAndCondition` fails until `EveryBlockTypes` (whose generated code `GeneratedCodeGoldenTest`
  pins) uses it.
- Every number a Block takes is a `NumberValue` (a number, a random number between two, a number Property's value, an edge
  of the Scene plus an offset, or a random number between two edges), one
  type every field shares rather than a random variant of each Block, so a new kind of number reaches every Block at once
  (`numberValues` reads them, and `withValues` replaces every kind of value). A fixed number stays a bare JSON number, so files only
  change where a value is something else. `NumberValueCode` makes each one operand that allocates nothing, and every random
  number comes from the one `KubrikoWiring.random`, so a test can seed the whole game. A Block reads its numbers while none
  of its own locals is in scope (passing them to a member function, as Move in a direction does, or reading the one number
  first, as Move towards the nearest does), so a Property named like a local is still the Property; the function's name is
  reserved (format version 8, and Move with keys' by format version 11). A direction, a speed, an opacity, a scale, or a time takes no edge, which is a position.
- Every color a Block takes is a `ColorValue` (a color, or a color Property's value), as every number is a `NumberValue`:
  a fixed one stays a bare `"#RRGGBB"`, `ColorValueCode` makes each one `Color` operand (an inline class, so nothing
  allocates), and a deleted Property's becomes its starting color. Kubriko saves a `Color` through `SerializableColor`,
  so a Property kind's saved type can differ from its Kotlin type (`PropertyKind.savedType`). A color has no words, so a
  text's or Log Block's placeholder of one stays as written.
- Every value field of every Block and condition, whatever its kind, is reached through one exhaustive `when`
  (`withValues`, with a `ValueTransform` holding a method per kind), and every reader, replacer, rename, and delete of
  values is built on it, so a new field or a new kind of value is added in one place. A kind that is fixed or a
  Property's (colors, Actor types, texts, toggles, sounds, and music) is read and written through
  `FixedOrPropertySerializer`, and edited through `FixedOrPropertyField`.
- A sound or music Property names a file, as an Actor type reference Property names a type, so a file's renames and deletes
  reach its starting value and the values Scenes save for it too; `GeneratedAudio` skips the empty path such a Property
  holds while it names none, and preloads every one's starting file, while one a Scene or a Block sets later loads as it
  first plays.
- A list Property (`ListCode`) is a read-only Kotlin list that a Block replaces with a changed copy, so reading one allocates
  nothing and a Manager type's texts follow it as any other Property. An item out of range, or of a list that isn't there, reads as
  its kind's default, and numbers are looked for by the registry's own functions, since the list's would box one for each
  look. Only Properties are lists, never parameters or local values, and their fields leave out `@Exposed`, since
  Kubriko's own Scene editor has no field for one. What counts items takes either kind (`PropertyReference.otherKind`).
- A text or toggle a Block sets, or a condition compares with, is a `TextValue` or a `ToggleValue`, so a Property can be
  copied into another or compared with another; a fixed one stays a bare string or boolean, and a deleted Property's
  becomes its starting value.
- The Actor type the Blocks adding an Actor and moving towards the nearest one take is an `ActorTypeValue` (a type by its
  name, still a bare name, or an Actor type reference Property's), so a spawner can keep what it spawns. A Property's
  type is known only while the game runs, so `GeneratedActorTypes` looks it up by name with a `when` over every type
  (`ActorTypeValueCode`), which allocates nothing; the counting condition and collision Events stay fixed, since what
  they need is generated per type, while the distance condition takes either, measuring through the registry
  (`distanceToNearestOf`) with a fixed type's name as a literal, so both go one way. Generated locals that sit beside a Block's values start with an underscore, which no
  Property's name can, so the values still read the Properties without reserving another name.
- An edge is the Scene settings' bounds, or the screen's while there are none, as the edge Event decides. Values read it
  through `GeneratedScenes.edge` and `randomBetweenEdges`, which read the settings once per call, so a Scene that finishes
  loading meanwhile can't mix its bounds with the screen's; the edge Event takes one snapshot in the Actor's own code, so a
  `GeneratedScenes` changed by hand (which Creator stops updating) still compiles for games that use no edge values. Neither
  goes through a nullable `SceneOffset`, which would box every frame. An x takes only horizontal edges and a y only vertical
  ones, and fields of whole numbers take none (they count rather than place). An edge is the Scene's even in an Add an Actor
  placing from this Actor: only the other coordinate is relative.
- Conditions combine with and and or as a condition of their own (`ConditionDefinition.Combined`), so if Blocks and texts
  get it alike; every condition helper recurses into it (`leaves`, `propertyReferences`), and each rule a single
  condition is held to (where it is allowed, a known key, a chance within 0 and 100) holds for every condition it
  combines.
- Flow stays in each Event's flat Block list (if, else, repeat, withActors, and end mark sections), so every Block keeps its plain index
  (`BlockNesting` works out the depths).
- It reads like the examples' hand-written code (`Dynamic`, `Collidable`, and Manager lookups only where needed) and behaves like
  a careful game's (`ActorClassCode`): movement steps at most 33 ms at a time, so a hitch can't move a fast Actor through a thin
  one; the remove Blocks set `isRemoved` at once, which `update`, collisions, and moveTowardsNearest skip until Kubriko removes
  the Actor, so a Brick can't score twice; Dynamic types are `isAlwaysActive`, since a Scene can be larger than the screen; edge
  Events use the bounding box, so pivots, rotation, and scale don't move the edges; collision branches put descendants first.
- Staying inside the Scene is the Actor type's setting (`staysInsideScene`), not what the edge Event does (format version 7 turned
  it on for every type with an edge Event and every member of a family with one, which the base class pushed back, so games
  kept behaving the same). The edge Event runs when an edge starts being reached past (never for where the Actor was added),
  so one that moves on doesn't run it every frame; one that stays inside is pushed back each time, so for it the Event runs on
  every frame it reaches past, as before. The leaving Event runs once the Actor is wholly outside after having been inside,
  so an enemy added off screen flies in first, and never for one that stays inside, even when a frame moves it wholly
  outside before the push. In a family whose members differ in staying inside, the base class asks each Actor through an
  `open val` (`SceneContainment.SOME`). What the classes keep about the bounds (`SceneBoundsCode`) are reserved Property names.
- An Animate Block's value (scale, opacity, color, or position) is a few plain fields per value the type animates, started
  through a function (`AnimateCode`, names in `AnimationNaming`, reserved by format version 10), and stepped in `update` before
  the Events, so one an Event starts shows its start on that frame. Each value has one animation at a time, which the next
  Block of it starts over. The position moves by what its easing added since the frame before, so it adds up with the
  velocity instead of fighting it. A Kubriko class an Actor type may be named after that `BlockTypeNaming` doesn't reserve
  yet, such as `Scale`, is named in full rather than imported, which is why `com` is a reserved Property name: reserving
  a type name would need a migration that renames Actor types.
- Move with keys sets the velocity from the keys held, so it works only every frame (`onlyIn`), and its speed is never
  random, which would change on every frame. Its WASD are the letter keys as Compose names them: on the desktop and
  Android that follows the keyboard layout (on AZERTY, W and A steer where those letters are printed, away from the usual cluster), while the web
  (`KeyboardEvent.code`) and iOS (`GCKeyboard`) read the physical keys, so the keyboard plugin decides, not the Block.
- A Manager type's actorAdded and actorRemoved Events are told by the Actors (`ActorWatch`, which both generators read,
  so they agree): `onAdded` and `onRemoved` call the Manager's notify function, which only counts in an atomic array,
  since Kubriko calls them on a thread of its own, and the Manager's `onUpdate` runs the Event once per count (so never
  while paused or in the Scene editor). Removed means removed in any way while its Scene plays, never by a Scene change's
  `removeAll`, which would end every level with "all Bricks are gone": `GeneratedScenes` counts its Scene changes, and an
  Actor compares the count with the one it saw when it was added (`sceneChangesWhenAdded`), since its `onRemoved` comes
  long after the change was asked for. Added includes the Actors a Scene starts with, as GameMaker's create event does. The actorCount condition reads a count `GeneratedScenes` keeps per counted Actor type
  (`ActorCountCode`), so it costs the same however many Actors check it: an Actor adds itself in `onAdded` and takes
  itself away once a Block marks it removed (the `isRemoved` setter) or Kubriko removes it, whichever is first, through a
  guard (`ActorCountGuard`), since the two run on different threads. So in an actorRemoved Event the last Brick counts
  0, and in an actorAdded Event the Actor is counted. The atomics are named in full (importing them would make their
  names reserved type names), which is why `kotlin` is a reserved Property name of Manager types; format version 12
  reserves it with the Managers' counters, `sceneChangesWhenAdded`, and `actorCountGuard`.
- A Manager type's texts are drawn by `ManagerUiCode`. A text shown only while a condition holds (`shownWhen`) takes only
  conditions on Properties, whose numbers are fixed or Properties too (`ScreenTextDefinition.isShownWhenAllowed`), since
  the `Composable` follows Compose state and nothing else: a random number would change at every recomposition, and an
  edge or a count isn't state. Deleting what such a condition checks removes the text, as it removes an if Block with its
  section, unless the condition is an or still meaning something without it, which drops only that part
  (`ConditionDefinition.without`). The font classes are named in full rather than imported, like `Scale`, since reserving
  their names would need a migration renaming types. A text drawn in a font file keeps its family too, which draws it while the game has
  no such file (looked up through `Res.allFontResources`, as sprites are, so a deleted file breaks no build); since loading
  a font resource is `@Composable`, the Composable makes that style itself, in a `remember` keyed by the loaded font, with
  locals starting with an underscore, which no Property's name can. A Manager type's hand-written Composable (`composable`, `ManagerComposables`)
  is drawn last, called with the Manager and the insets, and imported under the alias `_Composable`, so neither a Property
  nor a type of the project hides it or clashes with it.
- Keys reach a type in two ways (`KeyEventCode`): Kubriko tells a `KeyboardInputAware` about each key pressed and let go,
  which the pressed and released Events dispatch by key, while a held key is asked about in `update` (or a Manager's
  `onUpdate`), so a type with only held keys needs no Trait and, like every frame, never runs while paused. The removed
  Event runs from the setter of `isRemoved`, the first time a Block sets it, on that Block's thread and before Kubriko
  removes the Actor, so its Blocks can still use where it is; a Scene change's `removeAll` sets nothing, so it never runs
  for that.
- What isn't generated needs no plugin: `GeneratedCode` decides which Events and Blocks get code, and both generators,
  `PluginUse`, and `PluginManagers` ask it, so a Block left as a comment (or in an Event left out) adds no plugin.
- Property names the format raises reserved only for what generated Actor classes declare (`look`, the animation's and
  the Animate Block's members, `opacity`, and the movement functions) are free in Manager types
  (`PropertyNaming.validate` takes the kind), so their migrations rename only Actor types' Properties.
- Timers are two `Long` fields each, counted down in `update`, rather than Kubriko's `Timer`, whose duration is fixed, so starting
  one never allocates; no Property may end like those fields. Manager Properties are Compose state (`mutableFloatStateOf` for
  numbers, so nothing boxes).
- `BlockScope` serves the generator, validation, and the editor. A Manager type is reached through a field named after it
  with `Manager` after it (`BlockScope.managerField`), so no Property may end with `Manager` and no Manager type may be called
  `Viewport`, `KeyboardInput`, or `Sprite`.
- Parent Actor types are real Kotlin inheritance (`ActorFamilyCodeGenerator`): the family's topmost type gets an abstract
  `<Name>Base` with each Event as an `open` hook, and every type a final class that keeps its state and holds its look, since
  Kubriko registers saveable types as `T : Editable<T>`, which a subclass can't implement again. Names ending in `Base` are
  reserved. The topmost type's base class is written by the same `ActorClassEmitter` as a type without a family, so the two
  can't drift, and each generated file imports only what its own classes use. A regeneration builds each family's scopes and
  features once (`GeneratedFamilies`), since every member's file needs all of them, so a wide family costs its size rather than its square.
- `composeKeys` has one entry per Compose `Key` constant, so Creator stops compiling rather than generating code that doesn't
  when Compose drops one.
- `KubrikoWiring.createManagers` creates only the plugin Managers the game uses (`PluginManagers`), so a game that doesn't use a
  plugin doesn't depend on it. Manager types' Events don't run in the Scene editor, and neither does an Actor type's added
  Event (`isInSceneEditor`), since the editor adds a changed Actor again, which would run its Blocks each time (a spawner
  leaving another Actor behind on every change). A Manager with key Events adds itself as an
  Actor, and `GeneratedScenes` adds it back after each Scene's `removeAll`. Key presses arrive while paused, so Actors' key
  pressed Events return early then and Managers' still run, so a key can resume the game; released Events run while paused
  too, so what a press started ends (Kubriko reports a held key released when the game loses the focus too). An Actor
  pairs each release with a press it heard while the game ran (`KeyEventCode.appendPairedKeyDispatches`), so the Scene
  editor, whose game never runs, hears none. `GeneratedScenes`
  ignores a request for the Scene it is already loading, so goToScene every frame doesn't restart the load forever.
- The camera Blocks reach `GeneratedScenes` too (`CameraCode`), rather than a Manager of their own, so they reserve no new
  names. Blocks run on the game's thread and, in an added Event, on Kubriko's, where a removed Actor also stops the camera
  following it, so the camera's state changes only under one short lock. An Actor with camera Blocks is a
  `GeneratedScenes.CameraFollower`, passing itself, whose Scene stamp only it writes and sets to `NOT_IN_SCENE` before it
  lets the camera go, so neither an old Scene's Actor still updating nor a removed one moves the camera again; a new
  Scene is counted under the same lock, which stops the following and the shake. A shake holds
  still while the game isn't running while following goes on only as long as the Actor moves (Actors may be told to keep
  updating then, and a game may move the camera itself during a pause), a shake shakes around wherever something else moved
  the camera, and the zoom is the viewport's own, kept across Scenes until another Zoom the camera Block or a Scene fitting
  the view, which shows its whole bounds; a Scene's settings are added before its other Actors, so its fit comes before
  their added Events. `GeneratedScenes` keeps the view's aspect ratio from before a
  Scene fitted it (`fitsView`), which a Scene that doesn't fit the view gives back; a Scene's settings may be added before
  the last Scene's are removed, so an ending Scene unfits the view only while its settings are still the current ones.
- The size and scale Blocks call functions of the Actor's class (`SizeCode`) whose names, and the fields they keep, start
  with an underscore, which no Property's can, so they reserve no names. Set the size keeps the pivot at the same fraction
  of the size, so an Actor grows around its middle or its sprite's origin; Change the scale adds to each axis, so a placed
  Actor keeps its proportions. The collision mask follows the size and the scale in the update (`appendCollisionMaskUpdate`:
  a box's or an oval's rotation and `size`, a circle's `radius`, all changed in place, since the collision plugin's grids
  hold the mask), so a
  collidable Actor whose Blocks may change either (a Kotlin Block too) is Dynamic even if nothing else makes it so. A box's or
  oval's size is followed only where it can change (`followsMaskSize`), and on a Kubriko older than 0.9.0, which can't
  resize a mask in place, only for the size and scale Blocks (`SizeCode.hasResizableMasks`), so such a project still builds.
- `GeneratedAudio` exists only while the game plays audio. It starts music on the next frame, since the music player exists only
  once the viewport is composed, and resumes it when the game is focused again, since `MusicManager` doesn't. A
  volume is a percent on the Block and a fraction in the call, left out at 100 so games using none generate what they
  did before (and a `GeneratedAudio` changed by hand still compiles), and `GeneratedAudio`'s `playSound` takes a volume
  unless the project's Kubriko predates it (0.8.0) and no Block plays a sound at less than full volume
  (`AudioCodeGenerator.takesSoundVolume`), so such a game still builds while hand-written code calling it with a volume
  keeps compiling elsewhere; the music's is set only when it changes, so playing
  it every frame allocates nothing, and a Scene's music plays at full volume.
- Generated Actor types are `Batched`, so the engine draws runs of them in one call: each final class's `look` (its shape in
  its color, or its sprite) is a property whose getter brings it up to date with the Actor (the color, the sprite's region)
  whenever Kubriko reads it, so a color set by a Kotlin Block or the Scene editor shows without a hook in every setter, and a
  family's base class needn't know its children's looks. Every appearance feature (tinting a sprite, and those to come:
  drawing order, layer, the visible toggle) is a property of the look; every Actor's `opacity` (a `Float`
  the opacity Blocks set, reserved by format version 9 and never saved, so each Actor starts opaque) is applied on top of
  its color by the look, to a sprite that isn't tinted too. It isn't the color's alpha, which Compose keeps in 1/255
  steps, so a fade by small steps would be lost, and a translucent color on an untinted sprite would start to show in
  existing games; Set the color keeps the color's alpha. The Scene settings are `Batched` too (a `RectangleLook` in the
  background color), so a game draws nothing through a `DrawScope` of its own. A circle fills a body that isn't square as an
  ellipse (`EllipseLook`), as an unevenly scaled one always looked, and collides as one (`CollisionMaskCode`): a round
  type that isn't square, or that its own or inherited size Blocks or Kotlin may stretch (each family member decides for
  itself), has an oval mask, and a square one picks the oval per Actor as it is created, only for one placed stretched,
  so most round Actors keep the exact, cheaper circle; one that picked the circle stays one if another type's Kotlin
  stretches it later. The oval
  is named in full, since an Actor type may be called `EllipseCollisionMask`, and a Kubriko before 0.9.0, which has none,
  keeps every round Actor a circle as wide as its body unless a Set the size Block needs an oval anyway (the scale Blocks
  keep it round, so they don't). `look` is a reserved Property name (format
  version 3 renamed existing ones), and so are the animation's members (format version 4, through the same
  `ReservedPropertyMigration`). `PreviewActor` builds the same look classes, so the Scene editor's preview and the game
  match.
- Every Actor type's sprite is a region of one atlas that `GeneratedSprites` declares (`SpriteManager.loadAtlas`, which splits
  it into pages when it doesn't fit), loaded in the Scene editor too (through Creator's `SpriteManager`), so sprites draw
  nothing until all of them are loaded. A sprite sheet joins it whole (`AnimatedSprite.fromAtlas`). The generated code relies
  on the library's batched API, which is why opted-in projects are raised to Creator's own Kubriko version.
- How a sprite is cut into frames is the sprite's, not a type's (`SpriteSheet`, in its `.kubriko/sprites` file), so
  `BlockTypeStore` reads the sheets at every regeneration and counts them in what it compares, and a change to one
  regenerates every type drawn as that sprite. A type drawn as a sheet is `Dynamic`, its update stepping the frames before
  any Event, so a Set the frame Block shows exactly that frame. In a family the base class runs every member's Blocks but
  only a member's final class knows its sprite, so the base class (of any family with a member drawn as a sheet) declares
  the speed and looping fields and `open` no-op hooks (`setFrame`, `stepAnimation`) that such a member overrides; the
  animation Blocks become a comment in a type (or family) with no sheet. A sheet's origin is the type's, not each Actor's:
  the final class sets the body's pivot from it as it is created, so every Actor, placed or added, follows the origin and
  its own size (Creator never sets a pivot by hand, and resizing an Actor puts its saved pivot back in the middle).
- Sprites are found through `Res.allDrawableResources[accessor]` rather than their accessor, so a deleted image doesn't break the
  build; images in qualified folders aren't offered, since the sprite plugin doesn't scale them back.
- An Actor type converted to code (`ConvertedTypes`) gets no class and no entry in `GeneratedActorTypes`, and other types'
  Blocks can't name it, but `PluginManagers` and `GeneratedFamilies` are worked out with it among the types, so the
  sprites, sounds, plugins' Managers, collidable types, and counts its class uses are still generated.
- `BlockTypeStore` writes only files whose code changed, never writes over a generated file changed by hand, and deletes the
  generated files of types that no longer exist unless they were changed by hand; the console names both.
- A custom Block is an Event (`EventType.CUSTOM_BLOCK`, with its `name`, `description`, and `parameters`) rather than a
  model of its own, so every walker of a type's Events (references, renames, deletes, the Block commands, undo, the
  editor) reaches its Blocks unchanged. Its code is a function named after it (`EventFunctions`), public on a Manager
  type, whose other types call it through the Manager's field, so its name may be no member the generated classes have
  or inherit, nor start with what their hooks and Kotlin's accessors start with (`CustomBlockNaming`). Its parameters
  are Properties to its Blocks (`BlockScope.forEvent` puts them first, as a Kotlin parameter hides a property of its
  name), so no parameter is named like a Property of the type's family and no Property like a parameter; one its Blocks
  set becomes a local `var`. A family's base class declares each custom Block's function once, so every custom Block of
  one name in a family takes the same parameters; a child's replaces its parent's, and Run the parent's Event calls
  `super`. A call that could run the custom Block it is in again is refused (`CustomBlockCalls`, which knows a custom
  Block by its owner, so a child's replacement counts as its parent's), and a call gives each parameter it leaves out
  its starting value, so calls made before a parameter was added still compile.
- How a custom Block reads (its sentence, palette category, and icon) is the editor's and the AI's alone and never reaches
  the generated code. The sentence's placeholders are `PropertyPlaceholders`' own, so a parameter's rename and removal
  follow it as they follow a Log Block's; one naming no parameter (a file edited by hand) shows as written. A category is
  a `PaletteCategory` ID or a name of the project's own, stored in the spelling the project already uses
  (`CustomBlockCategories.canonicalOf`), so one category is never two tabs.
- A custom Block's result (`EventDefinition.result`) makes its function return a value, ended by a Result Block of its
  kind (any other is a comment) or by its kind's default, which the function ends with unless its last Block, outside
  every section, returns. Number and text values and a condition (`NumberValue.Result`, `TextValue.Result`,
  `ConditionDefinition.Result`) call it with arguments, as a call Block does, so every call shares one shape
  (`CallsCustomBlock`): `withValues` reaches the values inside a call's arguments, and `customBlockCalls` and
  `withCustomBlockCalls` reach every call of a Block however deep, which recursion checks, renames, argument edits, and
  deletes all go through. A value reading a result the custom Block doesn't give reads its default. A text's condition
  can't read one, since it isn't Compose state.
- An Event's local values (`EventDefinition.locals`) are what its Blocks read and change as they do Properties, as a
  custom Block's parameters are (`BlockScope.forEvent`, `withOwnValueRenamed`, `withOwnValueRemoved`), so no Property of
  the type's family may share a name with one either way. Each Event with any runs its Blocks in a `run { }` that declares
  them first, since several Events of one kind share one function, and local values of one name in two of them would
  otherwise clash.
- A custom Block written in Kotlin (`kotlinBody`) is an extension function of its type's generated class in the project's
  own `blocks` package (`KotlinBodies`), which the class doesn't declare, so every call, imported by name, reaches it; a
  family's custom Blocks can't be, since an extension can't be overridden. Code generators name its import without the
  package (`KotlinBodies.importOf`), which the file writers resolve. Its signature follows the custom Block through
  `changeCustomBlock`, rewriting only the declaration, and a file that no longer declares it so is left to the user.
- The project's shared custom Blocks (`ProjectCustomBlocks`, `.kubriko/blocks/<name>.json`) are generated into every
  Actor type that calls one, directly or through another, as if it declared it (`mergedInto`, which every regeneration
  goes through), unless the type declares or inherits one of the name; so their Blocks reach what the calling class has,
  and see only what every Actor type has. Commands reach them through a stand-in Actor type named `project`
  (`standIn`), which `BlockTypes.get` and `put` resolve and only the Event, Block, and custom Block commands accept;
  `customBlockOwnerOf` and `customBlockCallersOf` resolve to it when the stand-in is among the types
  (`withStandIn`), which is how references and cleanup reach their calls. Their order is the stand-in's Event order,
  which a reload keeps, since Event indices address them. Timers and Kotlin bodies aren't allowed in them yet.
- Custom Events (`CustomEventDefinition`, `.kubriko/events/<Name>.json`, project-wide like the shared custom Blocks)
  are sent by a Send Block and received by a `customEvent` Event, on any type. Their parameters are the custom Blocks'
  parameter model, read by the receiving Event's Blocks as Properties (`BlockScope.forEvent`, as a custom Block's are), and
  one sent by an Actor reaches it as `other`. `GeneratedScenes` delivers each through a function of its own
  (`CustomEventDelivery`) calling every receiver's handler directly, Managers first in registration order, then the
  Actors in the Scene's order, by index, so a send allocates nothing and runs its receivers before the Block after it.
  Generated games tick from Compose's frames, on the thread key and pointer events arrive on, so only an Actor's added
  Event, which Kubriko runs on its own thread, sends for the next frame (`CustomEvents.isSentNextFrame`), through a queue
  of primitive arrays per custom Event, under a spinning lock held only to copy a send in or out, grown only while it
  fills. A custom Block such an Event runs, directly or through others, is one function for every caller and can't wait,
  so the commands refuse a Send in it (`CustomEventGraph.isRunOffTheFrame`). A custom Event whose receivers would send it again at once, directly or through others and custom Blocks
  (`CustomEventGraph`), is refused by the commands, since it would never end; a queued Send can't loop. A family's base
  class declares each handler `open`, so a child overrides it and calls `super` as its other Events do.
- The other Actor is `other` wherever there is one: in a collision Event, in one receiving a custom Event with a sender, and in
  a withActors section, whose own hides the Event's. So what a Block may reach depends on where it is, and everything that
  judges one Block takes its own scope (`BlockScope.scopesOf`), never the Event's. Its Properties are named by the Actor type
  in the field that otherwise names a Manager type, since the two never share a name: one the other Actor only may be
  (a child's) is checked first, a value reads as its kind's default and a change or condition does nothing while it isn't.
- The Blocks that move or draw an Actor (`ActingBlock`) take the other Actor instead (`onOther`), a Manager type only that, so where
  one may be depends on the Block (`BlockDefinition.isAvailableIn`), not its kind alone. They reach it through the generated
  interface `GeneratedOtherActor`, which only the classes some Block of the project acts on implement (`ActedOnTypes`), so a class
  nothing moves doesn't start updating, and one changed by hand or converted to code before it was acted on still compiles,
  and is left as it is.
- An Actor's name (`ActorNames`) is saved like a text Property, but is none of the type's, so no Block sets it. Only the final
  classes have it, through the generated interface `GeneratedNamedActor`, so a family with a class changed by hand before names
  existed still compiles. It isn't the engine's `Identifiable`, whose `name` would take that name from Properties and which
  gives every unnamed Actor a random one. Blocks name it as text, since several Actors may share one, so renaming an Actor
  changes no Block; `HealthChecks` reports a name nobody has.
- addActor gives the new Actor's Properties values as arguments (`AddActorCode`), only for a type it names, since a type read
  from a Property isn't known before the game runs. They are set before the Actor is added, and read in the scope of the Actor
  adding it. An argument is a use of the other type's Property: renaming it follows, and deleting it drops the argument alone.
