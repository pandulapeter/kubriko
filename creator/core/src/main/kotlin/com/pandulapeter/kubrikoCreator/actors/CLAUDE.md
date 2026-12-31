<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# actors (the Block model)

Actor types, Manager types, and the Events, Blocks, conditions, and values in them. `actors.codegen` turns it into
Kotlin and `actors.store` reads and writes `.kubriko/`; the model never imports either, so what both need
(`GeneratedNames`, `DefinitionPaths`) is model.

## The project as one value

- **What reads more than one part of the project reads them from one `ProjectModel`** (`BlockTypes.model`), taken once: the
  flows of its parts follow one after the other, so reading two of them off the main thread, or in a collector of one, may
  mix two moments. A project as a change would leave it is another model (`withType`, `withTypes`).
- What several readers work out from the whole project (the family, what calls what) is a lazy of the model, so it costs a
  change nothing until something asks, and can't go stale. What changes without the types (the Scenes, the audio files)
  isn't in it.
- No command's input, cache, or `remember` keeps a model: it holds every type, and is another one after each letter typed.
  The type editor keeps what it reads only as long as the types' outlines stay the same instead (`TypeEditorContextCache`).

## Blocks and Events

- **A new Block** is its `BlockDefinition` subclass, its `BlockKind` entry (every fact that is the same for each Block
  of the kind, such as `onlyIn` and the `PlacementProblem`s), and its emission in `BlockCodeGenerator`. The compiler
  then names every remaining place, `BlockFactsTest` fails until it says what an `else` answers for the others, and
  `EveryBlockTypesTest` until `EveryBlockTypes` uses it (`GeneratedCodeGoldenTest` pins its code), or a new kind of value.
