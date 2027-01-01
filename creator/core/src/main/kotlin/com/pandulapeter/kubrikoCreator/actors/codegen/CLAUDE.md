<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# actors/codegen

Generated Kotlin reads like the examples' hand-written code. Each class's KDoc holds its own rules; these span them.

- **It compiles for every combination of Events and Blocks:** unknown collision targets are left out, and misplaced
  Blocks and unchosen choices become comments, which need no plugin (`GeneratedCode` decides). A Kotlin Block gets its
  own `run { }` in a function per kind of Event, so a `return` ends only that Event's Blocks.
- A condition naming a Property, type, or state that doesn't exist (a type converted to code included) is false under
  every comparison. The exceptions, each for its reason: a key not chosen, a missing Result (its kind's default), and an
  Actor that can't be of a type (in none of its states).
- **It allocates nothing per frame.** Every value is one operand, a lookup is a `when`, and nothing goes through a
  nullable `SceneOffset`, which would box every frame. Timers are two `Long` fields, since Kubriko's `Timer` has a fixed
  duration, and Manager Properties are Compose state that doesn't box.
- **It takes no names from the project.** Locals and members it adds start with an underscore, which no Property's name
  can, or are reserved. A Block reads its values while no other local is in scope. Classes a type may be named after
  (`Scale`, fonts, the oval mask, atomics) are written in full rather than imported, which is why `com` and `kotlin` are
  reserved Property names: reserving a type name would need renaming Actor types.
- **It compiles beside files changed by hand and on an older Kubriko:** what a game doesn't use generates as before, new
  members go behind interfaces only new classes implement (`GeneratedOtherActor`, `GeneratedNamedActor`), and what needs
  Kubriko 0.9.0 (volumes, resizable and oval masks) is left out below it where the game can do without.
- An edge is the Scene settings' bounds, or the screen's without any, read once per call, so a Scene that finishes
  loading can't mix the two; the edge Event takes one snapshot in the Actor's own code, so a `GeneratedScenes` changed
  by hand before it had edge functions still compiles.
- **What a type's code reads of another type's Blocks goes into `store/ProjectShape`**, or the store's cache serves
  outdated code; `GeneratedTypeCodeTest` finds what is missing, as far as `EveryBlockTypes` reaches.

## Actors

- Movement steps at most 100 ms at a time, so only a hitch is cut and Actors keep in step with Timers down to 10 frames
  per second; the cost, chosen: below 30, a fast Actor can pass through a thin one between two collision checks. The remove Blocks set
  `isRemoved` at once, which everything skips until Kubriko removes the Actor, so a Brick can't score twice; it also reads
  true once the Actor left in any other way (`_hasLeft`, which adding it again clears), so nothing keeps carrying or
  following one Kotlin removed, and never sets off the removed Event. Dynamic
  types are `isAlwaysActive`, since a Scene can be larger than the screen, but those that sleep (`SleepingCode`) once they started, whose
  dispatchers of what comes from outside the update ask first; only a custom Event reaches one asleep. Collision branches put descendants first.
- Staying inside the Scene is the type's setting (`staysInsideScene`), not what the edge Event does: that runs when an
  edge starts being reached past, and every frame only for one pushed back. The leaving Event runs once the Actor is
  wholly outside after having been inside, never for one that stays inside. Outside the edge Event, Bounce off the edge looks
  which edges the Actor is at then, so one that something put elsewhere since its last move doesn't turn back.
- Animations and a sprite's frames step before the Events, so what an Event starts or sets shows on that frame.
- Timers all count down first in a frame, before anything on it can start one, and finish after that, so one started by
  another Timer's Event (or a Manager type's added Event) takes its whole time whatever their names, and one an Event stops
  on the frame it would finish doesn't.
- **Solid Actors** (`isSolid`) move by the step `GeneratedSolids` allows, which runs the collision Events of what stopped
  it: solid Actors only ever touch, so `onCollisionDetected` leaves a pair that does to it, or an Event would run twice a
  frame, and `finish` one that still overlaps to the plugin. Only a type something moves (`SolidCode.canMove`) is pushed out of an
  overlap. The file needs the collision plugin, so only a project with a solid type has it.
