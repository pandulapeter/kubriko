/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CallsCustomBlock
import com.pandulapeter.kubrikoCreator.actors.CustomBlockCall
import com.pandulapeter.kubrikoCreator.actors.CustomBlockIcon
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import com.pandulapeter.kubrikoCreator.actors.actorsFor
import com.pandulapeter.kubrikoCreator.actors.actorsGivenTo
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.actors.fixedText
import com.pandulapeter.kubrikoCreator.actors.signaturesOf
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.actors.withCall
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordHistory
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_value
import kubriko.creator.generated.resources.block_property_of_manager
import kubriko.creator.generated.resources.custom_block_choose
import kubriko.creator.generated.resources.custom_block_of_manager
import kubriko.creator.generated.resources.custom_block_own_default
import org.jetbrains.compose.resources.stringResource

/**
 * A custom Block a call can choose: one the type has or inherits ([manager] null), or a Manager type's.
 */
internal data class CallableCustomBlock(
    val signature: CustomBlockSignature,
    val manager: String?,
) {
    /**
     * A call of it, giving its parameters nothing yet, so each gets its starting value.
     */
    fun toCall() = BlockDefinition.CallBlock(block = signature.name, manager = manager)

    /**
     * Whether [call] calls it.
     */
    fun isCalledBy(call: CallsCustomBlock) = call.block == signature.name && call.manager == manager

    /**
     * Whether a Block can call it, rather than only a value or a condition read it.
     */
    val isBlock get() = signature.word?.isProperty != true

    /**
     * The accent it is drawn with: its palette category's, or the Custom Blocks one for a category of the project's own.
     */
    val accent get() = (signature.paletteCategory?.let(BlockCategory::of) ?: BlockCategory.CUSTOM).accent

    val icon get() = (signature.icon ?: CustomBlockIcon.BLOCK).drawable

    /**
     * Whether it is the custom Block [event] is, which calling would run again from inside itself.
     */
    fun isCalledFrom(event: EventDefinition) = event.type.isCustomBlock && manager == null && event.name == signature.name
}

/**
 * The custom Blocks the Blocks of [scope] can call: the type's own and inherited ones, then each other Manager type's.
 */
internal fun callableCustomBlocks(scope: BlockScope): List<CallableCustomBlock> =
    scope.customBlocks.map { CallableCustomBlock(it, manager = null) } +
        scope.managerTypes.filter { it.name != scope.typeName }.flatMap { manager -> signaturesOf(manager).map { CallableCustomBlock(it, manager.name) } }

/**
 * Whether [block] can be where [this] scope is, as far as taking time goes: one that doesn't, or one in a place that can
 * wait for it, which only the type's own custom Blocks that take time can be called from.
 */
internal fun BlockScope.canHoldTakingTime(block: BlockDefinition) = !block.takesTime(this) || (waitProblem == null && (block !is BlockDefinition.CallBlock || isOwn(block.manager)))

/**
 * Whether a call of [customBlock] can be where [this] scope is ([canHoldTakingTime]).
 */
internal fun BlockScope.canWaitFor(customBlock: CallableCustomBlock) = canHoldTakingTime(customBlock.toCall())

/**
 * The accent [block] is drawn with: a call's is the custom Block's among [customBlocks] it calls, every other Block's
 * its category's.
 */
internal fun blockAccent(block: BlockDefinition, customBlocks: List<CallableCustomBlock>) =
    (block as? BlockDefinition.CallBlock)?.let { call -> customBlocks.firstOrNull { it.isCalledBy(call) } }?.accent ?: BlockKind.of(block).category.accent

/**
 * The icon [block] is drawn with, as [blockAccent] decides its accent.
 */
internal fun blockIcon(block: BlockDefinition, customBlocks: List<CallableCustomBlock>) =
    (block as? BlockDefinition.CallBlock)?.let { call -> customBlocks.firstOrNull { it.isCalledBy(call) } }?.icon ?: BlockKind.of(block).icon

/**
 * How [callable] reads in the palette: its sentence, its parameters' names set apart, or its name; a Manager type's
 * saying whose it is.
 */
