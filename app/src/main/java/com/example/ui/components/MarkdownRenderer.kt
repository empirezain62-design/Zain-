package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalZsNexusColors
import kotlinx.coroutines.delay

internal data class NumberedCodeLine(
    val lineNumber: Int,
    val content: String
)

internal fun parseCodeLinesForDisplay(rawCode: String): List<NumberedCodeLine> {
    val normalized = rawCode
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .trimEnd('\n')
    val rawLines = if (normalized.isEmpty()) listOf("") else normalized.split('\n')
    return rawLines.mapIndexed { index, line ->
        NumberedCodeLine(lineNumber = index + 1, content = line)
    }
}

internal fun cleanCodeForCopy(rawCode: String): String {
    return rawCode
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .trimEnd('\n')
}

private sealed interface MarkdownBlock {
    data class TextBlock(val markdown: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
}

@Composable
fun MarkdownRenderer(
    content: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(content) { splitMarkdownBlocks(content) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.CodeBlock -> CodeBlockCard(
                    language = block.language,
                    code = block.code
                )

                is MarkdownBlock.TextBlock -> MarkdownParagraphs(
                    text = block.markdown
                )
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String
) {
    val colors = LocalZsNexusColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    val numberedLines = remember(code) { parseCodeLinesForDisplay(code) }
    val cleanCopyCode = remember(code) { cleanCodeForCopy(code) }
    val digitWidth = remember(numberedLines.size) {
        numberedLines.size.coerceAtLeast(1).toString().length
    }
    val lineNumbersText = remember(numberedLines, digitWidth) {
        numberedLines.joinToString("\n") { it.lineNumber.toString().padStart(digitWidth, ' ') }
    }
    val codeBodyText = remember(numberedLines) {
        numberedLines.joinToString("\n") { it.content }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.codeBackground)
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            colors.cyberCyan.copy(alpha = 0.45f),
                            colors.goldBorder,
                            colors.goldPrimary.copy(alpha = 0.45f)
                        )
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                colors.goldPrimary.copy(alpha = 0.14f),
                                colors.cyberCyan.copy(alpha = 0.08f)
                            )
                        )
                    )
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.emberCrimson.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.goldLight.copy(alpha = 0.85f))
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colors.cyberCyan.copy(alpha = 0.85f))
                        )
                    }
                    Text(
                        text = language.ifBlank { "code" }.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.goldLight
                    )
                }
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(cleanCopyCode))
                        copied = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("copy_code_block_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = "Copy code snippet",
                        tint = if (copied) colors.cyberCyan else colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            val dividerColor = colors.goldBorder
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text = lineNumbersText,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontFeatureSettings = "tnum",
                        textAlign = TextAlign.End,
                        textDirection = TextDirection.Ltr,
                        color = colors.goldPrimary.copy(alpha = 0.72f)
                    ),
                    softWrap = false,
                    modifier = Modifier
                        .padding(start = 10.dp, end = 10.dp)
                        .testTag("code_line_numbers")
                )

                Text(
                    text = codeBodyText,
                    style = TextStyle(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Start,
                        textDirection = TextDirection.Ltr,
                        color = colors.codeText
                    ),
                    softWrap = false,
                    modifier = Modifier
                        .weight(1f)
                        .drawBehind {
                            drawLine(
                                color = dividerColor,
                                start = Offset(0f, 0f),
                                end = Offset(0f, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 10.dp, end = 12.dp)
                        .testTag("code_block_content")
                )
            }
        }
    }
}