- **Going around solid Actors** (`NavigationCode`, `GeneratedNavigation`) is what a moving Block with a place to get to does in a
  solid type, and in a family with one, whose members that aren't solid go straight. Keeping away has no such place. The navigation
  plugin sees each Actor as a circle, so at the end of its way, where only the Actor's own shape may fit, it goes straight, until
  it gets no nearer. The Actor's Manager is looked up on its first walk, since the Scene editor has none, and only a project with
  such a type on a Kubriko that has the plugin gets the file. `GeneratedSolids.Solid` itself is the
  plugin's obstacle once anything goes around, so classes converted to code before that are gone around too.
- **Families** are Kotlin inheritance: an abstract `<Name>Base` with each Event an `open` hook, and a final class per
  type that keeps its state and look, since Kubriko registers `T : Editable<T>`, which a subclass can't implement again.
  The base is written by the same `ActorClassEmitter` as a type without one.
- Set the size keeps the pivot at the same fraction. Masks change in place, since the collision grids hold them, so a
  collidable Actor whose size or scale may change is Dynamic.
- **The look** is a property whose getter brings it up to date, and every appearance feature is a property of it.
  `opacity` is a `Float` of its own, never saved. `PreviewActor` builds the same look classes, so a change to one is a
  change to both. The Scene settings are `Batched` too, so a game draws nothing through a `DrawScope` of its own.
- **Sprites** are regions of one atlas, found through `Res.allDrawableResources[accessor]`, so a deleted one breaks no
  build; images in qualified folders aren't offered, since the plugin doesn't scale them back. Only a family member's
  final class knows its sprite, so the base declares `open` no-op hooks. A sheet's origin is the type's: the final class
  sets the pivot from it.
- **States** are `Int` constants in the companion of the topmost class, so a child reaches its family's unqualified,
  and `currentState` starts in each final class's own first state (`when (this)`). Each Event limited to a state is a
  function of its own, called after the unlimited one from one dispatcher per kind of Event, so an override replaces
  only its state's. Switching ends the old state before the new one starts; a switch inside an ended Event only picks
  which starts, so endings never nest, and one back to the ending state keeps it without starting it again. The first
  state starts after the added Event, and removal ends none. States switching to each other as they start (behind ifs only
  the running game can tell) go on in the next update once 32 of them did (`_startCount`), which
  the first Actor it happens to logs, naming the states, so such a type is Dynamic.
  A started Event that only sends custom Events or calls custom Blocks makes it so only if a Block of the family, outside
  its rules, may switch the state. `currentState` is public with a private setter, so other
  types' Blocks check it, qualifying the constants with the topmost class. So is `_timeInState`, counted only in a family
  where a rule keeps a state or any type's Block reads it (`TimeInStateCode`), so other families generate as before.
- A carrying state's Actor is a field set before the state starts and cleared once it ended; its Events run only while
  it is set and not removed, taking it as `other`, except the ended and removed Events, which run as it goes anyway. A switch the Actor can't be carried into is ignored (inside an ended Event, the
  original target is kept), and switching to the current state only replaces what it carries. The Actor being removed
  (`isRemoved`) switches back to the first state, so such a type is Dynamic.
- Rules run after the carried checks and before the everyFrame Events, in one function returning at the first rule reached
  (`RuleCode`), numbered across the type's Decide the state Events in each type's own scope, counting only switches that
  aren't comments. In a family each group of rules is a hook taking where its rules start (`_first`, `RuleGroupCode`),
  since a parent's rules sit at another place in each child's, and the groups are called in turn until one decides
  (`_isDecided`), so a Kotlin Block's `return` there ends only its group. A switch records how far up they hold (`_heldAt`, from a `when` per final class), so deciding
  allocates nothing; a rule's own (`byRule`) clears it before the state's Events run, so a switch in those holds.