@Composable
internal fun readingOf(callable: CallableCustomBlock): AnnotatedString {
    val sentence = callable.signature.sentence ?: return AnnotatedString(nameOf(callable))
    val parameterStyle = SpanStyle(fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val owner = callable.manager?.takeUnless { callable.isMyBlock }?.let { stringResource(Res.string.custom_block_of_manager, it) }
    return buildAnnotatedString {
        CustomBlockSentence.partsOf(sentence, callable.signature.parameters).forEach { part ->
            when (part) {
                is CustomBlockSentence.Part.Words -> append(part.text)
                is CustomBlockSentence.Part.Parameter -> withStyle(parameterStyle) { append(part.parameter.name) }
            }
        }
        owner?.let { withStyle(parameterStyle) { append(" $it") } }
    }
}

@Composable
private fun nameOf(callable: CallableCustomBlock) =
    callable.manager?.takeUnless { callable.isMyBlock }?.let { stringResource(Res.string.block_property_of_manager, callable.signature.name, it) }
        ?: callable.signature.word?.functionName
        ?: callable.signature.name

/**
 * [this] call calling [callable] instead, keeping what it gave the parameters the new one has of the same kind.
 */
internal fun CustomBlockCall.calling(callable: CallableCustomBlock) = copy(
    block = callable.signature.name,
    manager = callable.manager,
    arguments = arguments.filter { argument -> callable.signature.parameters.any { it.name == argument.parameter && PropertyKind.of(it) == argument.kind } },
)

internal fun BlockDefinition.CallBlock.calling(callable: CallableCustomBlock) = withCall(call.calling(callable))

/**
 * [this] call giving [parameter] [argument], in place of what it gave it before.
 */
internal fun CustomBlockCall.withArgument(parameter: PropertyDefinition, argument: BlockArgument) = copy(
    arguments = arguments.filter { it.parameter != parameter.name } + argument,
)

/**
 * The parameters of a call Block ([CustomBlockCallFields]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CallBlockParameters(
    block: BlockDefinition.CallBlock,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    CustomBlockCallFields(block.call, result = null, scope = scope) { onBlockChange(block.withCall(it)) }
}

/**
 * What a call of a custom Block says, as siblings in the row around it: which custom Block it calls (of those with
 * [result], if it reads one), then its sentence with a field for each parameter it names, and a field for each other
 * parameter, named after it, each showing the parameter's starting value until the call gives it another.
 */
@Composable
internal fun CustomBlockCallFields(
    call: CustomBlockCall,
    result: CustomBlockResult?,
    scope: BlockScope,
    onCallChange: (CustomBlockCall) -> Unit,
) {
    val callables = callableCustomBlocks(scope).filter { if (result == null) it.isBlock else it.signature.result == result }
    val chosen = callables.firstOrNull { it.signature.name == call.block && it.manager == call.manager }
    SearchableChoiceButton(
        label = when {
            chosen != null -> nameOf(chosen)
            call.block.isNotEmpty() -> missingChoiceLabel(LocalKotlinWordHistory.current.sentenceOf(call.block) ?: call.block)
            else -> stringResource(Res.string.custom_block_choose)
        },
        options = callables,
        optionText = { nameOf(it) },
        onSelected = { onCallChange(call.calling(it)) },
        isMissing = chosen == null && call.block.isNotEmpty(),
    )
    val signature = chosen?.signature ?: return
    fun isOwnDefault(parameter: PropertyDefinition) = signature.word?.hasOwnDefaultFor(parameter.name) == true && call.arguments.none { it.parameter == parameter.name }
    fun choicesOf(parameter: PropertyDefinition) = signature.word?.choicesOf(parameter.name).orEmpty()
    val onArgumentChange = { parameter: PropertyDefinition, argument: BlockArgument -> onCallChange(call.withArgument(parameter, argument)) }
    fun actorsFor(parameter: PropertyDefinition) = signature.word?.let { scope.actorsFor(it, parameter.name) }.orEmpty()
    val actorsGiven = signature.word?.let { scope.actorsGivenTo(it, call.arguments) }.orEmpty()
    fun startingArgumentOf(parameter: PropertyDefinition) =
        if (parameter is PropertyDefinition.Actor) BlockArgument.Actor(parameter.name, actorsGiven[parameter.name] ?: actorsFor(parameter).firstOrNull() ?: ActorValue.OTHER) else BlockArgument.defaultOf(parameter)
    fun argumentOf(parameter: PropertyDefinition) =
        call.arguments.firstOrNull { it.parameter == parameter.name && it.kind == PropertyKind.of(parameter) } ?: startingArgumentOf(parameter)
    signature.sentence?.let { sentence ->
        CustomBlockSentence.partsOf(sentence, signature.parameters).forEach { part ->
            when (part) {
                is CustomBlockSentence.Part.Words -> Text(text = part.text.trim(), style = MaterialTheme.typography.bodyMedium)
                is CustomBlockSentence.Part.Parameter -> if (isOwnDefault(part.parameter)) {
                    OwnDefaultButton(part.parameter, startingArgumentOf(part.parameter), onArgumentChange)
                } else {
                    argumentOf(part.parameter)?.let { ArgumentValueField(it, scope, choicesOf(part.parameter), actorsFor(part.parameter)) { changed -> onArgumentChange(part.parameter, changed) } }
                }
            }
        }
    }
    CustomBlockSentence.parametersAfter(signature.sentence, signature.parameters).forEach { parameter ->
        if (isOwnDefault(parameter)) OwnDefaultButton(parameter, startingArgumentOf(parameter), onArgumentChange) else argumentOf(parameter)?.let { ArgumentField(parameter, it, scope, choicesOf(parameter), actorsFor(parameter)) { changed -> onArgumentChange(parameter, changed) } }
    }
}

/**
 * Stands for the value of [parameter] while a hand-written function's own default is used, and gives it [argument] when clicked.
 */
@Composable
private fun OwnDefaultButton(parameter: PropertyDefinition, argument: BlockArgument?, onArgumentChange: (PropertyDefinition, BlockArgument) -> Unit) =
    TextButton(onClick = { argument?.let { onArgumentChange(parameter, it) } }) {
        Text(stringResource(Res.string.custom_block_own_default, parameter.name))
    }

/**
 * The value a call or a Send gives [parameter], named after it: one of [choices], if there are any, or of [actors], for an Actor.
 */
@Composable
internal fun ArgumentField(
    parameter: PropertyDefinition,
    argument: BlockArgument,
    scope: BlockScope,
    choices: List<String> = emptyList(),
    actors: List<ActorValue> = emptyList(),
    onArgumentChange: (BlockArgument) -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        text = parameter.name,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ArgumentValueField(argument, scope, choices, actors, onArgumentChange)
}

/**
 * The field of the value a call gives a parameter, of its kind, or the choice of one of [choices], if there are any, or of
 * [actors], for an Actor.
 */
@Composable
private fun ArgumentValueField(
    argument: BlockArgument,
    scope: BlockScope,
    choices: List<String>,
    actors: List<ActorValue>,
    onArgumentChange: (BlockArgument) -> Unit,
) = when (argument) {
    is BlockArgument.Number -> NumberValueField(
        label = Res.string.block_parameter_value,
        value = argument.value,
        scope = scope,
        role = NumberRole.VALUE,
        onValueChange = { onArgumentChange(argument.copy(value = it)) },
    )
    is BlockArgument.Text -> if (choices.isEmpty()) {
        TextValueField(argument.value, scope, fieldWidth = 140.dp) { onArgumentChange(argument.copy(value = it)) }
    } else {
        val isMissing = argument.fixedText !in choices
        SearchableChoiceButton(
            label = argument.fixedText.orEmpty().let { if (isMissing) missingChoiceLabel(it) else it },
            options = choices,
            optionText = { it },
            onSelected = { onArgumentChange(argument.copy(value = TextValue.Fixed(it))) },
            isMissing = isMissing,
        )
    }
    is BlockArgument.Toggle -> ToggleValueField(argument.value, scope, onValueChange = { onArgumentChange(argument.copy(value = it)) }) { isOn ->
        Switch(checked = isOn, onCheckedChange = { onArgumentChange(argument.copy(value = ToggleValue.Fixed(it))) })
    }
    is BlockArgument.Color -> ColorValueField(
        value = argument.value,
        scope = scope,
        onValueChange = { onArgumentChange(argument.copy(value = it)) },
    )
    is BlockArgument.ActorType -> ActorTypeValueField(argument.value, scope) { onArgumentChange(argument.copy(value = it)) }
    is BlockArgument.Sound -> SoundValueField(argument.value, scope) { onArgumentChange(argument.copy(value = it)) }
    is BlockArgument.Music -> MusicValueField(argument.value, scope) { onArgumentChange(argument.copy(value = it)) }
    is BlockArgument.Scene -> SceneValueField(argument.value, scope) { onArgumentChange(argument.copy(value = it)) }
    is BlockArgument.Key -> KeyValueField(argument.value, scope) { onArgumentChange(argument.copy(value = it)) }
    is BlockArgument.Actor -> ActorValueField(argument.value, actors, scope) { onArgumentChange(argument.copy(value = it)) }
    is BlockArgument.Place -> PlaceValueField(argument.value, scope) { onArgumentChange(argument.copy(value = it)) }
}
