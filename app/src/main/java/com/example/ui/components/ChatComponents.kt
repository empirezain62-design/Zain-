package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MessageEntity
import com.example.data.local.SearchSourceCodec
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import com.example.data.remote.SearchSource
import com.example.ui.i18n.AppLocalization
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.LocalZsNexusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class SuggestedPromptItem(
    val title: String,
    val prompt: String,
    val icon: ImageVector,
    val tag: String
)

private val defaultSuggestedPrompts = listOf(
    SuggestedPromptItem(
        title = "Study & Career Plan",
        prompt = "Create a clear 30-day study and skill roadmap for learning Python programming from scratch.",
        icon = Icons.Outlined.AutoAwesome,
        tag = "STRATEGY"
    ),
    SuggestedPromptItem(
        title = "اردو میں تحریر",
        prompt = "اردو میں مصنوعی ذہانت کے فوائد اور طلبہ کے لیے اہم نکات آسان الفاظ میں لکھیں۔",
        icon = Icons.Outlined.Language,
        tag = "اردو"
    ),
    SuggestedPromptItem(
        title = "Clean Code Helper",
        prompt = "Write a clean Kotlin Coroutines helper with error handling and explain each line.",
        icon = Icons.Outlined.Code,
        tag = "CODE"
    ),
    SuggestedPromptItem(
        title = "Roman Urdu Help",
        prompt = "Roman Urdu mein freelance career start karne ke best aur practical steps batayein.",
        icon = Icons.Outlined.Language,
        tag = "CAREER"
    )
)

