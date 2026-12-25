/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * What [dialogue] is saying and what the player can choose, at the bottom of the game: a tap goes on, or picks a choice. A
 * game drawing them itself turns it off with [GeneratedDialogue.showsTextBox].
 *
 * @param portrait Draws a speaker's portrait, by its [GeneratedLineSpeaker.portrait].
 */
@Composable
fun GeneratedConversationBox(
    dialogue: GeneratedDialogue,
    windowInsets: WindowInsets,
    portrait: @Composable (String) -> Unit = {},
) {
    val line = dialogue.line
    val choices = dialogue.choices
    if (line == null && choices.isEmpty()) return
    Box(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(windowInsets).padding(16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(boxColor)
                // While there are choices a tap beside them would pick one the player didn't mean.
                .then(if (choices.isEmpty()) Modifier.onTap(dialogue::advance) else Modifier)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            line?.let { SaidLine(it, dialogue, portrait) }
            choices.forEachIndexed { index, choice -> OfferedChoice(dialogue.textOf(choice), isHighlighted = index == dialogue.highlightedChoice) { dialogue.choose(index) } }
        }
    }
}

/**
 * What Actors say in passing, each above its Actor.
 */
@Composable
fun GeneratedRemarks(speech: GeneratedSpeech) {
    val remarks = speech.remarks
    if (remarks.isEmpty()) return
    Box(
        modifier = Modifier.fillMaxSize().clipToBounds(),
    ) {
        remarks.forEach { remark ->
            BasicText(
                modifier = Modifier
                    .layout { measurable, constraints ->
                        val words = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            val top = speech.topOf(remark)
                            words.place((top.x - words.width / 2).roundToInt(), (top.y - words.height - 8.dp.toPx()).roundToInt())
                        }
                    }
                    .widthIn(max = 240.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(boxColor)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                text = speech.textOf(remark.line),
                style = remarkStyle,
            )
        }
    }
}

@Composable
private fun SaidLine(
    line: GeneratedLine,
    dialogue: GeneratedDialogue,
    portrait: @Composable (String) -> Unit,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    line.speaker?.portrait?.let { portraitName ->
        Box(
            modifier = Modifier.size(64.dp),
            contentAlignment = Alignment.Center,
        ) {
            portrait(portraitName)
        }
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        line.speaker?.let { BasicText(text = dialogue.nameOf(it), style = nameStyle) }
        SaidText(dialogue.textOf(line), dialogue)
    }
}

/**
 * All of [text], what isn't said yet of it unseen, so that a word doesn't jump to the next line halfway through.
 */
@Composable
private fun SaidText(
    text: String,
    dialogue: GeneratedDialogue,
) {
    val said = (text.length * dialogue.saidPart).toInt()
    BasicText(
        text = remember(text, said) {
            AnnotatedString(text, if (said < text.length) listOf(AnnotatedString.Range(SpanStyle(color = Color.Transparent), said, text.length)) else emptyList())
        },
        style = textStyle,
    )
}

@Composable
private fun OfferedChoice(
    text: String,
    isHighlighted: Boolean,
    onChosen: () -> Unit,
) = BasicText(
    modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .background(if (isHighlighted) highlightedColor else choiceColor)
        .onTap(onChosen)
        .padding(horizontal = 12.dp, vertical = 10.dp),
    text = text,
    style = textStyle,
)

/**
 * A tap without taking the keyboard from the game, as a button would.
 */
private fun Modifier.onTap(action: () -> Unit) = semantics {
    role = Role.Button
    onClick {
        action()
        true
    }
}.pointerInput(action) { detectTapGestures { action() } }

private val boxColor = Color(0xE6182028)
private val choiceColor = Color(0x22FFFFFF)
private val highlightedColor = Color(0x55FFFFFF)
private val nameStyle = TextStyle(color = Color(0xFFFFD080), fontSize = 16.sp, fontWeight = FontWeight.Bold)
private val remarkStyle = TextStyle(color = Color.White, fontSize = 14.sp)
private val textStyle = TextStyle(color = Color.White, fontSize = 18.sp)
