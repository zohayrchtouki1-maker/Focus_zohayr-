package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

/**
 * Clean RTL-safe Markdown renderer for Tomato AI chat bubbles.
 * - Parses **bold**, *italic*, `code`, bullet lists (- / * / •), and numbered lists.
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
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").split("\n") }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            when {
                trimmed.isEmpty() -> {
                    // Subtle paragraph spacing
                }
                trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ") -> {
                    val heading = trimmed.removePrefix("### ").removePrefix("## ").removePrefix("# ").trim()
                    Text(
                        text = parseInlineMarkdown(heading, boldByDefault = true),
                        color = color,
                        fontSize = (fontSize.value + 1f).sp,
                        lineHeight = lineHeight,
                        fontWeight = FontWeight.Bold
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val itemBody = trimmed.drop(2).trim()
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
                            text = parseInlineMarkdown(itemBody),
                            color = color,
                            fontSize = fontSize,
                            lineHeight = lineHeight,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(rawLine),
                        color = color,
                        fontSize = fontSize,
                        lineHeight = lineHeight
                    )
                }
            }
        }
    }
}

private fun parseInlineMarkdown(
    input: String,
    boldByDefault: Boolean = false
): AnnotatedString = buildAnnotatedString {
    var i = 0
    val len = input.length
    while (i < len) {
        when {
            // **bold**
            i + 1 < len && input[i] == '*' && input[i + 1] == '*' -> {
                val end = input.indexOf("**", startIndex = i + 2)
                if (end != -1) {
                    val inner = input.substring(i + 2, end)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(inner.replace("**", ""))
                    }
                    i = end + 2
                } else {
                    // Unmatched **: skip it instead of rendering raw asterisks
                    i += 2
                }
            }
            // `code`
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
            // *italic* (only when not preceded/followed by space as a bullet)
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
