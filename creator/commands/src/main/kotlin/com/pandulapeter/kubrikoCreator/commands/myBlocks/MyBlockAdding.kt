/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCalls
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.ProjectModel
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.nameUses
import com.pandulapeter.kubrikoCreator.actors.placeValues
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.whyNotTakingTimeSince
import com.pandulapeter.kubrikoCreator.context.handWrittenKotlin
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlock
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import com.pandulapeter.kubrikoCreator.myBlocks.calledCustomBlocks

/**
 * What adding a project custom Block to the user's own does.
 */
internal sealed interface MyBlockAdding {

    class Refused(val rejection: Rejection) : MyBlockAdding

    /**
     * @param added What goes into the library, each after those it calls: the custom Block and those it calls that aren't there
     *   as they are here.
     * @param replaced The ones there now that some of [added] take the place of.
     * @param reached The project custom Blocks that [added] are of, or could have been: the custom Block and those it calls.
     * @param definitions Those of them that are copies of the library's from then on, saying so.
     */
    class Ready(val added: List<MyBlock>, val replaced: List<MyBlock>, val reached: List<EventDefinition>, val definitions: List<EventDefinition>) : MyBlockAdding
}

/**
 * What adding the project custom Block [customBlock] to [library] does. The project custom Blocks it calls go with it, since
 * it couldn't run without them, so what is in the library never needs anything that isn't. One of them that is only an older
 * copy leaves the newer one there.
 *
 * @param isNew Whether it goes beside the one it is a copy of, called what it is here, rather than in its place.
 */
internal fun ProjectModel.addingToMyBlocks(customBlock: String, library: MyBlocks, isNew: Boolean = false): MyBlockAdding {
    val blocks = projectBlocks.associateBy { it.name.orEmpty() }
    if (customBlock !in blocks) return MyBlockAdding.Refused(Rejection(MyBlockProblem.NOT_SHARED, customBlock))
    val reached = LinkedHashMap<String, EventDefinition>()
    val entered = HashSet<String>()
    fun reach(name: String): Rejection? {
        if (!entered.add(name)) return null
        val block = blocks.getValue(name)
        whatIsOfProject(block)?.let { return Rejection(MyBlockProblem.NAMES_PROJECT, name, it) }
        block.calledCustomBlocks.forEach { called -> (if (called in blocks) reach(called) else Rejection(MyBlockProblem.NAMES_PROJECT, name, called))?.let { return it } }
        reached[name] = block
        return null
    }
    reach(customBlock)?.let { return MyBlockAdding.Refused(it) }

    if (isNew && library[customBlock] != null) return MyBlockAdding.Refused(Rejection(MyBlockProblem.DIFFERS, customBlock))
    val names = libraryNamesOf(reached.values.toList(), library, newName = customBlock.takeIf { isNew })
    val added = ArrayList<MyBlock>()
    val replaced = ArrayList<MyBlock>()
    val definitions = ArrayList<EventDefinition>()
    reached.forEach { (name, definition) ->
        val block = MyBlock.of(definition, names)
        val there = library[block.name]
        val origin = definition.origin.takeUnless { isNew && name == customBlock }
        val isOlder = there != null && there != block && origin == block.origin
        when {
            isOlder && name == customBlock -> return MyBlockAdding.Refused(Rejection(MyBlockProblem.OLDER_HERE, name))
            isOlder -> if (!checkNotNull(there).isCalledLike(definition)) return MyBlockAdding.Refused(Rejection(MyBlockProblem.CALLED_IS_OLDER, name))
            else -> {
                library.validateNameOf(block)?.let { return MyBlockAdding.Refused(it) }
                if (there != block) {
                    added += block
                    there?.let(replaced::add)
                }
                if (definition.origin != block.origin) definitions += definition.copy(origin = block.origin)
            }
        }
    }
    library.validateReplacing(added)?.let { return MyBlockAdding.Refused(it) }
    return MyBlockAdding.Ready(added, replaced, reached.values.toList(), definitions)
}

/**
 * What each of [reached], project custom Blocks each after those it calls, is called in [library]: what the one it is a copy of is
 * called there, unless it is the one taking [newName], and otherwise what it is called here. No two get one name: the last that is
 * a copy of one is it, and any other whose name is gone by then gets a free one.
 */
private fun libraryNamesOf(reached: List<EventDefinition>, library: MyBlocks, newName: String?): Map<String, String> {
    val names = LinkedHashMap<String, String>()
    newName?.let { names[it] = it }
    reached.asReversed().forEach { block ->
        val origin = block.origin?.name
        if (block.name !in names && origin != null && origin !in names.values) names[block.name.orEmpty()] = origin
    }
    reached.asReversed().map { it.name.orEmpty() }.filter { it !in names }.forEach { name ->
        names[name] = if (name in names.values) CustomBlockNaming.freeName(name, names.values + library.blocks.map { it.name } + library.unreadable.map { it.name } + reached.map { it.name.orEmpty() }) else name
    }
    return names
}

