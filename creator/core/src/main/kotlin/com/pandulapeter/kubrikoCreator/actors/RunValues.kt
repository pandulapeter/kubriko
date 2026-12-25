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
 * A fixed value one of a run of Blocks takes, which a custom Block made of the run can take as a parameter instead.
 *
 * @param index Which of all the values of the run it is, in the order [withValues] reaches them.
 * @param blockIndex Which Block of the run takes it.
 * @param value The value, as an argument of no parameter yet.
 */
public data class RunValue(
    val index: Int,
    val blockIndex: Int,
    val value: BlockArgument,
)

/**
 * The fixed values these Blocks take, in order, without those naming nothing yet. The Actor type a Block adds with values for
 * its Properties isn't one of them, since only that type is known to have those.
 */
public fun List<BlockDefinition>.runValues(): List<RunValue> = buildList {
    withFixedValues { value -> null.also { add(value) } }
}

/**
 * These Blocks with each fixed value ([RunValue]) for which [parameterFor] names a parameter reading that instead.
 */
internal fun List<BlockDefinition>.withFixedValues(parameterFor: (RunValue) -> String?): List<BlockDefinition> {
    val transform = FixedValues(parameterFor)
    return mapIndexed { index, block ->
        transform.enter(index, block)
        block.withValues(transform)
    }
}

private class FixedValues(private val parameterFor: (RunValue) -> String?) : ValueTransform {
    private var next = 0
    private var blockIndex = 0
    private var givesNewActorValues = false

    fun enter(index: Int, block: BlockDefinition) {
        blockIndex = index
        givesNewActorValues = block is BlockDefinition.AddActor && block.arguments.isNotEmpty()
    }

    /**
     * The parameter to read instead of a value, counting it whether it is [fixed] or not, so that Blocks of one shape count alike.
     */
    private fun parameterOf(fixed: BlockArgument?): String? {
        val index = next++
        return fixed?.let { parameterFor(RunValue(index, blockIndex, it)) }
    }

    override fun number(value: NumberValue, role: NumberRole) =
        parameterOf((value as? NumberValue.Fixed)?.let { BlockArgument.Number(UNNAMED, it) })?.let { NumberValue.Property(it) } ?: value

    override fun color(value: ColorValue) = parameterOf((value as? ColorValue.Fixed)?.let { BlockArgument.Color(UNNAMED, it) })?.let { ColorValue.Property(it) } ?: value

    override fun actorType(value: ActorTypeValue, role: NameRole) =
        parameterOf((value as? ActorTypeValue.Fixed)?.takeIf { it.name.isNotEmpty() && !(givesNewActorValues && role == NameRole.ADDS) }?.let { BlockArgument.ActorType(UNNAMED, it) })
            ?.let { ActorTypeValue.Property(it) } ?: value

    override fun text(value: TextValue) = parameterOf((value as? TextValue.Fixed)?.let { BlockArgument.Text(UNNAMED, it) })?.let { TextValue.Property(it) } ?: value

    override fun toggle(value: ToggleValue) = parameterOf((value as? ToggleValue.Fixed)?.let { BlockArgument.Toggle(UNNAMED, it) })?.let { ToggleValue.Property(it) } ?: value

    override fun sound(value: SoundValue, role: NameRole) =
        parameterOf((value as? SoundValue.Fixed)?.takeIf { it.path.isNotEmpty() }?.let { BlockArgument.Sound(UNNAMED, it) })?.let { SoundValue.Property(it) } ?: value

    override fun music(value: MusicValue, role: NameRole) =
        parameterOf((value as? MusicValue.Fixed)?.takeIf { it.path.isNotEmpty() }?.let { BlockArgument.Music(UNNAMED, it) })?.let { MusicValue.Property(it) } ?: value

    override fun scene(value: SceneValue, role: NameRole) =
        parameterOf((value as? SceneValue.Fixed)?.takeIf { it.name.isNotEmpty() }?.let { BlockArgument.Scene(UNNAMED, it) })?.let { SceneValue.Property(it) } ?: value

    override fun key(value: KeyValue) = parameterOf((value as? KeyValue.Fixed)?.let { BlockArgument.Key(UNNAMED, it) })?.let { KeyValue.Property(it) } ?: value

    private companion object {
        const val UNNAMED = ""
    }
}
