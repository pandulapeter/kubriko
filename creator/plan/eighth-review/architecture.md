<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Architecture review of Kubriko Creator (commit 2c10b836c)

Scope: `creator/plan` (README, HANDOVER, 01 to 03 in full, 07 in part), `creator/CLAUDE.md` and the `CLAUDE.md` of
`actors`, `actors/codegen`, `actors/store`, `project`, `commands`, `commands/names`, `context`, `workspace`, the app and
`ui`, `ui/actorTypes`, `foundation`; then the code they describe. Paths below are relative to `creator/`, and
`…/` stands for `src/main/kotlin/com/pandulapeter/kubrikoCreator/`.

Verdict in one paragraph: the Block model itself is in good shape (one exhaustive value traversal, one name traversal,
`BlockKind` facts, coverage tests that force a new Block into the fixtures). What does not scale over the roadmap is
everything *around* a type: the project as a whole has no single value, every project-wide kind of definition is threaded
by hand through about 35 places, a number field's rules live in five lists, and the rules the editor enforces are rebuilt
by hand for files the AI edits. `02-story.md` adds three more project-wide kinds (cast, conversations, storylines) that
hold Blocks and conditions, and `01` adds the page and typing a line, which need per-field facts: those two items hit
exactly these seams. Six changes are worth making now, two are small fixes, and ten tempting ones are not worth it.

---

## Walkthrough 1: a new Block kind ("Say {text} for {seconds}", `02-story.md`)

Compiler-checked (an exhaustive `when` or a sealed type; the build fails until each is answered):
- `core/…/actors/BlockDefinition.kt` is at 500 lines, so the class goes into a group file (`TimeBlock.kt`), as
  `MovingBlock`, `CameraBlock`, `OfferInteraction` did. Fine, and the size check forces it.
- `BlockKind` entry and `BlockKind.of` (`core/…/actors/BlockKind.kt`).
- `BlockDefinition.withValues` (`BlockValues.kt:96`), `withOwnNames` (`BlockNames.kt:42`).
- `BlockCodeGenerator.emittedCode` (`codegen/BlockCodeGenerator.kt:170`), or `RoutineCode` for a `TimeBlock`.
- App: `ui/actorTypes/KindTitles.kt`, `BlockTypeTexts.kt`, `BlockRow.kt` (parameters), `CustomBlockIcons.kt`.

Test-checked:
- `BlockCategoryTest` (every kind in one palette tab), `BlockKindTest`, `BlockCodeTest` (a default per kind),
  `FileGuideTest.everyBlockIsDescribed`, `theIntegrationProjectUsesEveryBlockAndCondition` (forces it into
  `EveryBlockTypes`, so `:creator:fixture-every-block` compiles it and `GeneratedCodeGoldenTest` pins it),
  `EveryReferenceTest`/`NamesInEveryPlaceTest` (once the fixture names something through it), `PlacementsTest`,
  `StringResourcesTest`, `CommandProblemTextsTest`.

Nothing checks (each ends in `else`, and the author has to know the list exists):
- Number rules, five lists: `BlockNumberLimits.kt` (`else -> this`), `BlockNumberValidation.areNumbersValid`
  (`else -> true`), `edgelessNumberValues` (`else -> emptyList()`), `areEdgesAlongTheirAxes`, the explicit chain in
  `ActorTypeValidation.validateBlockValues` (`:250-256`), and the UI field's `limits =`/`offersEdges =`. See ARCH-3.
- `SolidCode.movesItsActor` (`codegen/SolidCode.kt:78`, `else -> false`), `NavigationCode.goesAround`,
  `PluginUse.useOf` (`else -> null`), `ProjectSearch` (`else -> Unit`), `RuleTexts`, `BlockNumberValidation`'s
  `isRandom` rules, `CustomBlockTime` (what takes time, if not a `TimeBlock`). See ARCH-7, ARCH-8.
- The played test the Definition of done asks for (`scene-runtime/…/played`) and the digest line: by review only.

So a Block is well guarded except for per-field facts and the handful of `else` predicates.

## Walkthrough 2: a Conversation (`.kubriko/conversations/<Name>.json`, `02-story.md`)

It is a project-wide named definition, as a custom Event is, which holds texts, conditions, and Blocks, generates a
function, and is named by a Block. Modeled on how custom Events were added (45 main files in core, 46 in commands):

Compiler-checked: `PendingWrite` and `FailedWrite.Subject` (sealed, read in `BlockTypeBatchWriter`,
`BlockTypesController:223`, `workspace/FailedWriteEntry.kt`), `BlockTypes` (one implementation), `RelationSubject`
(`ProjectUsages.isInProject`, `ProjectReferences`, `RelationOfName`, UI `UsageTexts`), `NamedSubjectKind` (both routes of
`rename`/`delete`), `NamedKind` only where a `when` is exhaustive, `WorkspaceSelection` (`WorkspaceCenter`,
`SelectionController`, `Reveal`), `HealthFinding.Kind` texts.