- **What does something over frames is played too:** a Block, condition, value, or Event whose code does lands with a
  test that runs it (`scene-runtime`'s `sceneRuntime/played`), since its golden text can't show it a frame late.
- A `when` names every Block only where each needs an answer of its own. What concerns a few asks an interface they
  implement (`PropertyBlock`, `TimerBlock`, `ActingBlock`) or ends in `else`, so a new Block never joins a list of those
  nothing happens for.
- Flow stays in each Event's flat Block list (if, else, repeat, withActors, and end mark sections), so every Block keeps
  its plain index.
- Conditions combine as a condition of their own (`ConditionDefinition.Combined`): every helper recurses into it, and
  each rule a single condition is held to holds for every condition it combines.
- **An if Block may check only every so often** (`checkCadenceOf`), keeping its answer in between, so only in an everyFrame Event and
  outside the sections that run several times, where one answer would serve several Actors or rounds. So may one run its
  Blocks only as its condition becomes true (`whenBecomesTrue`, "When hp is 0 or less"), which keeps its answer the same
  way, comparing with the last time it ran: a Block rather than an Event, so every rename and delete reaching conditions
  reaches it, and a section around it says when it watches.
- Move with keys' speed is never random, which would change on every frame. Whether its WASD follow the keyboard's
  layout is the keyboard plugin's doing.
- **What a Block may reach depends on where it is**, so everything that judges one Block takes its own scope
  (`BlockScope.scopesOf`), never the Event's: the other Actor is there in a collision Event, in one receiving a custom
  Event with a sender, and in a withActors section, whose own hides the Event's. Its Properties are named by the Actor
  type in the field that otherwise names a Manager type, since the two never share a name.
- **The Blocks moving the Actor in relation to a place** (`MovingBlock`) take time, so they work only in routines, and only
  an Actor type has them: they share one movement step, so a new one costs one emission. Those keeping a distance
  (`KeepingDistance`), wandering, and patrolling are behaviors, not trips: they never end on their own, the first two only
  once the Actor their place is gets removed. A patrol takes several places (`Patrol`), the rest one (`ToPlace`). Whether
  the Actor one went after was gone as it ended (`LostActor`) is a condition rather than a branch of the Block, so it is
  read wherever conditions are.
- The Blocks that move or draw an Actor (`ActingBlock`) may take the other Actor instead (`onOther`), a Manager type
  only that, so where one may be depends on the Block (`BlockDefinition.isAvailableIn`), not its kind alone.

## Values

- **Every value a Block takes is a value type, never a raw field**: `NumberValue`, `ColorValue`, `TextValue`,
  `ToggleValue`, `ActorTypeValue`, and the like, so a new kind of value reaches every Block at once. A fixed one stays
  bare JSON, so files only change where a value is something else. A switch of how a Block works (`onOther`,
  `removesActor`, `whenBecomesTrue`) stays a plain Boolean, since it decides what code is generated.
  The Actor type counted, collided with, sent to, or run for (withActors) stays a plain name, since its code is
  generated per type.
- Every value field is reached through one exhaustive `when` (`withValues`, with a `ValueTransform`), on which every
  reader, replacer, rename, and delete is built, so a new field is added in one place. A kind that is fixed or a
  Property's goes through `FixedOrPropertySerializer`.
- Which numbers a field takes (its limits, whole ones, and edges) is its `NumberRole`, which `withValues` hands on with the
  number: the editor's fields, the commands, and a delete all ask it, so none of them keeps a list of fields. An edge is the Scene's even in an Add an Actor placing from this Actor: only the other coordinate
  is relative.
- A Property kind's saved type can differ from its Kotlin type (`PropertyKind.savedType`). A color has no words, so a
  text's placeholder of one stays as written.
- A sound or music Property names a file, as an Actor type reference names a type, so renames and deletes reach its
  starting value and the values Scenes save.
- **What an Actor senses** (`NumberValue.Sensing`: the distance or direction to the nearest Actor of a type or to the
  other Actor, and how many of a type are near) is measured from the Actor's position, so only Actor types have it. It
  names its type by a plain name, as a count does, and a deleted type leaves it unchosen rather than fixed, since no
  number stands in for an Actor. Every number is a condition through `Compare`, so a new kind of number needs no
  condition of its own. What an Actor can see (`CanSee`) is a condition about the type it looks for, which deleting
  takes the check with it as for a distance, while a type whose Actors block its sight is only dropped from the list.
- **A place** (`PlaceValue`: a point, where the Actor started, the other Actor, or the nearest Actor of a type) is one value
  type every place field shares, its point's numbers reached through `withValues` as any number is. Its nearest names its
  type by a plain name, as sensing does, and a deleted type leaves it unchosen, since no point stands in for an Actor. A
  word's `SceneOffset` parameter takes one (`PropertyKind.PLACE`, which no Property or file parameter is), so a call has
  every place a moving Block has, and a Manager type, which isn't in a Scene, only a point and the other Actor. A Marker
  (`PlaceValue.Marker`) is a named point Scenes place (`SceneMarker`), named by a text value as With Actors names Actors,
  so, like an Actor's name, it follows no rename.
- Only Properties are lists, never parameters or local values. What counts items takes either kind
  (`PropertyReference.otherKind`).
- Only an addActor naming a type gives the new Actor's Properties values, since a type read from a Property isn't known
  before the game runs. Such an argument is a use of the other type's Property: a rename follows, and a delete drops the
  argument alone.

## Interacting

- **One Actor type interacts** (`Interactor`, by a key and optionally a gamepad button), its children inheriting it
  (`ActorTypeFamily.interactorType`), so the other Actor of every interaction Event is of one known type. What an Actor
  offers is Offer Blocks in its Offer an interaction Event rather than a type-level condition, so every if, rename, and
  delete reaching Blocks reaches it; the first Offer reached decides. Only the type that interacts reads the prompt it is
  offered (`TextValue.Offered`), which a Set text Block hands a Manager type's text, since texts follow only Compose state.

## Names

- Every place that names something of the project's declares it once, as a `NameUse` in `withNames`: a field of a Block's own
  in `BlockNames.kt`, a condition's or a value's there too, and a type's or an Event's in `TypeNames.kt`. Kotlin code names
  things outside it (`KotlinIdentifiers`), and what of it is code, a comment, or a string is only ever told by `KotlinScanner`.
- Names reserved only for what Actor classes declare are free in Manager types (`PropertyNaming.validate` takes the
  kind). No Property may end with `Manager` or like a Timer's fields, no type's name in `Base`, and no Manager type is
  called `Viewport`, `KeyboardInput`, or `Sprite`.
- Every name that becomes a file or a folder refuses what Windows keeps for devices (`NameFlaw.isReservedOnWindows`),
  custom Blocks included, since a project's own are files; names that never become files (Properties, states, Timers)
  don't. The type store still loads such a type, so only a new name or a rename is refused.
- An Actor's name (`ActorNames`) is none of its type's Properties, so no Block sets it, and several Actors may share
  one, so renaming an Actor changes no Block. It isn't the engine's `Identifiable`, whose `name` would take that name
  from Properties and which gives unnamed Actors a random one.

## Families

- Read how an Actor type looks through `ActorTypeFamily.appearanceOf`: what its definition leaves null is its parent's.
- A parent is deleted by copying what it gives its children into them (`withoutParent`), its Blocks in place of those running
  its Event. A child whose Event would then do something else keeps the parent from being deleted.

## The cast

- **A member of the cast** (`CastMemberDefinition`) is one Actor of a type, named wherever a Block names Actor types: members
  and types share one namespace, so a field is still a plain name, and `ActorTypeFamily` says which of the two it is. What is
  about several Actors, or about a class, never takes one: a count, what blocks a sight, a carried Actor, a parent, who
  interacts, and the Actor type of an Event.
- One that isn't here makes a Block naming it do nothing and a condition false, never an error: that is part of the story, and
  `CastCheck` tells the cases apart.
- Its own values of Properties win over its type's and a Scene's, wherever its Actor is made, so nothing stores them twice.

## States

- An Actor type's states are a list whose first is where its Actors start, the family line's ancestors' first
  (`ActorTypeFamily.statesOf`). A state is known by its name across the family, as a Timer is, so types declaring the
  same name (children given a deleted parent's states) declare one state, but no two names of a family differ only in
  capital letters.
- An Event's `state` names the state it is about (started, ended) or limits it to one; it is part of its trigger, so a
  child's Event limited to a state replaces only the parent's limited the same way. A missing or unknown state leaves
  the Event ungenerated rather than running in every state.
- States that surely switch to each other as they start, without an if or anything else that may end it, are reported by
  the health checks (`EndlessStates`), never refused, since taking an if away on the way to another edit makes them too.
- **A state may carry an Actor** (`CarriedActor`, kept by the family's topmost type declaring the state, read through
  `ActorTypeFamily.carriedActorsOf`): it is the other Actor of the Events about or limited to it, unless the Event has
  its own (a collision keeps the one it hit), so every other-Actor Block works there. A Switch to Block hands it the
  other Actor, so it needs one of the type. It is never the state Actors start in, which carries nothing; only a file
  edited by hand makes one, which the health checks report.
- **A check of the other Actor's state** names the Actor type it has to be of (`InState.actorType`), whose family line's
  states it offers, so a state's renames and deletes reach every type, not only its family. A number
  reading the time in a state (`NumberValue.TimeInState`) names it the same way, and reads 0 for one of another type.
- **A routine** (`EventType.STATE_ROUTINE`) is about its state, as the started and ended Events are, and a type has one per
  state (`validateOneRoutinePerState`; code is generated for the first alone). The Blocks that
  take time (`TimeBlock`) work only in one, never in its With Actors sections, which go through their Actors in one
  frame, and Run the parent's Event never does, since a child's routine replaces its parent's whole.
- **A named routine** (`EventType.ROUTINE`, Actor and Manager types alike) is known by its name across the family, as a
  Timer is, but exists only while its Event does, so removing the last one (or its type) leaves the Start and Stop
  routine Blocks naming it unchosen (`unchoosingGoneRoutines`) rather than naming nothing. A Block reaches the routines
  of its type's line only (`routineHoldersOf`), never a sibling's, which none of its Actors runs. Project custom Blocks
  take neither Block, as they take no Timer.
- **A custom Block takes time** when it holds a Block that does, or calls one of its own type that does
  (`customBlocksTakingTime`, by name across the family): it is then a routine its callers wait for, so only routines and
  such custom Blocks of its own type may call it, and it has no result or Run the parent's Event. Adding a Block that would
  make one take time is refused while a call of it couldn't wait (`callUnableToWaitFor`), from another type or Kotlin too.
  A shared one takes time the same way, in every Actor type calling it (`BlockScope.sharedTakingTime`), so a call in any
  family can refuse the Block.
  A project's own word takes time when it names a step beside it (`KotlinWord.step`), which the reader requires to be
  there; which words do is the project's (`BlockScope.timeWords`), not each type's, so a family agrees on its custom Blocks.
- **Rules** are the Switch to Blocks of Decide the state Events (`EventType.DECIDE_STATE`), ordinary Blocks so every if,
  withActors, and condition works in them: read in order, the first reached decides. A state switched to elsewhere holds
  until a rule above its first rule fires (one no rule names, above the first rule outside every section) or a rule
  naming it is reached, so a Block's switch isn't undone on the next frame. A child's Events of a group of rules replace
  its parent's of that group, Run the parent's Event among them standing for the parent's rules of the group, and a
  family's groups are read in the order of `ActorTypeFamily.ruleGroupsOf`, which deleting a parent keeps. A rule's minimum time (`minimumSeconds`) means nothing outside one, where the editor
  doesn't show it.
- **Moving a rule never changes what it checks** (`RuleList`): it takes the sections holding only it and stays in the
  others and in its group, going before or after the section holding its target at its own level, only where the target
  starts or ends that section, so the list it is shown in never offers a place that would split one.

## Custom Blocks and custom Events

- **A custom Block is an Event** (`EventType.CUSTOM_BLOCK`) rather than a model of its own, so every walker of a type's
  Events reaches its Blocks.
- Its parameters, a custom Event's, and an Event's local values are Properties to its Blocks (`BlockScope.forEvent`), so
  none shares a name with a Property of the type's family either way. Every custom Block of one name in a family takes
  the same parameters.
- A call that could run the custom Block it is in again is refused (`CustomBlockCalls`), and a call gives each parameter
  it leaves out its starting value.
- How it reads (sentence, category, and icon) never reaches the generated code. A category is stored in the spelling the
  project already uses (`CustomBlockCategories.canonicalOf`), so one category is never two tabs.
- Values and conditions reading a result share one shape with the call Block (`CallsCustomBlock`), so `customBlockCalls`
  and `withCustomBlockCalls` reach every call however deep. A value reading a result that isn't there reads its default,
  and a text's condition can't read one, since it isn't Compose state.
- **Turning Blocks into a custom Block and back** (`BlockExtraction`, `CallInlining`) never changes what the game does: a run
  that couldn't stand alone is refused (`BlockRun`), one found elsewhere is replaced only where every value that is no
  parameter is the same, and a value that is worked out is worked out once before the Blocks that come back.
- **A custom Block given another Actor** (`otherActorType`) has it as its other Actor, and only the calls whose own always is
  one hand it on (`BlockScope.hasOtherFor`). It can't take time, since the Actor may be gone by the next frame, nor be written in Kotlin.
- A family's custom Blocks can't be written in Kotlin (`KotlinBodies`), since an extension can't be overridden.
- **What a project keeps in one file per name** is of a `DefinitionKind`, whose facts the store, the watcher, and the
  file guide read, so a new kind is stated once, in `DefinitionKinds`. Where the compiler can't ask for it (the
  commands' `targetOf`, the digest, and the guide's README), a `DefinitionKindsTest` fails. What follows a rename, and what
  puts it back, goes through every kind (`ProjectModel.definitionsBesideTypes`), never through one by name: a kind left out
  of an undo keeps naming what is no longer there.
- **Shared ones** (`ProjectCustomBlocks`) are generated into every Actor type calling one, so they see only what every
  Actor type has. Commands reach them through a stand-in type named `project` (`standIn`), which `BlockTypes.get` and
  `put` resolve and only the Event, Block, and custom Block commands accept; `typesWithStandIns` is how references and cleanup
  reach their calls. A reload keeps their order, since Event indices address them. They start no
  Timer, whose finishing only a type's own Event can tell (a Wait does what one is wanted for), and have no Kotlin body,
  since a hand-written function with words (`KotlinWord`) is a Block of every type already.
- **A hand-written parent** (`KotlinParent`) is named by its full name in the topmost type of a family, which isn't a family member:
  `ActorTypeFamily` ignores it. `KotlinClass` only takes a class the generated ones can extend, so whatever the generated
  classes newly declare or override has to be refused there too, and code is generated without one that no longer fits.
  What it does itself (its body, look, or collision mask) the generated classes leave out. The sprite of a type it draws stays
  in the type's file, so whatever shows Actor types' sprites takes them through `KotlinParent.withSpritesDrawn`. The
  input it hears (`InputTrait`) reaches it only through the generated class, since the Scene editor has those Managers too;
  where a callback has overloads (the pointer's with and without the button), the class overrides exactly the ones it does,
  so the code needs no Kubriko version check: a parent can only override what its Kubriko has.
- **The project's own words** (`KotlinWord`): hand-written functions with a `@BlockSentence`, read from the source text
  (`KotlinWordReader`), never from classes, so a project that doesn't compile keeps them. A call names one by its full name,
  whose dots tell it from a custom Block's, and `KotlinWord.OWNER` owns them all. One extending a generated class fits only
  where the Blocks are generated into it, so a type with children needs its base class. An Actor is a value only they take
  (`ActorValue`), so no file declares a parameter of that kind, and the call checks its class where only the running game
  knows it (`ActorFit`).
- **A hand-written Manager's members** are words for every type (`isInManager`). The wiring creates each Manager that has some,
  used or not, since it may do more than Blocks ask of it, unless the project's own Kotlin does. The Scene editor has none
  of them, so generated code looks them up only outside it.
- **A Manager type's hand-written parent** (`KotlinManagerClass`) may look those up as soon as it starts, so the Scene editor
  doesn't have such a Manager type either, and generated code reaches it as it does them (`KotlinManagerCode`).
- **A hand-written parent's Events** are words too (`isEvent`), received by customEvent Events through
  `BlockScope.kotlinEvents`, never in `customEvents`, which is what Blocks send. Whatever reads what an Event gives its
  Blocks takes both (`KotlinWord.withEventsOf`).
- **Words are followed** through what each computer last saw of them (`KotlinWordHistory`), and only where one function alone can be
  the renamed one. The Blocks are rewritten a second after the files settled (`FollowKotlinWords`), so what judges the project in
  between reads them as followed (`ProjectModel.withWordsFollowed`). Another function may take the old name, so an undo step knows
  how many renames had been seen when what it holds was there, and follows the later ones as it puts that back
  (`KotlinWordHistory.renamingSince`); a conversation's turn puts back files, whose Blocks call whatever has the name.
- **Custom Events** share the custom Blocks' parameter model. One whose receivers would send it again at once is refused
  (`CustomEventGraph`), and so is a Send in a custom Block that an added Event runs (`isRunOffTheFrame`), since one
  function for every caller can't wait for the next frame.
- **An Event, Block, or text is followed by its `Place`**, kept in memory only, so that an edit waiting for its turn reaches the
  thing it was asked for (`FollowedType`). Whatever changes a list of Blocks hands their places on (`withBlocks`,
  `withBlocksChanged`, `withBlocksKept`, `withBlocksExpanded`; `BlockPlacesSourceTest`), since otherwise only what is alone of its kind is found again, and a copy starts
  without any (`asNew`).