- A rule's minimum time starts only when its switch entered the state (`_hasEnteredState`, never the time passed, which a
  frame may not advance), so a rule keeping the Actor where it is never extends it; any state change ends it, and while it
  runs only the rules above it may switch (`_keptAt`). It keeps the state, never what it carries: a carrying state's own
  rule, reached again, replaces the Actor as it would without a minimum time.
- What an Actor is doing is told by `KubrikoWiring.describe` (`ActorDescriptionCode`), so the classes gain no interface: its
  state, and the rule that decided it, one `Int` write as a rule is reached (`_decidingRule`), told only while the rule still
  holds and only of the state it left the Actor in. A class changed by hand is left out, since it may lack either,
  and the rules of the children of one lacking `_decidedBy` don't write it.
- Where the story is is told by `KubrikoWiring.describeGame` (`GameDescriptionCode`), under keys only `StoryReading` knows, so
  the published `CreatorEntryPoint` says nothing of beats. What happens in it is logged while Creator plays the game
  (`GeneratedStoryLog`), never as an important line, so that it doesn't open the console, and printed without a `[source]`
  for the same reason.
- **A routine** is a step counter (`RoutineCode`): only the sections holding a Block that takes time become steps, the
  rest is generated as an Event's. It runs after the every-frame Events, so a state switched to there starts its routine
  on that frame, and one switched to inside a routine on the next. Every jump checks the run (`_routineRun`), so the
  Blocks of a routine that its own Blocks stopped or started again end at the next step rather than going on. Its fields
  live between frames, and so do the local values its Blocks change (`RoutineLocalsCode`), read into locals of their names
  and starting over whenever its run counter shows a new run, so whatever starts it needs to know none of them. Repeat
  forever's round flag is a local, so it goes round at most once per call, and so is how far the last Wait overshot,
  which the next Wait takes off only on that frame, so the carry is at most a frame, as a Timer's. A named routine keeps its own step and run fields (`RoutineNaming`), declared for every routine Event
  even one without Blocks, so its Blocks always compile, and runs after the state's routine while its step isn't -1 and
  its run is the one noted before any routine ran, so one a routine starts begins on the next frame whatever the names.
