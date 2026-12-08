package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DarkOutline
import com.example.ui.theme.DarkSurfaceVariant

private sealed class MarkdownBlock {
    data class Heading(val text: String) : MarkdownBlock()
    data class Bullet(val text: String) : MarkdownBlock()
    data class Numbered(val number: String, val text: String) : MarkdownBlock()
    data class Table(val headers: List<String>, val rows: List<List<String>>) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
}

/**
 * Clean RTL-safe Markdown renderer for Tomato AI chat bubbles.
 * - Parses **bold**, *italic*, `code`, bullet lists (- / * / •), numbered lists, and Markdown tables.
 * - Strips any unmatched/stray `**` asterisks so raw asterisks never appear around Arabic text or quotes.
 */
@Composable
fun TomatoMarkdownText(
    markdown: String,
    color: Color,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 20.sp,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    Text(
                        text = parseInlineMarkdown(block.text, boldByDefault = true),
                        color = color,
                        fontSize = (fontSize.value + 1f).sp,
                        lineHeight = lineHeight,
                        fontWeight = FontWeight.Bold
                    )
                }
                is MarkdownBlock.Bullet -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "•",
                            color = color.copy(alpha = 0.85f),
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = parseInlineMarkdown(block.text),
                            color = color,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Numbered -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = block.number,
                            color = color.copy(alpha = 0.85f),
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = parseInlineMarkdown(block.text),
                            color = color,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                is MarkdownBlock.Table -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DarkSurfaceVariant,
                        border = BorderStroke(1.dp, DarkOutline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Column {
                            if (block.headers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    block.headers.forEach { cell ->
                                        Text(
                                            text = parseInlineMarkdown(cell, boldByDefault = true),
                                            color = color,
                                            fontSize = (fontSize.value - 1f).sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            block.rows.forEach { rowCells ->
                                HorizontalDivider(color = DarkOutline)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowCells.forEach { cell ->
                                        Text(
                                            text = parseInlineMarkdown(cell),
                                            color = color.copy(alpha = 0.92f),
                                            fontSize = (fontSize.value - 1f).sp,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = parseInlineMarkdown(block.text),
                        color = color,
                        fontSize = fontSize,
                        lineHeight = lineHeight
                    )
                }
            }
        }
    }
}

private fun parseMarkdownBlocks(markdown: String): List<MarkdownBlock> {
    val lines = markdown.replace("\r\n", "\n").split("\n")
    val blocks = mutableListOf<MarkdownBlock>()
    var idx = 0
    val numberedRegex = Regex("^(\\d+\\.)\\s+(.*)$")

    while (idx < lines.size) {
        val raw = lines[idx]
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            idx++
            continue
        }
        if (trimmed.startsWith("|") && trimmed.endsWith("|") && idx + 1 < lines.size) {
            val nextTrimmed = lines[idx + 1].trim()
            if (nextTrimmed.startsWith("|") && nextTrimmed.contains("---")) {
                val headers = trimmed.trim('|').split('|').map { it.trim() }
                val rows = mutableListOf<List<String>>()
                idx += 2
                while (idx < lines.size) {
                    val rowLine = lines[idx].trim()
                    if (!rowLine.startsWith("|")) break
                    rows.add(rowLine.trim('|').split('|').map { it.trim() })
                    idx++
                }
                blocks.add(MarkdownBlock.Table(headers, rows))
                continue
            }
        }

        val numMatch = numberedRegex.find(trimmed)
        when {
            trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                val heading = trimmed.removePrefix("### ").removePrefix("## ").removePrefix("# ").trim()
                blocks.add(MarkdownBlock.Heading(heading))
            }
            trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                blocks.add(MarkdownBlock.Bullet(trimmed.drop(2).trim()))
            }
            numMatch != null -> {
                blocks.add(MarkdownBlock.Numbered(numMatch.groupValues[1], numMatch.groupValues[2].trim()))
            }
            else -> {
                blocks.add(MarkdownBlock.Paragraph(raw))
            }
        }
        idx++
    }
    return blocks
}

private fun parseInlineMarkdown(
    input: String,
    boldByDefault: Boolean = false
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = input.length
    while (i < len) {
        when {
            i + 1 < len && input[i] == '*' && input[i + 1] == '*' -> {
                val end = input.indexOf("**", startIndex = i + 2)
                if (end != -1) {
                    val inner = input.substring(i + 2, end)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(inner.replace("**", ""))
                    }
                    i = end + 2
                } else {
                    i += 2
                }
            }
            input[i] == '`' -> {
                val end = input.indexOf('`', startIndex = i + 1)
                if (end != -1) {
                    val inner = input.substring(i + 1, end)
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = Color.White.copy(alpha = 0.08f)
                        )
                    ) {
                        append(inner)
                    }
                    i = end + 1
                } else {
                    append('`')
                    i += 1
                }
            }
            input[i] == '*' && i + 1 < len && !input[i + 1].isWhitespace() -> {
                val end = input.indexOf('*', startIndex = i + 1)
                if (end != -1 && end > i + 1) {
                    val inner = input.substring(i + 1, end)
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                        append(inner)
                    }
                    i = end + 1
                } else {
                    i += 1
                }
            }
            else -> {
                if (boldByDefault) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(input[i])
                    }
                } else {
                    append(input[i])
                }
                i += 1
            }
        }
    }
}