Test-checked: `CommandRegistryTest` (commands registered, schema described), `EveryWriteCommandTest` (undo byte for
byte, once the command joins it), `TokenBudgetTest`, `CommandTitles` (names known), `PackageLayeringTest`.

Nothing checks:
1. `ProjectWatcher.classify` (`core/…/project/ProjectWatcher.kt:131`): a path prefix list. Forgotten, a file an agent
   edits is never reloaded until `check_project` forces it.
2. `targetOfPath` (`commands/…/commands/PathTargets.kt:25`): falls to `CommandTarget.File`, so a turn's Undo and
   `DiscardChanges` prune the wrong steps.
3. `CommandContext.contentHashesOf` (`CommandContext.kt:272`, `else -> Unit`): a target without a hash is never seen
   as changed outside, so Undo writes over it.
4. `withoutDetails` (`HistoryPruning.kt`, `else -> this`).
5. `FileGuide.definitions` (`context/FileGuide.kt:72`, a hand list of three serializers) and
   `FileGuideTexts.README` (paths as prose): the AI is never told the file exists or how to write it.
6. `ProjectDefinitions.reload`/`differFrom`/`setLoaded` (`actors/store/ProjectDefinitions.kt:59-87`): three
   hand-written field-by-field comparisons; a field left out of `differFrom` means an outside edit is not noticed.
7. `BlockTypeRepository.regenerate(definitions, overwriting, customEvents = emptyList())`: a defaulted parameter
   per kind, so `regenerateAll` or a test double that forgets it generates code as if there were none.
8. Every function taking the project in pieces: `customEvents:` is a parameter of 31 main functions, defaulted to
   `emptyList()` in 16 (`BlockScope.of`, `ofFamily`, `HealthChecks.of`, `ProjectDigest.of`, `ProjectRelations`,
   `PluginManagers.of`, `PluginUse.of`, `ManagerTypeCodeGenerator`, `GeneratedFamilies`, UI `QuickOpenItems`,
   `ProjectVocabulary`, `TypeEditorContext`); `words:` in 23, defaulted in 12. A new kind adds a third.
9. `ProjectShape` (cache key of generated code): a kind whose content another type's code reads must be added, or the
   store serves outdated code; `GeneratedTypeCodeTest` finds it only "as far as `EveryBlockTypes` reaches".
10. Renames: each renaming command loops over the types, then separately over the custom Events
    (`SceneRenaming.kt:69-73`, `ResourceFollowing.kt:40-49`, `BlockTypesController.rename:321-322`); a new
    container of names needs a third loop in each, and an undo of its own beside `keepingTypes`.
11. `projectMistakes` (`context/ProjectMistakes.kt`): what `check_project` hands back is a hand-picked list of
    validators; the new kind's rules are checked for the AI only if someone adds them there (ARCH-4).