- **The moving Blocks** (`MovingCode`) move the Actor through its velocity, set on each frame they run through
  `GeneratedMovement` (word for word among core's resources, as `GeneratedSight` is) to land on the place rather than pass
  it, and cleared by the update on a frame none ran, so an Actor whose routine stopped mid-way never drifts on. Anything else
  setting it takes it over (the velocity's setter), so what a Block sets stays, even the very velocity walked with; a bounce
  that turns nothing sets nothing. A point is
  worked out as the Block starts, so a random one holds still, and an Actor or a Marker is found then and followed until it
  is removed, a Marker of no name or none of its name being gone at once. `SceneMarker` is word for word among core's
  resources, has no look, and is found through `GeneratedActorLists` as Actors of a type are.
  Keeping a distance leaves the velocity alone while the Actor is at it, so other Blocks steer it then, and one that
  can't end returns on every frame, the Blocks after it going into a step nothing reaches (`MovingCode.endsOf`). Turn towards turns the body instead, leaving the velocity
  alone. A patrol (`PatrolCode`) sets off for its next place on the frame after reaching one, so places that are all
  nowhere never keep a frame from ending. Whether the Actor a Block went after was gone is one field
  (`_hasLostActor`) every such Block sets as it ends, a patrol never, since it doesn't end. A place a call gives a word
  is worked out where the call runs (`PlaceValueCode`), and one that is nowhere is where the Actor is, so the word always
  gets a point.
- **A custom Block that takes time** is a routine of its own (`CustomBlockRoutineCode`): its call stores the arguments in
  fields and starts it over, and the calling routine steps it, at most once a frame (`_frame`), until it ends, so two
  callers on one frame never step it twice, and each waits for its count of ends (`_…Ends`) to change since its own call,
  never for it to stand still, since another caller may start it over on the frame it ended. Its steps function is an `open` hook in a family, so a child's replaces it.
  A word that takes time is called, then its step on each frame after that until it says it is done.
- **Interacting** (`InteractionCode`) goes through `GeneratedInteraction`, word for word among core's resources: the
  Actor that interacts asks every Actor offering one, found through `GeneratedActorLists`, on each frame of its update,
  and keeps the nearest offering it within reach. A change tells the old one it left reach before the new one hears it
  came into reach, and only while it still offers it within reach, since that Event may change either. Its removal (`isRemoved`) ends the
  offer at once. An Offer Block returns, so a child's offer replaces its parent's only where the parent offered nothing.

## Managers and Scenes

- **Added and removed Events** are counted by the Actors and run in the Manager's `onUpdate`, so never while paused.
  Removed never means a Scene change's `removeAll` (`sceneChangesWhenAdded`), which would end every level; added
  includes the Actors a Scene starts with. In a removed Event the last Brick counts 0.
- **An Actor keeps the Scene it was added in** from `sceneStarted`, which a `_SceneStart` added right after a Scene
  change's `removeAll` sets, never from `sceneChanges`: Kubriko adds Actors in the order they were queued, so one queued
  before the change and added after it still belongs to the last Scene, leaves with it, and sends nothing to the next.
  The window this can't close: an Actor queued from the frame thread between the `removeAll` and the `_SceneStart`.
  One Kotlin adds again may only be moved by Kubriko, which calls neither `onRemoved` nor `onAdded`, so the `_SceneEnd`
  calls both for every `SceneMember` still in another Scene.
- **Frames go on in the middle of a Scene change**, since Kubriko replaces the Actors on its own thread, so nothing may
  take an empty or half filled Scene for the game's. A `_SceneEnd` is added as the last of a Scene's Actors: each
  Scene counts in an array of its own, read only from then on. It removes itself as it starts, after all of them have, which
  settles the Scene (`isSceneSettled`), and what a Manager type watches becomes true only in a settled one. While the first Scene is loading, a Manager type's counts compare as false
  (`isSceneThere`), or "none are left" would skip it.
- **An Actor that stays when the Scene changes** (`SceneStayingCode`) is added again after the `removeAll`, which Kubriko may or may not
  tell it, so it ignores both, and the `_SceneStart` moves it into the new Scene and its counts. Whatever else a Scene change resets
  (the camera's target, the cast's roles) asks whether an Actor stays. The Scene's own of its type are left out, before the
  cast expects anyone to arrive, unless both are members of the cast, two different ones, who may be there side by side. A saved
  game's Scene keeps nobody: it starts as it was saved, with the members of the cast wherever they were, and no other that stayed.
- **Loads** book under one lock (`_withLoadLock`), read the file outside it, and only the last one started applies its
  Scene, so two Blocks going to Scenes from two threads never load both into one.
- **A Scene that ends stands still** (`GeneratedSceneHold`, `SceneHoldCode`): the next one's file is read beside the
  frames, so from the frame after it was asked for until it is there, or couldn't be read, those that leave aren't
  updated, collide with nobody, whichever of the two asks, offer what they did, and hear no keys, pointers, or
  gamepads held in a hand-written parent, and never again once it is there (Kubriko tells them that they left only
  after the next ones may have started); those that stay go on, except as a saved game is loaded, and except those
  that collide, or are of the family of one that does (`waitsThoughStaying`): deaf to walls that leave, one that moved
  would go through them, so it stands still too, until the next Scene is settled, and its Events hear no press (a
  hand-written parent still does). Every Event of the asking frame still counts: two Actors hit cost two lives, and so
  does one that touches two Walls (unless the next Scene is there within that frame). Nothing is asked inside an
  Event, so what began ends. Whatever doesn't run on every frame is heard as ever (key presses, custom Events,
  removal), so a new way in that does asks `isHeld`, and what a Manager type or a custom Event does to one that stands
  still is done. A Manager type, or any other Actor that stays, that asks on every frame isn't held, which the two
  Blocks' descriptions say. A Scene that couldn't be read is looked for again without holding anybody, and none holds
  for over ten seconds of play. It has a file of its own, for files changed by hand before it.
- A text's `shownWhen` takes only conditions on Properties, since the `Composable` follows Compose state and nothing
  else; any other a file edited by hand has is never true.
- An Actor's removed Event runs on the thread of the Block that first sets `isRemoved`, so its Blocks can still use
  where it is, and never for a Scene change's `removeAll`, nor for an Actor that never started.
- **Nothing built in Creator runs off the frame** (`GeneratedStarts`, `StartsCode`): Kubriko adds Actors on its own
  thread, so `onAdded` only looks things up, counts, and has the Actor wait (`_isStarted`, whose default, false, is what
  a hand-written parent finds that calls an override as it is constructed). Only an out-of-reach Event still does, where
  Kotlin removes the Actor that interacts. The Manager, the first of the wiring's, starts those that wait on the next
  frame, in their order (`_begin`): a Scene's values for the Manager types, then each Actor's added Event and first
  state. Kubriko updates Actors before any Manager, so an Actor's first update is on the frame after it started: its
  added Event has one frame to itself. Until it started it isn't drawn (where it does anything as it starts), hears
  nothing, and is no other Actor's `other`. Every way into an Actor's Events asks one property, `_isIdle`, so a new one
  does too; whether an Actor is still there (a target, a solid) asks `isRemoved`. One added within a frame starts on the
  next even if Kubriko was quick, so that a test's frames go the same way each time, and none of a Scene's before its
  last can. What added Events send waits for all of them, and for a paused game to go on. The Manager types hear of an
  added Actor as it starts too, so that their Blocks find it. Kubriko looks for who is in the view before Actors start,
  so one that waits counts as in it. In a game wired by hand without the Manager, `GeneratedScenes` runs it, and without
  that each starts as it is added. A child of a base class changed by hand before this asks `isRemoved`
  (`BlockScope.startsOnFrame`).
- Neither Managers' Events nor an Actor's added Event runs in the Scene editor, which adds a changed Actor again. A
  Manager with key Events is an Actor too, which `GeneratedScenes` adds back after each `removeAll`. A request for the
  Scene shown or loading is ignored, so goToScene every frame doesn't restart it; only restartScene loads it again. A
  Scene that couldn't be loaded is reported once until any Scene loads, and tried again only a second after it failed
  (`TimeSource.Monotonic`, whose marks don't allocate), so asking every frame reads its file once a second (on the web,
  a request each) and still finds one that appears later.
- `shownScene`, public for tests and a game's own code, changes in `onUpdate` rather than as the load ends, so a frame
  that sees it change was started after the Scene's Actors were queued, and the game test kit's wait after that frame
  finds them added. That holds only because the load names the Scene `onUpdate` copies (`loadedScene`) after queueing its
  Actors: a tick reads it without the load lock.
- **The camera's** state changes only under one lock. A Scene fitting the view shows its whole bounds and keeps the
  aspect ratio from before (`fitsView`); settings may be added before the last Scene's are removed, so an ending Scene
  unfits the view only while its settings are the current ones.
- **Music** starts on the next frame, since the player exists only once the viewport is composed, and is resumed on
  focus, since `MusicManager` doesn't. Its volume is set only when it changes.
- **Creating Actors from the game's own code** (`ActorCreationCode`) is typed code in the registry, leaving out a type whose
  class, or one it extends, was changed by hand, as `describe` does, since it names what such a class may lack. What the
  position is called there can't be a Property's name; the other names are reserved.
- **Finding Actors of a type** goes through `GeneratedActorLists` (`ActorListsCode`), one per Kubriko instance, which
  looks through a class's Actors again only once the engine's `allActors` is a new list, and makes a new list only when
  that class's own Actors changed, so frames where only other classes' Actors come or go allocate nothing for it. Its
  text never names the project's types (each call names its class), so converted types and a copy changed by hand keep
  working; it lives among core's resources, where scene-runtime's tests compile and run it. It is looked up through
  `GeneratedActorLists.of`, never `manager<T>()`, so a game wired by hand without it still runs. A lookup by a type's
  name narrows through each class's own `_actorsOfType`, since the registry may be changed by hand. Never scan
  `allActors` for a type; only a send to everyone, and a name a class doesn't know, go through it.
- **Sensing** (`SensingCode`) finds the nearest Actor through the registry, as the distance condition does, and counts
  Actors near from their class's list with an inline function of the Actor class, so nothing allocates; with nothing to
  sense it is endlessly far (`Float.MAX_VALUE`), towards 0 degrees, or none. Sight goes through `GeneratedSight`, which,
  like `GeneratedActorLists`, lives word for word among core's resources, so scene-runtime's tests run its geometry
  against the engine; the generated class only names the lists it reads.
- **Custom Events** are sent at once, since a game ticks on the thread its input events arrive on. What is sent while
  Actors start waits until every Actor starting then has, so that the first of a Scene reaches the last. An added
  Event's Send goes through the custom Event's queue function, stamped with the Scene its Actor was added in, so one
  from a Scene that ended meanwhile is dropped. Every custom Event has one, and any thread may call it, since a class
  changed by hand before Actors started on the frame does so from Kubriko's.
- A list Property is a read-only list that a Block replaces with a changed copy, so texts follow it. Its fields leave
  out `@Exposed`, since Kubriko's own Scene editor has no field for one, and numbers are looked for by the registry's
  functions, since the list's would box.
- Local values are declared in a `run { }` per Event, since several Events of one kind share one function.
- **Who of the cast is here** is read only from `GeneratedCast`, which a project without a cast doesn't get, so its other code stays
  as it was. Only a Block's removal or `setGone` makes a member gone for good; leaving with its Scene doesn't. A new way to
  add or remove Actors has to go through `bring` and `onRemovedByBlock`, or a member would be there twice or never gone. That one
  isn't here is asked with `isAway`, never `!isHere`, which is true of one that is on its way in the middle of a Scene change.
- **A conversation** is a routine of `GeneratedConversations`: its lines, choices, and sections are steps, and everything it doesn't
  name of the project lives in `GeneratedDialogue`, which scene-runtime's tests run. Actors are told of it only through
  `GeneratedSpeaker`. What is asked of it from a UI or a Block waits for the next frame under its lock, with the Scene it was asked
  in: a conversation belongs to that Scene, so one of the last Scene, begun or not, never keeps the next Scene's from starting.
- **What the player reads in one** is a string resource whose key is made of the text with its values as `%1$s`
  (`ConversationTexts`), so nothing but editing the text itself may change the key, or its translations are lost; the name of an Actor type or a member
  without a title is such a text, shown in words (`BlockTypeNaming.wordsOf`), so renaming that edits it. The code keeps the
  text too, for a resource that is missing. A game shows it through `textOf` and `nameOf`, or by leaving `showsTextBox` on.
- **A storyline**'s beats are routines sharing one step, as a type's states do, and `GeneratedStoryline`, which scene-runtime's tests
  run, keeps where the story is. Other classes read it only through its functions and the numbers in the type's `Beats`.
- **Waiting for a custom Event** counts how often it came in the function that receives it (`WaitingForEventCode`), so what came before
  the Block began isn't waited for, and what comes while the game loads or a frame runs isn't missed.
- **Saving** (`GeneratedProgress`, of `GeneratedSavedGame`, `GeneratedSaveStorage`, and `GeneratedSavedValues`, which scene-runtime's tests run): the classes of
  the types know nothing of it, and it is there only in a game that saves. What is saved is read and written from one place, by
  the names of `SavedNames`, so a rename and a delete have to go through it, and a missing value starts as the type says. It is kept as
  a text in parts, as some platforms limit a value's length, in two sets written in turn, so that one is always whole.
- **A game that saves goes through `GeneratedSavedGame.Phase`**: the storage only opens once a viewport shows the game, so the Manager
  types (`GameStartCode`), the storylines, and the first Scene wait until it was read (or never will be, as in a test). What asks to
  load, start over, or save is answered in one place, a frame later. No beat may save over a game the player didn't take up, and one
  played from a beat or a Scene ignores what its start asks for and writes nothing.
  A loaded game's values are given once the last Scene's Actors are gone, which takes a batch of its own (`SceneLoadingCode`), and
  before its own Scene's come, and win over what that gives the Manager types; until then no Block goes anywhere else.