@Composable
fun WelcomeScreen(
    settings: AppSettings,
    orbState: OrbState,
    rmsLevel: Float,
    onSelectPrompt: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit = {},
    strings: AppStrings = AppLocalization.forLanguage(settings.language),
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(4.dp))

        // Overlapping Neural Reactor Hero Centerpiece
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(196.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                colors.cyberCyan.copy(alpha = 0.14f),
                                colors.goldPrimary.copy(alpha = 0.20f),
                                colors.emberCrimson.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                GoldenAiOrb(
                    orbState = orbState,
                    rmsLevel = rmsLevel,
                    size = 166.dp
                )
            }

            LiveStatusBadge(
                orbState = orbState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 8.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = strings.appTitle,
            style = MaterialTheme.typography.displayLarge.copy(
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.goldLight,
                        colors.goldPrimary,
                        colors.cyberCyan,
                        colors.goldLight
                    )
                )
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = strings.brandTagline,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textMuted,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Tactical energy divider
        Row(
            modifier = Modifier
                .widthIn(max = 260.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, colors.cyberCyan.copy(alpha = 0.7f))
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colors.goldLight)
                    .border(1.dp, colors.emberCrimson, CircleShape)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(colors.emberCrimson.copy(alpha = 0.7f), Color.Transparent)
                        )
                    )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Active status chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = GroqModels.findById(settings.activeModelId)?.displayName ?: settings.activeModelId,
                accentColor = colors.goldLight
            )
            if (settings.isConfigured) {
                StatusPill(
                    label = strings.localKeyReadyPill,
                    accentColor = colors.cyberCyan
                )
            }
        }

        if (!settings.isConfigured) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                colors.glassSurface,
                                colors.cardElevated.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.emberCrimson.copy(alpha = 0.65f),
                                colors.goldLight.copy(alpha = 0.7f),
                                colors.cyberCyan.copy(alpha = 0.5f)
                            )
                        ),
                        shape = RoundedCornerShape(20.dp)
                    )
                    .hudCornerAccents(
                        primaryColor = colors.goldLight,
                        secondaryColor = colors.emberCrimson,
                        cornerLength = 12.dp
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            colors.emberCrimson.copy(alpha = 0.24f),
                                            colors.goldPrimary.copy(alpha = 0.22f)
                                        )
                                    )
                                )
                                .border(1.dp, colors.goldLight.copy(alpha = 0.55f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = "API key configuration",
                                tint = colors.goldLight,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = strings.configureApiTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.goldLight
                        )
                    }
                    Text(
                        text = strings.configureApiSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.goldPrimary,
                            contentColor = Color(0xFF050507)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("welcome_configure_api_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.configureApiButton, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.suggestedPromptsHeader,
                style = MaterialTheme.typography.labelSmall,
                color = colors.goldPrimary
            )
            Text(
                text = "COMMAND DECK",
                style = MaterialTheme.typography.labelSmall,
                color = colors.cyberCyan.copy(alpha = 0.85f)
            )
        }

        // Responsive 2-column Tactical Command Grid (falls back to 1-column on ultra-narrow screens)
        BoxWithConstraints(modifier = Modifier.widthIn(max = 620.dp).fillMaxWidth()) {
            val useTwoColumns = maxWidth >= 340.dp
            if (useTwoColumns) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    defaultSuggestedPrompts.chunked(2).forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEachIndexed { colIdx, item ->
                                val globalIdx = rowIdx * 2 + colIdx
                                CommandPromptTile(
                                    item = item,
                                    index = globalIdx,
                                    onClick = { onSelectPrompt(item.prompt) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    defaultSuggestedPrompts.forEachIndexed { index, item ->
                        CommandPromptTile(
                            item = item,
                            index = index,
                            onClick = { onSelectPrompt(item.prompt) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun CommandPromptTile(
    item: SuggestedPromptItem,
    index: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = 500f),
        label = "tile_press"
    )
    val accentColor = when (index % 4) {
        0 -> colors.goldLight
        1 -> colors.cyberCyan
        2 -> colors.emberCrimson
        else -> colors.goldPrimary
    }

    Surface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.52f),
                        colors.goldBorder
                    )
                ),
                shape = RoundedCornerShape(18.dp)
            )
            .hudCornerAccents(
                primaryColor = accentColor.copy(alpha = 0.8f),
                secondaryColor = colors.goldPrimary.copy(alpha = 0.45f),
                cornerLength = 9.dp
            )
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = accentColor),
                onClick = onClick
            )
            .testTag("suggested_prompt_$index"),
        color = colors.glassSurface,
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.16f))
                        .border(1.dp, accentColor.copy(alpha = 0.42f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = item.tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor
                    )
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = accentColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(
    label: String,
    accentColor: Color
) {
    val colors = LocalZsNexusColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                Brush.linearGradient(
                    colors = listOf(colors.cardElevated, colors.card)
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(accentColor.copy(alpha = 0.55f), colors.goldBorder)
                ),
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accentColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ChatMessageBubble(
    message: MessageEntity,
    isSpeakingThis: Boolean,
    onToggleSpeak: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetry: (() -> Unit)? = null,
    sources: List<SearchSource> = emptyList(),
    strings: AppStrings = AppLocalization.forLanguage(AssistantLanguage.ENGLISH),
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val clipboard = LocalClipboardManager.current
    var copied by remember(message.id) { mutableStateOf(false) }
    var showFullscreenImage by remember(message.id) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val isUser = message.role == "user"
    val decodedImage by produceState<ImageBitmap?>(initialValue = null, key1 = message.imageDataUri) {
        value = if (message.imageDataUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                decodeDataUriToImageBitmap(message.imageDataUri)
            }
        }
    }
    val userIsRtl = remember(message.content) { isTextMostlyRtl(message.content) }

    val previewBitmap = decodedImage
    if (showFullscreenImage && previewBitmap != null) {
        Dialog(
            onDismissRequest = { showFullscreenImage = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xF0050507))
                    .clickable { showFullscreenImage = false }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = "Expanded artwork preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                )
                IconButton(
                    onClick = { showFullscreenImage = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.cardElevated)
                        .border(1.dp, colors.goldLight.copy(alpha = 0.7f), CircleShape)
                        .testTag("close_fullscreen_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close image preview",
                        tint = colors.goldLight
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        if (isUser) {
            Box(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = 20.dp,
                            bottomEnd = 4.dp
                        )
                    )
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                colors.goldPrimary.copy(alpha = 0.28f),
                                colors.cardElevated,
                                colors.goldDeep.copy(alpha = 0.24f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(colors.goldLight.copy(alpha = 0.72f), colors.goldPrimary.copy(alpha = 0.35f))
                        ),
                        shape = RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = 20.dp,
                            bottomEnd = 4.dp
                        )
                    )
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val img = decodedImage
                    if (img != null) {
                        Image(
                            bitmap = img,
                            contentDescription = "Attached user image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showFullscreenImage = true }
                        )
                    }
                    CompositionLocalProvider(
                        LocalLayoutDirection provides if (userIsRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    ) {
                        Text(
                            text = message.content,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        } else {
            val borderBrush = if (message.isError) {
                Brush.linearGradient(listOf(CrimsonError.copy(alpha = 0.85f), colors.emberCrimson.copy(alpha = 0.45f)))
            } else {
                Brush.linearGradient(
                    listOf(
                        colors.cyberCyan.copy(alpha = 0.55f),
                        colors.goldLight.copy(alpha = 0.45f),
                        colors.goldBorder
                    )
                )
            }
            val accentStripeColor = if (message.isError) CrimsonError else colors.cyberCyan
            val bubbleShape = RoundedCornerShape(
                topStart = 6.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            )

            Box(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .clip(bubbleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.glassSurface,
                                colors.card.copy(alpha = 0.96f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = borderBrush,
                        shape = bubbleShape
                    )
                    .drawBehind {
                        drawLine(
                            brush = Brush.verticalGradient(
                                colors = listOf(accentStripeColor, colors.goldPrimary)
                            ),
                            start = Offset(0f, 14f),
                            end = Offset(0f, size.height - 14f),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                    .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ZsMonogramLogo(size = 24.dp)
                            Text(
                                text = "ZS NEXUS AI",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.goldLight
                            )
                        }
                        if (!message.modelId.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.cyberCyan.copy(alpha = 0.12f))
                                    .border(1.dp, colors.cyberCyan.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = message.modelId.substringAfterLast("/"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.cyberCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    val generatedImg = decodedImage
                    if (generatedImg != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.2.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(colors.goldLight, colors.cyberCyan, colors.goldPrimary)
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .hudCornerAccents(
                                    primaryColor = colors.goldLight,
                                    secondaryColor = colors.cyberCyan,
                                    cornerLength = 10.dp
                                )
                                .clickable { showFullscreenImage = true }
                                .testTag("generated_image_${message.id}")
                        ) {
                            Image(
                                bitmap = generatedImg,
                                contentDescription = "Generated AI image",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 160.dp, max = 320.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xCC06070B))
                                    .border(1.dp, colors.goldLight.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "GEMINI ART • TAP TO EXPAND",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.goldLight
                                )
                            }
                        }
                    }

                    if (message.content.isNotBlank()) {
                        MarkdownRenderer(content = message.content)
                    }

                    val displaySources = remember(sources, message.sourcesJson) {
                        sources.ifEmpty { SearchSourceCodec.decode(message.sourcesJson) }
                    }
                    if (displaySources.isNotEmpty()) {
                        val uriHandler = LocalUriHandler.current
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Sources:",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.cyberCyan
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                displaySources.take(5).forEachIndexed { idx, src ->
                                    val cleanTitle = src.title.trim().ifBlank {
                                        src.url.removePrefix("https://").removePrefix("http://").substringBefore("/")
                                    }
                                    val compactTitle = if (cleanTitle.length > 22) {
                                        cleanTitle.take(22).trimEnd() + "..."
                                    } else {
                                        cleanTitle
                                    }
                                    Surface(
                                        onClick = {
                                            try {
                                                uriHandler.openUri(src.url)
                                            } catch (_: Exception) {}
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = colors.cardElevated,
                                        border = BorderStroke(1.dp, colors.cyberCyan.copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("source_link_${message.id}_$idx")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "[${idx + 1}] $compactTitle",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.goldLight,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(message.content))
                                copied = true
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("copy_response_${message.id}")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = strings.copyLabel,
                                tint = if (copied) colors.cyberCyan else colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (copied) strings.copiedLabel else strings.copyLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (copied) colors.cyberCyan else colors.textMuted
                            )
                        }

                        if (!message.isError) {
                            TextButton(
                                onClick = onToggleSpeak,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("speak_response_${message.id}")
                            ) {
                                Icon(
                                    imageVector = if (isSpeakingThis) Icons.Filled.Stop else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = if (isSpeakingThis) strings.stopLabel else strings.listenLabel,
                                    tint = if (isSpeakingThis) colors.emberCrimson else colors.textMuted,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSpeakingThis) strings.stopLabel else strings.listenLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSpeakingThis) colors.emberCrimson else colors.textMuted
                                )
                            }
                        } else {
                            if (onRetry != null) {
                                TextButton(
                                    onClick = onRetry,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("retry_message_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = strings.retryLabel,
                                        tint = colors.goldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.retryLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.goldPrimary
                                    )
                                }
                            }
                            TextButton(
                                onClick = onOpenSettings,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = strings.settingsShortLabel,
                                    tint = colors.goldLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.settingsShortLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.goldLight
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatComposer(
    text: String,
    onTextChange: (String) -> Unit,
    pendingImageDataUri: String?,
    pendingMediaIsVideo: Boolean = false,
    pendingVideoDurationMs: Long? = null,
    isEncodingImage: Boolean,
    isGenerating: Boolean,
    isListening: Boolean,
    partialTranscript: String,
    visionWarning: String?,
    isSearchingWeb: Boolean = false,
    manualWebSearchRequested: Boolean = false,
    isImageGenMode: Boolean = false,
    isGeneratingImage: Boolean = false,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSwitchToVisionModel: () -> Unit,
    onToggleVoiceInput: () -> Unit,
    onToggleManualWebSearch: () -> Unit = {},
    onToggleImageGenMode: () -> Unit = {},
    onSend: () -> Unit,
    language: AssistantLanguage = AssistantLanguage.ENGLISH,
    strings: AppStrings = AppLocalization.forLanguage(language),
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = pendingImageDataUri) {
        value = if (pendingImageDataUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.Default) {
                decodeDataUriToImageBitmap(pendingImageDataUri)
            }
        }
    }
    val inputRtl = remember(text, language) {
        language.isRtl || isTextMostlyRtl(text)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.background.copy(alpha = 0f),
                        colors.background.copy(alpha = 0.90f),
                        colors.background
                    )
                )
            )
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = !visionWarning.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(AmberWarning.copy(alpha = 0.14f))
                        .border(1.dp, AmberWarning.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Vision warning",
                                tint = AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = visionWarning.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedButton(
                            onClick = onSwitchToVisionModel,
                            border = BorderStroke(1.dp, colors.goldPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("switch_to_vision_model_button")
                        ) {
                            Text(
                                text = strings.switchToVisionButton,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.goldLight
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isListening) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.emberCrimson.copy(alpha = 0.16f))
                        .border(1.dp, colors.emberCrimson.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = strings.listeningIndicator,
                        tint = colors.emberCrimson,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = partialTranscript.ifBlank { strings.listeningIndicator },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.goldLight,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onToggleVoiceInput,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.stopLabel, color = colors.emberCrimson, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            AnimatedVisibility(visible = previewBitmap != null || isEncodingImage) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.card)
                        .border(1.dp, colors.cyberCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val bmp = previewBitmap
                    if (isEncodingImage) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = colors.cyberCyan,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = strings.preparingImage,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    } else if (bmp != null) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            Image(
                                bitmap = bmp,
                                contentDescription = if (pendingMediaIsVideo) "Selected video preview" else "Selected image preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (pendingMediaIsVideo) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(3.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xCC050507))
                                        .padding(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Videocam,
                                        contentDescription = null,
                                        tint = colors.cyberCyan,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            val titleText = if (pendingMediaIsVideo) {
                                val formattedDuration = formatDurationShort(pendingVideoDurationMs)
                                if (formattedDuration != null) "${strings.videoAttached} ($formattedDuration)" else strings.videoAttached
                            } else {
                                strings.imageAttached
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.goldLight
                            )
                            Text(
                                text = if (pendingMediaIsVideo) strings.videoReadySubtitle else strings.imageReadySubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        IconButton(
                            onClick = onRemoveImage,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("remove_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove attached media",
                                tint = colors.textMuted
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isSearchingWeb) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cyberCyan.copy(alpha = 0.14f))
                        .border(1.dp, colors.cyberCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.cyberCyan,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Searching the web with Tavily for live updates...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.cyberCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AnimatedVisibility(visible = isGeneratingImage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.goldPrimary.copy(alpha = 0.16f))
                        .border(1.dp, colors.goldLight.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = colors.goldLight,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Creating image with Gemini...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.goldLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Tactical Action Bar: Plus (+) for Photos/Videos + Mic Icon + Art/Image Toggle + Web Search Pill at end
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onPickImage,
                    enabled = !isGenerating && !isEncodingImage,
                    shape = RoundedCornerShape(14.dp),
                    color = colors.cardElevated,
                    border = BorderStroke(1.dp, colors.goldBorder),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("attach_image_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = strings.attachMediaDescription,
                            tint = colors.goldLight,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    onClick = onToggleVoiceInput,
                    enabled = !isGenerating,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isListening) colors.emberCrimson.copy(alpha = 0.22f) else colors.goldPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(
                        1.dp,
                        if (isListening) colors.emberCrimson else colors.goldPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("voice_input_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = if (isListening) strings.stopLabel else strings.voiceInputDescription,
                            tint = if (isListening) colors.emberCrimson else colors.goldLight,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Surface(
                    onClick = onToggleImageGenMode,
                    enabled = !isGenerating && !isEncodingImage,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isImageGenMode) colors.goldPrimary.copy(alpha = 0.24f) else colors.cardElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isImageGenMode) colors.goldLight else colors.goldBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_image_gen_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = "Toggle AI Image Generation",
                            tint = if (isImageGenMode) colors.goldLight else colors.goldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isImageGenMode) "Art: ON" else "Art",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isImageGenMode) colors.goldLight else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Surface(
                    onClick = onToggleManualWebSearch,
                    enabled = !isGenerating && !isEncodingImage,
                    shape = RoundedCornerShape(14.dp),
                    color = if (manualWebSearchRequested) colors.cyberCyan.copy(alpha = 0.18f) else colors.cardElevated,
                    border = BorderStroke(
                        1.dp,
                        if (manualWebSearchRequested) colors.cyberCyan else colors.goldBorder
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_web_search_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = "Toggle Web Search",
                            tint = if (manualWebSearchRequested) colors.cyberCyan else colors.goldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (manualWebSearchRequested) "Web: ON" else "Web: Auto",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (manualWebSearchRequested) colors.cyberCyan else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Armored Glass Command Capsule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(colors.glassSurface, colors.cardElevated.copy(alpha = 0.94f))
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                colors.cyberCyan.copy(alpha = if (text.isNotBlank()) 0.72f else 0.35f),
                                colors.goldLight.copy(alpha = if (text.isNotBlank() || isImageGenMode) 0.85f else 0.50f),
                                colors.emberCrimson.copy(alpha = if (text.isNotBlank()) 0.55f else 0.28f)
                            )
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides if (inputRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp, max = 140.dp)
                            .padding(horizontal = 6.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (text.isEmpty()) {
                            Text(
                                text = if (isImageGenMode) {
                                    "Describe an image to create with Gemini..."
                                } else {
                                    strings.inputPlaceholder
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = text,
                            onValueChange = onTextChange,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.cyberCyan),
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_input_field")
                        )
                    }
                }

                val canSend = (text.isNotBlank() || pendingImageDataUri != null) && !isGenerating && !isEncodingImage
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (canSend) {
                                Brush.linearGradient(listOf(colors.goldLight, colors.goldPrimary, colors.cyberCyan))
                            } else {
                                SolidColor(colors.cardElevated)
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (canSend) colors.goldLight else colors.goldBorder,
                            shape = CircleShape
                        )
                        .clickable(enabled = canSend, onClick = onSend)
                        .testTag("send_message_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = colors.cyberCyan,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send message",
                            tint = if (canSend) Color(0xFF050507) else colors.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = strings.aiDisclaimer,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .testTag("composer_ai_disclaimer")
            )
        }
    }
}

private fun isTextMostlyRtl(text: String): Boolean {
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

private fun formatDurationShort(durationMs: Long?): String? {
    if (durationMs == null || durationMs <= 0L) return null
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(1L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

private fun decodeDataUriToImageBitmap(dataUri: String?): ImageBitmap? {
    if (dataUri.isNullOrBlank()) return null
    return try {
        val base64Part = dataUri.substringAfter("base64,", "")
        if (base64Part.isEmpty()) return null
        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}