@Composable
private fun MarkdownParagraphs(text: String) {
    val colors = LocalZsNexusColors.current
    val lines = remember(text) { text.lines() }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            val isUrdu = remember(trimmed) { containsMostlyRtl(trimmed) }
            val layoutDir = if (isUrdu) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                when {
                    trimmed.startsWith("### ") -> {
                        Text(
                            text = parseInlineStyles(trimmed.removePrefix("### "), colors.goldLight, colors.codeBackground),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.goldLight,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }

                    trimmed.startsWith("## ") -> {
                        Text(
                            text = parseInlineStyles(trimmed.removePrefix("## "), colors.goldLight, colors.codeBackground),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.goldLight,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }

                    trimmed.startsWith("# ") -> {
                        Text(
                            text = parseInlineStyles(trimmed.removePrefix("# "), colors.goldLight, colors.codeBackground),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.goldLight,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                        )
                    }

                    trimmed.startsWith("> ") -> {
                        val borderColor = colors.cyberCyan
                        Text(
                            text = parseInlineStyles(trimmed.removePrefix("> "), colors.goldLight, colors.codeBackground),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textMuted,
                            modifier = Modifier
                                .fillMaxWidth()
                                .drawBehind {
                                    val x = if (layoutDir == LayoutDirection.Rtl) size.width - 2.dp.toPx() else 2.dp.toPx()
                                    drawLine(
                                        color = borderColor,
                                        start = Offset(x, 2f),
                                        end = Offset(x, size.height - 2f),
                                        strokeWidth = 3.dp.toPx()
                                    )
                                }
                                .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                        )
                    }

                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                        val itemBody = trimmed.drop(2)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "◆",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.cyberCyan,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                            Text(
                                text = parseInlineStyles(itemBody, colors.goldLight, colors.codeBackground),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Regex("^\\d+\\.\\s+.*").matches(trimmed) -> {
                        val dotIdx = trimmed.indexOf('.')
                        val prefix = trimmed.substring(0, dotIdx + 1)
                        val body = trimmed.substring(dotIdx + 1).trimStart()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = prefix,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.goldPrimary
                            )
                            Text(
                                text = parseInlineStyles(body, colors.goldLight, colors.codeBackground),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                        HorizontalDivider(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            color = colors.goldBorder
                        )
                    }

                    else -> {
                        Text(
                            text = parseInlineStyles(trimmed, colors.goldLight, colors.codeBackground),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private fun parseInlineStyles(
    input: String,
    accentColor: androidx.compose.ui.graphics.Color,
    inlineCodeBg: androidx.compose.ui.graphics.Color
): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < input.length) {
            when {
                input.startsWith("**", i) -> {
                    val end = input.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accentColor)) {
                            append(input.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(input[i])
                        i++
                    }
                }

                input[i] == '`' -> {
                    val end = input.indexOf('`', i + 1)
                    if (end != -1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFamily,
                                background = inlineCodeBg.copy(alpha = 0.78f),
                                color = accentColor,
                                fontSize = 13.sp
                            )
                        ) {
                            append(" ${input.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append(input[i])
                        i++
                    }
                }

                input[i] == '*' && !input.startsWith("**", i) -> {
                    val end = input.indexOf('*', i + 1)
                    if (end != -1 && end > i + 1) {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                            append(input.substring(i + 1, end))
                        }
                        i = end + 1
                    } else {
                        append(input[i])
                        i++
                    }
                }

                else -> {
                    append(input[i])
                    i++
                }
            }
        }
    }
}

private fun splitMarkdownBlocks(raw: String): List<MarkdownBlock> {
    val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
    val result = mutableListOf<MarkdownBlock>()
    val fenceRegex = Regex("```([^\\n`]*)\\n([\\s\\S]*?)```")
    var lastIndex = 0

    for (match in fenceRegex.findAll(normalized)) {
        if (match.range.first > lastIndex) {
            val textPart = normalized.substring(lastIndex, match.range.first).trim()
            if (textPart.isNotEmpty()) {
                result.add(MarkdownBlock.TextBlock(textPart))
            }
        }
        val lang = match.groupValues[1].trim()
        val code = cleanCodeForCopy(match.groupValues[2])
        result.add(MarkdownBlock.CodeBlock(language = lang, code = code))
        lastIndex = match.range.last + 1
    }

    if (lastIndex < normalized.length) {
        val remaining = normalized.substring(lastIndex)
        val unclosedMatch = Regex("^([\\s\\S]*?)```([^\\n`]*)\\n([\\s\\S]+)$").find(remaining.trimStart())
        if (unclosedMatch != null) {
            val prefixText = unclosedMatch.groupValues[1].trim()
            if (prefixText.isNotEmpty()) {
                result.add(MarkdownBlock.TextBlock(prefixText))
            }
            val lang = unclosedMatch.groupValues[2].trim()
            val code = cleanCodeForCopy(unclosedMatch.groupValues[3])
            if (code.isNotEmpty()) {
                result.add(MarkdownBlock.CodeBlock(language = lang, code = code))
            }
        } else {
            val trimmedRemaining = remaining.trim()
            if (trimmedRemaining.isNotEmpty()) {
                result.add(MarkdownBlock.TextBlock(trimmedRemaining))
            }
        }
    }

    if (result.isEmpty() && normalized.isNotBlank()) {
        result.add(MarkdownBlock.TextBlock(normalized))
    }
    return result
}

private fun containsMostlyRtl(text: String): Boolean {
    var rtlCount = 0
    var ltrCount = 0
    for (ch in text) {
        when (ch) {
            in '\u0600'..'\u06FF', in '\u0750'..'\u077F' -> rtlCount++
            in 'A'..'Z', in 'a'..'z' -> ltrCount++
        }
    }
    return rtlCount > ltrCount && rtlCount > 0
}