private fun MyBlocks.validateNameOf(block: MyBlock): Rejection? = unreadable.firstOrNull { it.name.equals(block.name, ignoreCase = true) }?.let(::unreadable)
    ?: blocks.firstOrNull { it.name != block.name && it.name.equals(block.name, ignoreCase = true) }?.let { Rejection(MyBlockProblem.NAME_DIFFERS_ONLY_IN_CASE, block.name, it.name) }

/**
 * Why those of [this] library that stay couldn't call [added] in place of what they call now.
 */
private fun MyBlocks.validateReplacing(added: List<MyBlock>): Rejection? {
    if (added.isEmpty()) return null
    val names = added.mapTo(HashSet()) { it.name }
    added.forEach { block ->
        val there = this[block.name] ?: return@forEach
        if (!block.isCalledLike(there.definition)) {
            callersOf(block.name).firstOrNull { it.name !in names }?.let { return Rejection(MyBlockProblem.CALLED_DIFFERENTLY, block.name, it.name) }
        }
    }
    val after = with(added)
    CustomBlockCalls(listOf(ProjectCustomBlocks.standIn(after.blocks.map { it.definition }))).firstRecursive()
        ?.let { recursive -> return Rejection(MyBlockProblem.CALLED_DIFFERENTLY, added.last().name, recursive.name) }
    // Those added were checked in the project, so what can't wait is a call of one that stays.
    return after.scope.whyNotTakingTimeSince(scope)?.let { Rejection(MyBlockProblem.TAKES_TIME_NOW, added.last().name) }
}

/**
 * What [block] names that only the project has, as the user knows it, if anything: anything but its own values, and the
 * project custom Blocks it calls, which go with it.
 */
internal fun ProjectModel.whatIsOfProject(block: EventDefinition): String? {
    val own = (block.parameters + block.locals).mapTo(HashSet()) { it.name }
    block.nameUses.firstOrNull { use ->
        when {
            use.name.isEmpty() || !use.isUsed -> false
            use.kind == NamedKind.CUSTOM_BLOCK -> use.role != NameRole.DECLARES && (use.owner != null || KotlinWord.isNamedBy(use.name))
            use.kind == NamedKind.PARAMETER -> false
            // No shared custom Block may have one, which its validation says.
            use.kind == NamedKind.TIMER -> false
            use.kind == NamedKind.PROPERTY -> use.owner != null || use.name !in own
            else -> true
        }
    }?.let { use -> return listOfNotNull(use.owner?.ifEmpty { null }, use.name).joinToString(".") }
    block.blocks.firstNotNullOfOrNull { found -> found.placeValues.firstNotNullOfOrNull { ((it as? PlaceValue.Marker)?.name as? TextValue.Fixed)?.text?.ifEmpty { null } } }?.let { return it }
    val names = namesInKotlin - own
    return block.kotlinNames.firstNotNullOfOrNull(names::get)
}

/**
 * What Kotlin calls the things of the project: its types, members of the cast, custom Events, Managers' fields, own custom Blocks, and hand-written functions
 * that are Blocks, and what its resources are reached through, each with what the user knows it as.
 */
private val ProjectModel.namesInKotlin: Map<String, String>
    get() = managerTypes.associate { BlockScope.managerFieldOf(it.name) to it.name } + buildSet {
        add("Res")
        types.mapTo(this) { it.name }
        cast.mapTo(this) { it.name }
        customEvents.mapTo(this) { it.name }
        projectBlocks.mapNotNullTo(this) { it.name }
        words.mapTo(this) { it.functionName }
    }.associateWith { it }

private val EventDefinition.kotlinNames: Sequence<String>
    get() = blocks.asSequence().filterIsInstance<BlockDefinition.Kotlin>().flatMap { KotlinIdentifiers.find(it.code) }.filter { KotlinIdentifiers.isReachedThrough(it, receiver = null) }.map { it.name }

/**
 * What the Kotlin of [definitions] names that the project's hand-written files declare, and the custom Block naming it, if anything. Reads
 * the disk.
 */
internal fun CommandContext.handWrittenNameIn(definitions: List<EventDefinition>): Rejection? {
    val names = definitions.associateWith { definition -> definition.kotlinNames.toSet() - (definition.parameters + definition.locals).map { it.name }.toSet() }.filterValues { it.isNotEmpty() }
    if (names.isEmpty()) return null
    val declared = handWrittenKotlin().values.flatMapTo(HashSet()) { code -> topLevelDeclaration.findAll(code).map { it.groupValues[1] } }
    return names.firstNotNullOfOrNull { (definition, used) -> used.firstOrNull { it in declared }?.let { Rejection(MyBlockProblem.NAMES_PROJECT, definition.name.orEmpty(), it) } }
}

/**
 * A declaration at the start of a line, where those of a file itself are.
 */
private val topLevelDeclaration = Regex("""^(?:[a-z]+ +)*(?:fun|class|object|interface|val|var|typealias) +(?:<[^>]*> *)?(?:[\w.<>?]+\.)?(\w+)""", RegexOption.MULTILINE)
