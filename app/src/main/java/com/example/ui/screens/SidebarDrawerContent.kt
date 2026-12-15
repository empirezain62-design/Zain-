package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.ConversationEntity
import com.example.data.model.AssistantLanguage
import com.example.ui.components.ZsMonogramLogo
import com.example.ui.components.hudCornerAccents
import com.example.ui.i18n.AppLocalization
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.LocalZsNexusColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SidebarDrawerContent(
    conversations: List<ConversationEntity>,
    activeConversationId: Long?,
    onNewChat: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onRenameConversation: (Long, String) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onClearAllHistory: () -> Unit,
    onOpenMemoryVault: () -> Unit = {},
    pendingHealingCount: Int = 0,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit = {},
    strings: AppStrings = AppLocalization.forLanguage(AssistantLanguage.ENGLISH),
    modifier: Modifier = Modifier
) {
    val colors = LocalZsNexusColors.current
    var renamingTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletingTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.sidebar, colors.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        // Armored Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.cardElevated.copy(alpha = 0.65f))
                .border(1.dp, colors.goldBorder, RoundedCornerShape(16.dp))
                .hudCornerAccents(
                    primaryColor = colors.goldLight.copy(alpha = 0.75f),
                    secondaryColor = colors.cyberCyan.copy(alpha = 0.75f),
                    cornerLength = 8.dp
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ZsMonogramLogo(size = 42.dp)
            Column {
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.goldLight
                )
                Text(
                    text = strings.brandTagline,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // New Conversation Gold CTA
        Button(
            onClick = onNewChat,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.goldPrimary,
                contentColor = Color(0xFF050507)
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sidebar_new_chat_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.newConversation, style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.conversationsHeader,
                style = MaterialTheme.typography.labelSmall,
                color = colors.goldPrimary
            )
            if (conversations.isNotEmpty()) {
                TextButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = strings.clearLabel,
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.clearLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // Conversation list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (conversations.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = colors.textMuted.copy(alpha = 0.6f),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = strings.noSavedConversations,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    }
                }
            } else {
                items(conversations, key = { it.id }) { convo ->
                    val isSelected = convo.id == activeConversationId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) {
                                    Brush.horizontalGradient(
                                        listOf(
                                            colors.goldPrimary.copy(alpha = 0.20f),
                                            colors.card
                                        )
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, Color.Transparent)
                                    )
                                }
                            )
                            .then(
                                if (isSelected) {
                                    Modifier.border(1.dp, colors.goldBorder, RoundedCornerShape(14.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectConversation(convo.id) }
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp)
                            .testTag("conversation_item_${convo.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = convo.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isSelected) colors.goldLight else colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatRelativeTimestamp(convo.updatedAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }

                        IconButton(
                            onClick = {
                                renamingTarget = convo
                                renameText = convo.title
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = strings.renameConversationTitle,
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = { deletingTarget = convo },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_conversation_${convo.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = strings.deleteConversationTitle,
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = colors.goldBorder)
        Spacer(modifier = Modifier.height(8.dp))

        // Memory & Self-Healing Action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenMemoryVault)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("sidebar_memory_vault_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AutoFixHigh,
                contentDescription = strings.memoryAndHealing,
                tint = colors.goldPrimary
            )
            Text(
                text = if (pendingHealingCount > 0) "${strings.memoryAndHealing} ($pendingHealingCount)" else strings.memoryAndHealing,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Settings Action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenSettings)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("sidebar_settings_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = strings.settingsAndModels,
                tint = colors.goldPrimary
            )
            Text(
                text = strings.settingsAndModels,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // About Action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenAbout)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("sidebar_about_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = strings.aboutApp,
                tint = colors.goldPrimary
            )
            Text(
                text = strings.aboutApp,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Subtle ZS EMPIRE Footer Branding
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "ZS EMPIRE",
                style = MaterialTheme.typography.labelSmall,
                color = colors.goldPrimary.copy(alpha = 0.78f)
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted.copy(alpha = 0.7f)
            )
        }
    }

    // Rename Dialog
    val target = renamingTarget
    if (target != null) {
        AlertDialog(
            onDismissRequest = { renamingTarget = null },
            containerColor = colors.card,
            titleContentColor = colors.goldLight,
            textContentColor = colors.textPrimary,
            title = { Text(strings.renameConversationTitle) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text(strings.titleFieldLabel) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.goldPrimary,
                        unfocusedBorderColor = colors.goldBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedLabelColor = colors.goldLight
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameConversation(target.id, renameText)
                        renamingTarget = null
                    }
                ) {
                    Text(strings.saveLabel, color = colors.goldLight)
                }
            },
            dismissButton = {
                TextButton(onClick = { renamingTarget = null }) {
                    Text(strings.cancelLabel, color = colors.textMuted)
                }
            }
        )
    }

    // Delete individual conversation confirmation
    val deleteTarget = deletingTarget
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deletingTarget = null },
            containerColor = colors.card,
            titleContentColor = colors.goldLight,
            textContentColor = colors.textPrimary,
            title = { Text(strings.deleteConversationTitle) },
            text = { Text("${deleteTarget.title}\n\n${strings.deleteConversationMessage}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(deleteTarget.id)
                        deletingTarget = null
                    }
                ) {
                    Text(strings.deleteLabel, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingTarget = null }) {
                    Text(strings.cancelLabel, color = colors.textMuted)
                }
            }
        )
    }

    // Clear all history confirmation
    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = colors.card,
            titleContentColor = colors.goldLight,
            textContentColor = colors.textPrimary,
            title = { Text(strings.clearHistoryTitle) },
            text = { Text(strings.clearHistoryMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllHistory()
                        showClearConfirm = false
                    }
                ) {
                    Text(strings.clearAllLabel, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(strings.cancelLabel, color = colors.textMuted)
                }
            }
        )
    }
}

private fun formatRelativeTimestamp(timestamp: Long): String {
    val formatter = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())
    return formatter.format(Date(timestamp))
}