12. `DigestText.format` (a section per kind), `ProjectSearch`, `GeneratedNames.ALL` for its generated file,
    `HandWrittenKotlin`, `AttentionChip` (the file's description for the assistant).
13. Its Blocks and conditions: every walker addresses Blocks as `(type, eventIndex, blockIndex)`
    (`RelationPlace.Type`, `CommandTarget.BlockType`, `ReferenceCleanup.Removal`, `validateBlocks(event, …)`,
    `BlockScope.forEvent`). Unless a conversation's Blocks are Events of a stand-in type, as the shared custom Blocks
    are (`ProjectCustomBlocks.standIn`, special-cased at 65 places in 29 files), every walker needs a second shape.

That is the list ARCH-1, ARCH-2, and ARCH-4 shorten, and item 13 is a design decision recorded under "Not worth it".

---

### ARCH-1 The project has no single value: it is passed in five parallel pieces with defaults, which the next three kinds multiply
severity: high · kind: architecture · effort: L · verified
where: `core/…/actors/BlockScope.kt:313-321` (`of(definition, types, sceneNames = null, audioFiles = null, family = …,
projectBlocks = emptyList(), customEvents = emptyList(), words = emptyList())`); `commands/…/context/HealthChecks.kt:43-55`;
`context/ProjectDigest.kt:113-121`; `context/SceneTypeCounts.kt:117-139` (`relationsOf`, `typesWithProject`,
`typesWithWordsFollowed`, `customEvents`, `receivableEvents`: five helpers that each assemble a different view);
`core/…/actors/store/BlockTypeRepository.kt:119`; `store/BlockTypesController.kt:76-88` (six separate `StateFlow`s) and
`:306-323` (`rename` assigns the types, then the project Blocks, then each custom Event, one flow at a time).
Counts: `ActorTypeFamily(…)` is built at 65 main call sites from the same list; `ProjectCustomBlocks.TYPE_NAME`/`standIn`/
`withStandIn`/`mergedInto` at 65 sites (three views of "the types": plain, with the stand-in, merged for code), and which
one a caller needs is by comment (`HealthChecks.kt:56`: "The stand-in … is no type of the game, though what its Blocks
name is checked").
scenario: (a) Extensibility: cast, conversations, and storylines each become one more defaulted parameter on about 30
signatures and one more loop in every rename; a call that leaves one out compiles and means "the project has none".
(b) It already bit: `context/ProjectSearch.kt:101-105` passes `blockTypes.types.value`, not `typesWithProject()`, so
the workspace's search never looks in the shared custom Blocks (ARCH-7). (c) Plausible only: a collector of
`combine(types, customEvents)` sees a half-renamed project between the assignments of `rename`.
fix: one immutable snapshot in the model package, and no defaults.

    // core/…/actors/ProjectModel.kt
    public data class ProjectModel(
        val types: List<BlockTypeDefinition>,          // as the user sees them
        val projectBlocks: List<EventDefinition>,
        val customEvents: List<CustomEventDefinition>,
        val words: List<KotlinWord>,
        val kotlinParents: List<KotlinParent>,
    ) {
        val actorTypes; val managerTypes               // filtered once
        val family: ActorTypeFamily by lazy { … }      // built once per snapshot
        val typesWithProjectBlocks by lazy { ProjectCustomBlocks.withStandIn(types, projectBlocks) }   // for references
        val typesAsGenerated by lazy { ProjectCustomBlocks.mergedInto(types, projectBlocks) }          // for code
        val receivableEvents by lazy { KotlinWord.withEventsOf(words, customEvents) }
        fun scopeOf(definition: BlockTypeDefinition, sceneNames: List<String>?, audioFiles: AudioFiles?): BlockScope
        fun withNames(transform: NameTransform): ProjectModel   // every container of names, one traversal
    }

  Steps, each green on its own:
  1. Add `ProjectModel` and `BlockTypes.model: StateFlow<ProjectModel>`, published by `BlockTypesController` beside
     the existing flows (derived from it, so nothing else changes). `rename` builds the next model and assigns once.
  2. `BlockScope.of(definition, model, sceneNames, audioFiles)`; move its 5 callers; delete the defaulted overload.
  3. commands/context: `ProjectRelations(model, sceneCounts, wordHistory)`, `HealthChecks.of(model, …)`,
     `ProjectDigest.of(name, model, …)`, `CustomEventChecks`, `InheritanceAfterDeleting`, `PluginUse.of(model, …)`;
     the five helpers of `SceneTypeCounts.kt` become reads of `model`.
  4. Code generation: `BlockTypeRepository.regenerate(model, overwriting)`, `ProjectShape.of(model, …)`,
     `GeneratedFamilies`, `GeneratedSupportFiles.write` (12 parameters today).
  5. Undo: `keepingProject { }` replaces `keepingTypes` plus the hand-added `ReplaceCustomEvents`: it compares the
     model before and after (reference equality first, as now) and returns one `ReplaceDefinitions` inverse for
     whatever kinds changed, so no command chooses which containers to keep.
  6. Renames: `model.withNames(renaming(…))` in `SceneRenaming`, `ResourceFollowing`, and the type rename (which moves
     out of the store controller into its command, where the other renames already are).
  7. UI: `ProjectVocabulary` and `TypeEditorContext` take the model.
  Tests: `ProjectModelTest.everyContainerIsWalked` (a model with one name in each container; `withNames` must reach
  each, so a field added without its walk fails); `EveryReferenceTest`, `EveryWriteCommandTest`,
  `RenamingFollowsReferencesTest`, and `GeneratedCodeGoldenTest` already pin the behavior of every step.
risk: a wide mechanical diff (about 60 signatures in core, commands, and the app). No behavior changes but step 1's
single assignment. Contained by overload-then-delete per step.
why now: after `02-story.md` there are five to eight pieces instead of five, and every signature changed here would be
changed three more times by hand.

### ARCH-2 A project-wide kind of definition costs about 35 hand edits, a third of them unchecked; make it a descriptor
severity: high · kind: architecture · effort: M · verified
where: per kind today: `actors/DefinitionPaths.kt:28-43`; `store/NamedDefinitionFiles.kt:100-126` (a factory each);
`store/LoadedBlockTypes.kt:28-38`; `store/ProjectDefinitions.kt` (a flow, `setLoaded`, `reload`, `differFrom`, put,
delete: `:74` is one 300-character boolean naming every field, repeated at `:87`); `store/PendingWrite.kt:64-83` (two
classes each); `store/FailedWrite.kt:32-37`; `store/BlockTypes.kt:83-137`; `store/BlockTypesController.kt:83-84,223-224,
257-266`; `store/BlockTypeBatchWriter.kt:38-41`; `store/BlockTypeRepository.kt:73-90`; `store/BlockTypeStore.kt:79-81,
139-169`; `project/ProjectWatcher.kt:131-133`; `commands/…/commands/PathTargets.kt:29-30`; `CommandTarget.CustomEvent`;
`CommandContext.contentHashesOf:281`; `customEvents/ReplaceCustomEvents.kt`; `context/FileGuide.kt:72`;
`context/FileGuideTexts.kt:59-63`.
scenario: the cast lands first in `02-story.md`. Its author copies custom Events through those places; the ones in
Walkthrough 2, items 1 to 7, compile when forgotten. Conversations and storylines repeat it twice, and
`BlockTypesController` (489 lines), `BlockTypeStore` (486), and `BlockTypes` have no room for three more of each member.
fix:

    // core/…/actors/store/DefinitionKind.kt
    public class DefinitionKind<T : Any>(
        val id: String,                       // "customEvent": the target's and the failed write's kind
        val directory: String,                // ".kubriko/events"
        val serializer: KSerializer<T>,
        val nameOf: (T) -> String?,
        val isValidName: (String) -> Boolean,
        val notOfKind: String,
        val keepsShownOrder: Boolean = false, // the project Blocks, whose Event indices address them
    )
    public object DefinitionKinds { val PROJECT_BLOCKS; val CUSTOM_EVENTS; val all = listOf(…) }

  - `NamedDefinitionFiles(kind, root, ownWrites)`; `DefinitionCollection<T>(kind, queue)` replaces the per-kind half
    of `ProjectDefinitions` (flow, put, delete, `setLoaded`, `reload`, `differsFrom`, written once).
  - `PendingWrite.SaveDefinition(kind, name, definition)` and `DeleteDefinition(kind, name)` replace four classes;
    `FailedWrite.Subject.Definition(kind, name)` two; `BlockTypeRepository.save(kind, definition)`/`delete(kind, name)`
    four functions; `LoadedBlockTypes.definitions[kind]`.
  - `ProjectWatcher.classify`, `targetOfPath`, `contentHashesOf`, `FileGuide.definitions`, and the README's lines read
    `DefinitionKinds.all`. `CommandTarget.Definition(kindId, name)` and a generic `ReplaceDefinitions` replace
    `CommandTarget.CustomEvent` and `ReplaceCustomEvents` (ARCH-1 step 5 returns it).
  Steps: (1) descriptor and `NamedDefinitionFiles(kind)`, the two factories kept as its two instances; (2) generic
  `PendingWrite`/`FailedWrite`/repository members, the old ones deleted in the same commit (sealed, so the compiler
  lists the readers); (3) `DefinitionCollection`; (4) watcher, path targets, hashes, guide read the list.
  Tests: `DefinitionKindsTest`, parametrized over `DefinitionKinds.all`: a file in its directory is classified as
  definitions, maps to its own target, has a hash that changes with its content, has a guide page and a README line,
  and round-trips through the store (unreadable, misnamed, duplicate, Windows-reserved names). The existing
  `BlockTypeStoreTest`, `BlockTypesControllerTest`, `TurnUndoTest`, and `EveryWriteCommandTest` cover the migration.
risk: medium, in the write queue (`PendingWrite.collapsed`, case-only renames, write attribution). The project Blocks'
"delete before write, keep the shown order" must stay a property of the kind (`keepsShownOrder`), covered by the
controller's tests.
why now: with two kinds it is duplication one can live with; the plan's next file makes it five. Done first, the cast is
a descriptor, a model class, its commands, and its code.

### ARCH-3 A number field's rules live in five lists that already disagree; declare them once, where `withValues` names the field
severity: high · kind: architecture · effort: M · verified
where: (1) `core/…/actors/BlockNumberLimits.kt:19-56` (`withFixedNumbersWithinLimits`, "as the commands validate them",
`else -> this`); (2) `commands/…/commands/actorTypes/BlockNumberValidation.kt:33-52` (`areNumbersValid`, `else -> true`);
(3) `ActorTypeValidation.kt:250-256` (opacity, size, scale, volume, zoom, shake, each a line with its own problem);
(4) `BlockNumberValidation.kt:60-108` (`areEdgesAlongTheirAxes`, `edgelessNumberValues`, `else -> emptyList()`);
(5) 33 `limits = NumberLimits.…` and the `offersEdges =` arguments in `ui/actorTypes/*Parameters.kt`, `BlockRow.kt`.
A sixth, prose: "Not an edge." in the `@Description`s the AI reads.
scenario: verified miss: `OfferInteraction.reach` (added with interacting). The editor's field takes no edge and nothing
below 0 (`ui/actorTypes/OfferInteractionParameters.kt:41-48`), but lists 1 to 4 do not know the field, so
`{"type":"offerInteraction","reach":-50}` or a reach of an edge, written by an agent, passes `check_project`, and
`InteractionCode.kt:78` generates `_reach = -50f`: an offer nobody is ever within, with no finding anywhere. Same
shape: `NumberValue.ActorsWithin.distance` is validated (`BlockNumberValidation.kt:33`) but not in the clamp list, and
the fixed limits of opacity, size, scale, volume, zoom, and shake are in the clamp list and in `validateBlockValues`
but not in `areNumbersValid`, whose name says it holds them. The roadmap's next UI item (`01` → the page, typing a line: "wait 2" typed
into a field "with the values typed in place") needs exactly this per-field knowledge a sixth time, in the matcher.
fix: give the one exhaustive traversal the field's facts, as it already gives a name its `NameRole`.

    // core/…/actors/NumberField.kt
    public enum class NumberField(val limits: NumberLimits = NumberLimits.ANY, val isWhole: Boolean = false,
                                  val edges: Axis? = null, val takesEdges: Boolean = edges != null,
                                  val problem: CommandProblemKey? = null) {
        X(edges = Axis.HORIZONTAL), Y(edges = Axis.VERTICAL), AMOUNT, DIRECTION, SPEED(NON_NEGATIVE), SECONDS(NON_NEGATIVE),
        PERCENT(NumberLimits.PERCENT), VOLUME(NumberLimits.VOLUME), ZOOM(NumberLimits.ZOOM), SIZE(NON_NEGATIVE),
        COUNT(NON_NEGATIVE, isWhole = true), DISTANCE(NON_NEGATIVE), …
    }
    public interface ValueTransform { fun number(value: NumberValue, field: NumberField): NumberValue = value … }
    // BlockValues.kt: is BlockDefinition.SetVelocity -> copy(x = transform.numberOf(x, NumberField.X), y = transform.numberOf(y, NumberField.Y))

  The parameter has no default, so each of the about 75 number fields in `BlockValues.kt` has to say what it is, and a
  new one cannot be added without it. Then: `withFixedNumbersWithinLimits` is a three-line transform; `areNumbersValid`,
  `edgelessNumberValues`, and `areEdgesAlongTheirAxes` read the collected `(value, field)` pairs; the seven lines of
  `validateBlockValues` become one loop keeping each field's own problem; the UI passes `NumberField.X.limits` (or
  takes the field), and the sentence matcher of `01` reads the same enum.
  Steps: (1) add the parameter with every site given its field, behavior unchanged (the old lists stay);
  (2) a test asserting the old lists and the new facts agree for every Block of `EveryBlockTypes` and for a default of
  every kind, which lists the present disagreements (reach, ActorsWithin) as its first failures, each then
  decided on purpose; (3) derive lists 1 to 4 from the pairs and delete them; (4) the UI reads the field's limits.
  Pinned by: that agreement test turned into `everyNumberFieldIsHeldToItsLimits` (each kind's default with each number
  set below and above its field's limits is rejected and clamped alike), plus the existing `ActorTypeCommandsTest`.
risk: low to medium. Step 3 makes `check_project` stricter for the field it missed (reach); before a release there is
one format and no old files. The generated code already coerces at run time, so games do not change.
why now: the page and typing a line are next in the Order of `01`; built on today's shape they add a sixth list, and
every later Block pays for six.

### ARCH-4 What `check_project` checks is a hand-picked subset of what the commands refuse; whole rules of the editor are missing for files an agent edits
severity: medium · kind: architecture · effort: M · verified
where: `commands/…/context/ProjectMistakes.kt:27-30`:
`unreadableFiles() + typesWithWordsFollowed().flatMap(::mistakesIn) + sentencesTaken() + unreadableScenes()`, and
`mistakesIn` (`:70-96`) calls `validateNewParent`, `validateKotlinProperties`, `validateSize`, `validateSprite`,
`validateFamilyCustomBlocks`, `validateInteractor`, `validateProperty`, `validateEvent`, `validateOneRoutinePerState`,
`validateBlocks`, `validateText`. Not reached from it (callers checked with grep): `validateCustomEventParameters`
(`customEvents/CustomEventValidation.kt`), `validatePropertyAgainstCustomEvents` (same file), `validateFamilyStates`
(`actorTypes/States.kt:47`), `StateNaming.validate`, and nothing iterates the custom Events at all.
scenario: Principle 5 has the AI edit files, and "what a turn leaves wrong is found by `check_project`". An agent adds
`{"type":"number","name":"hp"}` to the parameters of `.kubriko/events/Hit.json` while a receiving type has a Property
`hp`. The editor refuses that as `PARAMETER_IS_PROPERTY` ("which the parameter would hide"); `check_project` returns
nothing, the generated receiver's parameter shadows the Property, and the game silently reads the wrong `hp`. Likewise
two states of a family differing only in capitals, which `SetParent`/`AddState` refuse. For `02-story.md` every rule
of the cast, conversations, and beats is at stake the same way: written in a command's `validate`, and seen by the AI
only if someone remembers `ProjectMistakes.kt`.
fix: make the rules about the project's *state* a list, which both sides read.

    // commands/…/context/rules/ProjectRule.kt
    internal fun interface ProjectRule { fun mistakesIn(project: RuleContext): List<ProjectMistake> }   // RuleContext: ProjectModel (ARCH-1), Scene names, audio/sprite/font files
    internal object ProjectRules { val all: List<ProjectRule> = listOf(TypeRules, PropertyRules, EventRules, BlockRules, StateRules, CustomEventRules, TextRules, …) }

  `projectMistakes()` is `unreadable… + ProjectRules.all.flatMap { it.mistakesIn(context) }`. A command's `validate`
  keeps its lookups (does the type exist, is the index there) and calls the same rule functions for content, as
  `mistakesIn` already does for eleven of them: this is a move of the list and its completion, not a rewrite.
  Steps: (1) `StateRules` and `CustomEventRules` built from the existing validators, added to `projectMistakes`
  (fixes the two gaps); (2) the eleven calls of `mistakesIn` move into rule objects by subject, unchanged; (3) the
  guard test below.
  Test: `EveryContentRuleReachesTheAiTest`: a table from each `CommandProblem`/`PlacementProblem`/`NameFlaw` reason to
  either a fixture file holding that mistake (asserting `projectMistakes()` reports it) or the explicit list
  "only a command's input can hold this" (lookups, indices). A new reason in neither fails, as `CommandProblemTextsTest`
  does for texts. Plus the two regressions: the hidden Property and the states differing in capitals.
risk: low; step 1 can make `check_project` report mistakes in existing hand-edited projects, which is its purpose.
why now: it is the mechanism every story file relies on for the AI, and the table is cheapest while there are about
250 reasons rather than 350.

### ARCH-5 `CommandTarget.Project` is a catch-all for 27 commands, so their undo steps are never checked against outside changes and are pruned wholesale
severity: medium · kind: architecture · effort: S · verified
where: `commands/…/commands/CommandContext.kt:272-283`: `when (target) { is BlockType … is Scene … is Page … is Document
… is CustomEvent …; else -> Unit }`; `HistoryPruning.kt:42`: `if (CommandTarget.Project in stepTargets || …) targets +=
stepTargets`; `ReplaceFiles.kt:38`, `resources/DrawPixels.kt:33`, `SaveSprite.kt:31`, `DeleteResource.kt:40`, and 23 more
return `CommandTarget.Project`.
scenario: (a) Draw on `ship.png` in the sprite editor, edit and save the same file in another program, then Undo in
Creator: no hash was kept for the step, so `changedOutside` (`CommandExecutor.kt:439`) says nothing and `ReplaceFiles`
writes the old bytes over the outside edit. One Redo brings it back (the inverse read it first), so nothing is lost for
good, but types, Scenes, pages, and documents drop such a step instead, as `commands/CLAUDE.md` promises. (b) Discard
the changes of one screenplay page in the Version control panel (`DiscardChanges`, `rewrittenPaths` = that page):
every sprite, resource, folder, and palette step in the history is dropped, because each "may have written any" file.
(c) Extensibility: a new target kind added to the sealed interface compiles with no hash (`else -> Unit`) and no
`withoutDetails` answer.
fix: `CommandTarget.Resource(path)` (from `composeResources`, or `CommandTarget.File` with the project path) as the
target of the resource and sprite commands and of `ReplaceFiles`/`RemoveCreatedFile`/`RestoreCreatedFile` (their
`targets()` are their input's paths); hash it as documents are (bytes, 0 when absent); make both `when`s exhaustive.
`Project` stays for what it says: the template and build files (`UpgradeProject`, `SetTarget`, `SetProjectSettings`).
Tests: `CommandExecutorTest`: a sprite step whose file changed outside is dropped on Undo with the usual console line;
discarding one page keeps a sprite step; a test listing every `WriteCommand` of the registry whose target is `Project`
against an allowed set, so the catch-all does not grow back.
risk: low. `AssistantTurns`/the AI activity bar read targets to show where a change is: a resource target shows the
sprite, which is better than today's nothing.
why now: `02-story.md` gives every cast member a portrait sprite and every conversation string resources; more steps
will write files beside the model.

### ARCH-6 `WorkspaceController` sits at 499 of 500 lines, and the next plan item adds to it; "the one table" of changes is two
severity: medium · kind: architecture · effort: S · verified
where: `workspace/…/workspace/WorkspaceController.kt` (499 lines; `check_sizes.py` refuses the 501st). Its play wiring:
`sessions`, `runGate`, `players`, `playTargets`, `iosSimulatorSetup`, `gameBuilds`, `play`, `reloadScene`,
`runWaitingWebGame`, `startPlaying`, `androidDevices`, `iosSimulators`, `openAndroidEmulatorGuide`, `stopSession`
(about 110 lines). And `onProjectChanged` (`:389-396`) routes `MODULES`, `SCREENPLAY`, and `DOCUMENTS` itself before
handing the rest to `ProjectChanges`, which `workspace/CLAUDE.md` calls "the one table routing changes".
scenario: `01` → "The state while playing" (next after the release) adds a toggle to Play's menu and a session command;
`02` adds "Play's menu starts the game at any beat" (`play(firstScene, target)` gains a beat). Both land in the play
wiring of a file with one free line, so the split happens under a feature, where the cut is drawn by the line count
(as `ProjectDefinitions` was cut out of `BlockTypesController`). Same for the files on the story's path:
`commands/actorTypes/ActorTypeValidation.kt` (496), `store/BlockTypesController.kt` (489), `store/BlockTypeStore.kt`
(486), `commands/CommandExecutor.kt` (487); ARCH-2 and ARCH-4 relieve the first three.
fix: `workspace/WorkspacePlaying.kt`: `internal class WorkspacePlaying(project, processes, tasks, console, scope,
ioDispatcher, targets, upgrade: StateFlow<TemplateUpgrade>, gameModule)` owning the members listed above, exposed as
`val playing: WorkspacePlaying` with the controller's public play functions delegating for one commit and callers moved
in the next (only `ui/WorkspaceScreen.kt` and `AppController` take the controller, by `PackageLayeringTest`). Move the
three `if`s of `onProjectChanged` into `ProjectChanges.onProjectChanged` as three more followers
(`onModulesChanged`, `refreshScreenplay`, `onDocumentsChangedOutside`), so the table is one.
Tests: `WorkspaceControllerTest` keeps the wiring cases; a `WorkspacePlayingTest` takes the play ones with the shared
fakes; `ProjectChangesTest` gains the three routes (each still follows when another throws).
risk: low; construction order is the only trap (`runGate` reads `sceneEditing` and `players` lazily through lambdas
today, and must keep doing so).
why now: it is a day of work that otherwise happens in the middle of the next item, in a hurry.

### ARCH-7 The workspace's search skips the shared custom Blocks, and every text a Block holds outside three kinds
severity: low · kind: bug · effort: S · verified
where: `commands/…/context/ProjectSearch.kt:101-105`: `val types = blockTypes?.types?.value.orEmpty()` (the other
project-wide readers use `typesWithProject()`), and `:62-69`:
`when (block) { is Log … is SetText … is WithActors … is Kotlin …; else -> Unit }`.
scenario: a Log message or Kotlin Block inside a shared custom Block (`.kubriko/blocks`), an Offer Block's prompt
("Talk to the smith"), a text given to a call, a Send, or an Add an Actor argument, a Result text, a text list change,
and a text a condition compares with are never found by search, while the same words in an Actor type's Log Block are.
For a story-heavy game, search is how a writer finds a line.
fix: search `typesWithProject()` (the places are `RelationPlace.Type("project", …)`, which usages already open), and
replace the `when` by the model's own traversal: a public `BlockDefinition.fixedTexts` beside `fixedKeys`
(`BlockValues.kt:268`), from `values.texts`, plus the Log message and Kotlin code. A new Block with a text is then found
without touching search. Tests in `ProjectSearchTest`: a hit in a shared custom Block; a hit in an Offer prompt and in a
call's text argument; and one over `EveryBlockTypes`: every fixed text of every Block is found by searching for it.
risk: none to speak of.

### ARCH-8 The `else`-ending facts about Blocks have no guard; one table test would make a new Block answer each
severity: low · kind: test · effort: S · verified
where: `codegen/SolidCode.kt:78-92` (`movesItsActor`, whose KDoc at `actors/codegen/CLAUDE.md` says "a new Block that
moves its Actor belongs there"), `codegen/NavigationCode.goesAround`, `codegen/PluginUse.kt:126-130`,
`actors/CustomBlockTime.kt`, `commands/…/actorTypes/BlockNumberValidation.kt:54` (`isRandom` rules).
`actors/CLAUDE.md` chooses `else` on purpose for what concerns a few Blocks, and that is right for the code; the cost is
that nothing asks the author of a new Block the question. `theIntegrationProjectUsesEveryBlockAndCondition` pins
`BlockKind`, `ConditionKind`, and `PauseAction` only: that every variant of `NumberValue`, `PlaceValue`, `TextValue`,
`AnimatedValue`, `BlockArgument`, and `EventType` is in the compiled fixtures holds today by diligence.
scenario: a "Dash towards {place}" Block is added; nobody adds it to `movesItsActor`; a solid type that only dashes is
never pushed out of an overlap. No test fails, since the predicate's tests name the Blocks they know.
fix: no production change. `core/src/test/…/actors/BlockFactsTest`: one table, a row per `BlockKind` (default Block),
with the answers of each such predicate (moves its Actor, goes around, plugin, takes time), compared with a literal
table in the test; `BlockKind.entries` must equal the table's keys, so a new kind fails until its row is written, which
is when the author reads the columns. And extend the fixtures' coverage test with the value families, through the
collector: `EveryBlockTypes.all` → `values` → the set of classes per family equals the family's subclasses (listed in
the test; a sealed `when` in the test keeps the list honest).
risk: none.

---

## Tempting, and not worth it

1. **Splitting `core/…/actors` (140 files) into sub-packages, or un-nesting `BlockDefinition.X`.** Every direct subtype
   of a sealed interface has to stay in its package, the value types are imported by about a thousand files, and no
   behavior or check improves. The one package split that is cheap and cohesive is `ui/Sidebar*`, `FolderTree*`,
   `ResourceTree*`, `KotlinTree*` (about 50 of `ui`'s 152 files, used from `WorkspaceScreen` only) into `ui/sidebar`,
   with the sidebar half of `ui/CLAUDE.md`; do it when the sidebar is next touched, not as a sweep.
2. **Blocks as classes that emit, validate, and draw themselves (a registry instead of the `when`s).** The exhaustive
   `when` is what makes the compiler list the app's and the generator's places across modules; a registry turns six
   compile errors into six runtime lookups, and the model would have to know code generation, which
   `PackageLayeringTest` forbids for good reason.
3. **A tree of Blocks instead of the flat list with else/end.** Indices address everything: commands, undo, the AI's
   tools, `RelationPlace`, the editor's keys. Conversations do not need it (item 10).
4. **One event bus for the seven notifications of Creator's own writes** (`onSceneChanges`, the saved-types channel,
   `filesRevision`, `spriteImagesRevision`, `structureRevision`, `spriteFolders.state`, `screenplay.revision`). Each
   coalesces differently on purpose; only the routing of watcher changes should be one table (ARCH-6).
5. **Moving every store into one `ProjectStores` object** (today `WorkspaceController` owns `scenes`, `git`,
   `blockTypes` and reaches the rest as `commands.context.screenplay`, `.documents`, `.spriteFolders`). Ugly, harmless,
   and a rename of 100 call sites.
6. **Asserting main-thread confinement, or making the stores thread-safe.** There is one way in from another thread
   (`McpToolServer(callDispatcher = Dispatchers.Main)`, `AppGraph.kt:100,150`), and the tests run on test dispatchers
   where such an assertion would need a second notion of "the thread".
7. **Breaking the `commands` ↔ `context` package cycle, or `project` ↔ `actors.store` in core.** The module boundary is
   what is enforced and what matters; a Gradle module for `context` would need `CommandContext` cut in two.
8. **Construction phases or dependency injection for `WorkspaceController`.** Its forward references are lambdas that
   run later; they would only bite if a collaborator called back inside its constructor, which none does. Extract the
   play wiring (ARCH-6) and stop.
9. **Generic, field-driven Block cards now** (replacing `BlockRow` and the 25 `*Parameters.kt` files). The sentence
   pass of `01` decides how every Block reads; ARCH-3 gives it the per-field facts, and the cards should follow that
   item, not precede it.
10. **Generalizing "where Blocks live" before the story.** Instead, decide it in the story's design: keep a
    conversation's and a beat's Blocks as `EventDefinition`s of a stand-in type, as the shared custom Blocks are
    (`ProjectCustomBlocks.standIn`), so `RelationPlace.Type`, `CommandTarget.BlockType`, `validateBlocks`,
    `ReferenceCleanup`, find usages, and reveal work unchanged. ARCH-1's `typesWithProjectBlocks` is then the one place
    that adds the stand-ins.

## Order

ARCH-7 and ARCH-5 at once (small, independent). ARCH-6 before "The state while playing". ARCH-3 before the page and
typing a line. ARCH-2, then ARCH-1, then ARCH-4 before the cast, the first item of `02-story.md`. ARCH-8 any time.

## Checked and found solid

- **The value traversal** (`BlockValues.kt`): exhaustive over Blocks, conditions, arguments, and animated values; every
  reader, replacer, rename, and delete I followed goes through it. (Two inner `else`s, `numberOf` and `textOf`, cover
  nested values of `NumberValue`/`TextValue`; a new nesting variant would be missed there, which ARCH-8's value
  coverage would show.)
- **The name traversal** (`BlockNames.kt`, `TypeNames.kt`, `NameUse.kt`): one declaration per place, roles as an enum,
  and `RenamingFollowsReferencesTest`/`EveryReferenceTest` hold renames to what deletes see. `SceneRenaming` and
  `ResourceFollowing` do include the shared custom Blocks.
- **`BlockKind`**: placement facts in one enum with an `init` check, and `FileGuide` derives the AI's description of
  where a Block works from it rather than from prose.
- **Module layering** (`PackageLayeringTest`): modules, files, entry files, and the model/codegen/store order inside
  `actors` are enforced; no known exceptions.
- **Commands**: typed inputs, a registry a test completes, undo by replacement rather than hand inverses, byte-for-byte
  undo tests, attributed writes, bounded history. The executor's lock, `NonCancellable` sections, and closing order
  read as designed.
- **Projecting code generation into the store's cache** (`ProjectShape`, `GeneratedTypeCode`): the invariant is manual
  but named, documented, and tested as far as the fixtures reach.
- **The digest** (`DigestText`): budgeted, degrades in four levels, cut with a note; a 500-type project stays within
  8,000 characters.
- **UI state holders**: `WorkspaceUiState` and the per-editor states are plain classes held outside the composition, and
  only two files take the controllers. The UI's maps from model enums and command names to strings are test-completed.
- **`ProjectMistakes` for types**: reuses the commands' validators rather than copies of them (the gap is which ones,
  ARCH-4).
- **`GAME_SETTINGS`** is emitted by the watcher and routed nowhere by name; the health checks and the Game map follow
  every outside change, and the settings dialog reads the file when opened, so nothing is stale.
