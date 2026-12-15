package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.core.net.toUri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AssistantLanguage
import com.example.ui.components.NexusReactiveBackdrop
import com.example.ui.components.ZsMonogramLogo
import com.example.ui.components.hudCornerAccents
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalZsNexusColors
import kotlinx.coroutines.delay

@Composable
fun AboutScreen(
    language: AssistantLanguage = AssistantLanguage.ENGLISH,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val colors = LocalZsNexusColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var emailCopied by remember { mutableStateOf(false) }
    var mailFallbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(emailCopied) {
        if (emailCopied) {
            delay(1800)
            emailCopied = false
        }
    }

    val isUrdu = language == AssistantLanguage.URDU
    val isRomanUrdu = language == AssistantLanguage.ROMAN_URDU

    val genuineFeatures = listOf(
        "Multilingual AI Chat supporting Urdu (RTL), Roman Urdu (LTR), and English (LTR).",
        "Voice Input (mic button) that converts speech into editable text before sending.",
        "Read Aloud (Text-to-Speech) with adjustable speech rate and pitch.",
        "No-Account Architecture: no login, sign-up, or remote user account required.",
        "Personal Groq API Key stored locally and encrypted via Android Keystore, connecting over HTTPS to api.groq.com.",
        "Optional Tavily Live Web Search connecting directly to api.tavily.com using your own Tavily API key.",
        "Optional Gemini AI Image Generation connecting directly over HTTPS to generativelanguage.googleapis.com using your own locally encrypted Gemini API key.",
        "Groq AI model catalog supporting verified active models (GPT-OSS, Qwen Vision, and compatible Llama models) with safe token caps.",
        "Visual Question Answering for photos and video keyframes via the zero-permission Android Photo Picker.",
        "Persistent Local Chat History powered by Room with rename, confirmation-protected delete, and ephemeral mode.",
        "Failed Message Retry, duplicate-send guard, and clear network/API error messages.",
        "Structured Markdown Rendering with numbered, cleanly copyable code blocks.",
        "Persistent Memory & Authorized Self-Diagnosis Vault with local backup and rollback.",
        "Obsidian Gold, Champagne Noir, Imperial Amber, and Royal Ivory themes with RTL/LTR awareness."
    )

    Box(modifier = modifier.fillMaxSize()) {
        NexusReactiveBackdrop(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.background.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.cardElevated.copy(alpha = 0.72f))
                        .border(1.dp, colors.goldBorder, RoundedCornerShape(14.dp))
                        .testTag("about_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate back",
                        tint = colors.goldLight
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "About ZS Nexus AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.goldLight
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ZS Empire",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.2.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                colors.cyberCyan.copy(alpha = 0.55f),
                                colors.goldLight.copy(alpha = 0.75f),
                                Color.Transparent
                            )
                        )
                    )
            )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Brand Card & App Description
                AboutCard(
                    title = "ZS Nexus AI",
                    icon = Icons.Outlined.Info
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ZsMonogramLogo(size = 44.dp)
                        Column {
                            Text(
                                text = "ZS Nexus AI",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.goldLight
                            )
                            Text(
                                text = "A Smart Mind by ZS Empire",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                    }
                    Text(
                        text = when {
                            isUrdu -> "زیڈ ایس نیکسس اے آئی اردو، رومن اردو اور انگریزی زبانوں کے لیے ایک ذاتی AI معاون ہے۔ صارفین بغیر کسی اکاؤنٹ یا لاگ ان کے اپنی ذاتی Groq API کی کے ذریعے تحریر، آواز اور تصویر سے مدد حاصل کر سکتے ہیں۔"
                            isRomanUrdu -> "ZS Nexus AI Urdu, Roman Urdu aur English ke liye ek personal AI assistant hai. Aap bina kisi account ya login ke apni Groq API key ke zariye text, voice aur photo se madad le sakte hain."
                            else -> "ZS Nexus AI is a multilingual AI assistant for Urdu, Roman Urdu, and English users. Chat by text, voice, or photo using your own locally encrypted Groq API key with no account or sign-up required."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                }

                // AI Accuracy Disclaimer
                AboutCard(
                    title = if (isUrdu) "AI دستبرداری (Disclaimer)" else "AI Accuracy Disclaimer",
                    icon = Icons.Outlined.WarningAmber,
                    modifier = Modifier.testTag("about_ai_disclaimer_card")
                ) {
                    Text(
                        text = when {
                            isUrdu -> "AI کے جوابات خودکار طور پر تھرڈ پارٹی ماڈلز کے ذریعے تیار ہوتے ہیں اور ان میں غلطیاں ہو سکتی ہیں۔ اہم معلومات کی خود تصدیق کریں، اور طبی، قانونی یا مالی مشورے کے لیے مستند ماہرین سے رجوع کریں۔"
                            isRomanUrdu -> "AI ke jawabaat third-party models se automatically generate hote hain aur in mein ghaltiyan ho sakti hain. Zaroori maloomat khud verify karein aur medical, legal ya financial mashware ke liye mahireen se ruju karein."
                            else -> "AI responses are generated automatically by third-party models via Groq and can contain mistakes or outdated information. Always verify important facts independently, and do not rely on AI output as professional medical, legal, or financial advice."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }

                // Features Checklist
                AboutCard(
                    title = "Key Features",
                    icon = Icons.Outlined.VerifiedUser
                ) {
                    genuineFeatures.forEach { feature ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier
                                    .padding(top = 2.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = feature,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Privacy Policy
                AboutCard(
                    title = "Privacy Policy",
                    icon = Icons.Outlined.Lock,
                    modifier = Modifier.testTag("about_privacy_policy_card")
                ) {
                    Text(
                        text = "• No Account & No ZS Empire Servers: ZS Nexus AI does not collect user accounts, logins, analytics, advertising IDs, or hidden telemetry.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• Encrypted Local API Key: Your Groq API key is encrypted on-device with Android Keystore before saving to DataStore and is automatically redacted from local diagnostic logs and error messages.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• Direct HTTPS Requests: When you send a message, search, or generate art, requests are transmitted directly over HTTPS to api.groq.com (and to api.tavily.com or generativelanguage.googleapis.com only when you use those optional features with your own API key).",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• On-Demand Permissions: Microphone access is requested only when you tap the mic button; photo and video attachments use Android's zero-permission Photo Picker; cloud backup is disabled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• Full User Control: Enable ephemeral chat mode, delete individual chats, clear logs, remove your API key, or reset all local data anytime in Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }

                // Terms of Use
                AboutCard(
                    title = "Terms of Use",
                    icon = Icons.Outlined.Description,
                    modifier = Modifier.testTag("about_terms_card")
                ) {
                    Text(
                        text = "• Your API Key & Usage: You provide your own Groq API key and are responsible for complying with Groq's terms, rate limits, and any usage quotas on your Groq account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• Acceptable Use: Do not use the application for unlawful, harmful, abusive, or deceptive activities.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "• As-Is Software: ZS Nexus AI is provided \"as is\" without warranties of uninterrupted availability or accuracy of generated responses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }

                // Contact & Support
                AboutCard(
                    title = "Contact & Support",
                    icon = Icons.Outlined.Email,
                    modifier = Modifier.testTag("about_contact_card")
                ) {
                    Text(
                        text = "Developer: ZS Empire",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Support Email: $SUPPORT_EMAIL",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.goldLight
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                mailFallbackMessage = null
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = "mailto:$SUPPORT_EMAIL".toUri()
                                    putExtra(Intent.EXTRA_SUBJECT, "ZS Nexus AI v${BuildConfig.VERSION_NAME} Support")
                                }
                                try {
                                    context.startActivity(emailIntent)
                                } catch (_: ActivityNotFoundException) {
                                    clipboard.setText(AnnotatedString(SUPPORT_EMAIL))
                                    emailCopied = true
                                    mailFallbackMessage = "No email app found on this device. Support address copied to clipboard."
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.goldPrimary,
                                contentColor = Color(0xFF080807)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("contact_support_email_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Email Support", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(SUPPORT_EMAIL))
                                emailCopied = true
                                mailFallbackMessage = null
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("copy_support_email_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy support email",
                                tint = colors.goldLight,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (emailCopied) "Copied" else "Copy Email",
                                color = colors.goldLight,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                    if (!mailFallbackMessage.isNullOrBlank()) {
                        Text(
                            text = mailFallbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberWarning
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
        }
    }
}

private const val SUPPORT_EMAIL = "empirezain62@gmail.com"

@Composable
private fun AboutCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalZsNexusColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.glassSurface, colors.card.copy(alpha = 0.94f))
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        colors.cyberCyan.copy(alpha = 0.35f),
                        colors.goldLight.copy(alpha = 0.42f),
                        colors.goldBorder
                    )
                ),
                shape = RoundedCornerShape(20.dp)
            )
            .hudCornerAccents(
                primaryColor = colors.goldLight.copy(alpha = 0.72f),
                secondaryColor = colors.cyberCyan.copy(alpha = 0.65f),
                cornerLength = 9.dp
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.goldPrimary.copy(alpha = 0.16f))
                    .border(1.dp, colors.goldPrimary.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.goldLight,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.goldLight
            )
        }
        content()
    }
}
