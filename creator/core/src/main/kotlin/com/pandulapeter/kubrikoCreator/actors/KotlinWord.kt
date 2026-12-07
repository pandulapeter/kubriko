/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * A hand-written Kotlin function or property of the project that says what it is called in Blocks (`@BlockSentence`), which
 * every type it fits calls, or reads, as it does a custom Block.
 *
 * @param qualifiedName The function's package and name, which calls name it by, so no custom Block shares it.
 * @param receiver The class it extends (`Positionable`), or null for a function of its own.
 * @param path The file it is in, from the project's root.
 * @param owner The class or interface it is a member of, or null for a top-level one.
 * @param parents The hand-written parents that have it as a member, whose types' Blocks can call it.
 * @param isProperty Whether it is a property, which only values and conditions read.
 * @param isInManager Whether its [owner] is a hand-written Manager, which every type can reach.
 * @param isProtected Whether only its [owner] and the classes extending that can call it.
 * @param isEvent Whether it is an open member (`@EventSentence`) that the types of its [parents] have an Event for, rather than one Blocks call.
 * @param step The name of the function beside it that a routine calls every frame, from the one it calls this, until it returns
 *   false, which makes its Block take time; null for one that is done as soon as it is called.
 */
public data class KotlinWord(
    val qualifiedName: String,
    val receiver: String?,
    val path: String,
    val parameters: List<Parameter>,
    val sentence: String,
    val category: String? = null,
    val icon: CustomBlockIcon? = null,
    val description: String? = null,
    val result: CustomBlockResult? = null,
    val isProperty: Boolean = false,
    val owner: String? = null,
    val parents: Set<String> = emptySet(),
    val isEvent: Boolean = false,
    val isInManager: Boolean = false,
    val isProtected: Boolean = false,
    val isExpensive: Boolean = false,
    val step: String? = null,
) {
    /**
     * @param kotlinType The type the function takes, which the value a Block gives is converted to.
     * @param choices The entries of the enum [kotlinType] is, one of which a Block gives it as a fixed text, or none for any other type.
     * @param hasDefault Whether the function declares a default, which a call giving no value leaves to it.
     * @param isDefaultKnown Whether [definition] starts as that default, rather than one only the function knows.
     */
    public data class Parameter(
        val definition: PropertyDefinition,
        val kotlinType: String,
        val hasDefault: Boolean = false,
        val isDefaultKnown: Boolean = false,
        val choices: List<String> = emptyList(),
    )

    /**
     * What the function is called in code.
     */
    public val functionName: String get() = qualifiedName.substringAfterLast('.')

    /**
     * The full name of its [step], or null if it has none.
     */
    public val stepQualifiedName: String? get() = step?.let { qualifiedName.substringBeforeLast('.') + "." + it }

    /**
     * What the parameter called [parameter] can be, or none when it isn't one of a few.
     */
    public fun choicesOf(parameter: String): List<String> = parameters.firstOrNull { it.definition.name == parameter }?.choices.orEmpty()

    /**
     * Whether a call giving [parameter] no value leaves it to a default only the function knows.
     */
    public fun hasOwnDefaultFor(parameter: String): Boolean = parameters.any { it.definition.name == parameter && it.hasDefault && !it.isDefaultKnown }

    /**
     * Whether the Blocks of [type] can call it: one extending a generated class only where the Blocks
     * are generated into that class or one extending it, which for a type with children is its base class.
     */
    public fun fits(type: BlockTypeDefinition, family: ActorTypeFamily): Boolean = takesActorsOf(family) && isMemberIn(type, family) && when (receiver) {
        null, in receivers.getValue(type.kind) -> true
        else -> receiver == (if (family.hasChildren(type.name)) type.name + BlockTypeNaming.BASE_SUFFIX else type.name) ||
            (type.kind == BlockTypeKind.ACTOR && family.ancestorsOf(type.name).any { receiver == it + BlockTypeNaming.BASE_SUFFIX })
    }

    private fun isMemberIn(type: BlockTypeDefinition, family: ActorTypeFamily) = owner == null || isInManager || KotlinParent.nameFor(type, family)?.let { it in parents } == true

    /**
     * Whether every Actor it needs is of a class [family] has, rather than one of another generated class.
     */
    private fun takesActorsOf(family: ActorTypeFamily) = parameters.none { !it.hasDefault && it.isActorOf(family) == false }

    /**
     * Whether an Actor of [family] can be this parameter, or null when it takes no Actor.
     */
    private fun Parameter.isActorOf(family: ActorTypeFamily) =
        if (definition is PropertyDefinition.Actor) kotlinType in actorTraits || actorTypeOfClass(kotlinType, family) != null else null

    /**
     * [this] without the parameters of a class no Actor has, which their defaults fill in.
     */
    private fun withoutUnknownActors(family: ActorTypeFamily) = copy(parameters = parameters.filter { it.isActorOf(family) != false })

    /**
     * The parameter taking the Actor an Event reaches as its other one, if any.
     */
    internal val actorParameter: Parameter? get() = parameters.firstOrNull { it.definition is PropertyDefinition.Actor }

    /**
     * An Event's function as the custom Event that Events react to, whose sender is the Actor it takes.
     */
    public val asCustomEvent: CustomEventDefinition
        get() = CustomEventDefinition(
            name = qualifiedName,
            description = description,
            parameters = parameters.map { it.definition }.filterNot { it is PropertyDefinition.Actor },
            hasSender = actorParameter != null,
        )

    /**
     * What an Event's function reads as where nothing is filled in.
     */
    public val title: String get() = PropertyPlaceholders.withPlaceholdersAsText(sentence) { true }

    /**
     * The other Actor of the Blocks an Event's function runs in [family], if it takes one.
     */
    internal fun otherActorIn(family: ActorTypeFamily?): OtherActor? = actorParameter?.let { parameter -> OtherActor(family?.let { actorTypeOfClass(parameter.kotlinType, it) }) }

    /**
     * The function as calls see it.
     */
    public val signature: CustomBlockSignature
        get() = CustomBlockSignature(
            owner = path,
            name = qualifiedName,
            parameters = parameters.map { it.definition },
            description = description,
            sentence = sentence,
            category = category,
            icon = icon,
            result = result,
            word = this,
        )

    public companion object {

        /**
         * What owns the words where a custom Block's type does: no type can have this name, as [ProjectCustomBlocks.TYPE_NAME].
         */
        public const val OWNER: String = "kotlin"

        /**
         * Whether a call naming [name] calls a word rather than a custom Block, whose names have no package.
         */
        public fun isNamedBy(name: String): Boolean = '.' in name

        internal const val ACTOR_CLASS = "Actor"

        /**
         * What every generated Actor is.
         */
        internal val actorTraits = setOf(ACTOR_CLASS, "Positionable", "Visible", "Batched")

        /**
         * The Actor type of [family] whose Actors, or whose family's, are instances of the generated class [name], or null when
         * none is.
         */
        internal fun actorTypeOfClass(name: String, family: ActorTypeFamily): String? {
            val base = name.removeSuffix(BlockTypeNaming.BASE_SUFFIX)
            return if (base != name) base.takeIf(family::hasChildren) else name.takeIf { family.definitionOf(it)?.isOnlyParent == false }
        }

        /**
         * What every generated class of each kind is, so that a function extending one of these can be called on it.
         */
        private val receivers = mapOf(
            BlockTypeKind.ACTOR to actorTraits,
            BlockTypeKind.MANAGER to setOf("Manager"),
        )

        /**
         * Those of [words] the Blocks of [type] can call ([fits]).
         */
        public fun signaturesCalledBy(type: BlockTypeDefinition, family: ActorTypeFamily, words: List<KotlinWord>): List<CustomBlockSignature> =
            words.filter { !it.isEvent && it.fits(type, family) }.map { it.withoutUnknownActors(family).signature }

        /**
         * The full names of those of [words] whose Blocks take time ([step]), whichever types they fit, so a family decides
         * which of its custom Blocks take time ([customBlocksTakingTime]) as one.
         */
        public fun takingTime(words: List<KotlinWord>): Set<String> = words.filter { it.step != null }.mapTo(HashSet()) { it.qualifiedName }

        /**
         * Those of [words] that are Events, for [type].
         */
        public fun eventsReceivedBy(type: BlockTypeDefinition, family: ActorTypeFamily, words: List<KotlinWord>): List<KotlinWord> =
            words.filter { it.isEvent && it.fits(type, family) }

        /**
         * [customEvents] with those of [words] that are Events, for what reads what any Event gives its Blocks.
         */
        public fun withEventsOf(words: List<KotlinWord>, customEvents: List<CustomEventDefinition>): List<CustomEventDefinition> =
            customEvents + words.filter { it.isEvent }.map { it.asCustomEvent }

        /**
         * [words] with their categories in the spelling the custom Blocks of [types], or a word before them, already use.
         */
        public fun withCategoriesOf(types: List<BlockTypeDefinition>, words: List<KotlinWord>): List<KotlinWord> {
            val categories = CustomBlockCategories.ownCategoriesOf(types).toMutableSet()
            return words.map { word -> word.copy(category = CustomBlockCategories.canonicalOf(word.category, categories)?.also(categories::add)) }
        }
    }
}
