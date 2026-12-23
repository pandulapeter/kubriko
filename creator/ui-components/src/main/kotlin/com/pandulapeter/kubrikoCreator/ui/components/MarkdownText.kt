/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * [text], written in Markdown, drawn as the blocks [MarkdownParser] reads from it ([StreamingMarkdown], so a streaming
 * message isn't read whole again for each chunk).
 *
 * @param links What its links point at, drawing some as chips and following clicks on the others; without it, a web
 *   address opens in the browser and any other link is only text.
 */
@Composable
public fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    links: MarkdownLinks? = null,
): Unit = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val streaming = remember { StreamingMarkdown() }
    val blocks = remember(text) { streaming.parse(text) }
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    val linkColor = MaterialTheme.colorScheme.primary
    val body = MaterialTheme.typography.bodyMedium
    blocks.forEach { block ->
        when (block) {
            is MarkdownBlock.Paragraph -> InlineText(block.text, body, codeBackground, linkColor, links)
            is MarkdownBlock.Heading -> InlineText(
                text = block.text,
                style = when (block.level) {
                    1 -> MaterialTheme.typography.titleLarge
                    2 -> MaterialTheme.typography.titleMedium
                    else -> MaterialTheme.typography.titleSmall
                },
                codeBackground = codeBackground,
                linkColor = linkColor,
                links = links,
            )
            is MarkdownBlock.ListItem -> Row(
                modifier = Modifier.padding(start = (block.depth * 16).dp),
            ) {
                Text(
                    modifier = Modifier.width(20.dp),
                    text = block.number?.let { "$it." } ?: BULLET,
                    style = body,
                )
                InlineText(block.text, body, codeBackground, linkColor, links)
            }
            is MarkdownBlock.Quote -> Row(
                modifier = Modifier.height(IntrinsicSize.Min),
            ) {
                Box(Modifier.width(3.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                InlineText(
                    modifier = Modifier.padding(start = 8.dp),
                    text = block.text,
                    style = body.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    codeBackground = codeBackground,
                    linkColor = linkColor,
                    links = links,
                )
            }
            is MarkdownBlock.Code -> Text(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(codeBackground, RoundedCornerShape(6.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(8.dp),
                text = block.text,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                softWrap = false,
            )
            MarkdownBlock.Rule -> HorizontalDivider()
            is MarkdownBlock.Image -> MarkdownImage(block, links?.imageFileOf(block.destination)) {
                InlineText("[${block.alt.ifBlank { block.destination }.replace("]", "\\]")}](${block.destination})", body, codeBackground, linkColor, links)
            }
            is MarkdownBlock.Table -> Table(block, body, codeBackground, linkColor, links)
        }
    }
}

@Composable
private fun Table(
    table: MarkdownBlock.Table,
    style: TextStyle,
    codeBackground: Color,
    linkColor: Color,
    links: MarkdownLinks?,
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp)),
) {
    (listOf(table.header) + table.rows).forEachIndexed { index, cells ->
        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            cells.forEach { cell ->
                InlineText(
                    modifier = Modifier.weight(1f),
                    text = cell,
                    style = if (index == 0) style.copy(fontWeight = FontWeight.SemiBold) else style,
                    codeBackground = codeBackground,
                    linkColor = linkColor,
                    links = links,
                )
            }
        }
    }
}

private const val BULLET = "•"
