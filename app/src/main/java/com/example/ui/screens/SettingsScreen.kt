package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.example.data.remote.GeminiImageService
import com.example.data.remote.TavilyApiService
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.AppSettings
import com.example.data.model.AssistantLanguage
import com.example.data.model.GroqModels
import com.example.data.model.ThemePreset
import com.example.data.remote.GroqApiService
import com.example.ui.ConnectionTestState
import com.example.ui.components.NexusReactiveBackdrop
import com.example.ui.components.hudCornerAccents
import com.example.ui.i18n.AppLocalization
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.LocalZsNexusColors
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    connectionTestState: ConnectionTestState,
    availableModels: List<String>,
    isFetchingModels: Boolean,
    modelsFetchError: String?,
    onRefreshModels: () -> Unit,
    onBack: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onRemoveApiKey: () -> Unit = {},
    onTestConnection: (String) -> Unit,
    onSelectModel: (String) -> Unit,
    onSaveCustomModel: (String, Boolean) -> Unit,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onSelectTheme: (ThemePreset) -> Unit,
    onToggleGlassmorphism: (Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onVoiceRateChange: (Float) -> Unit,
    onVoicePitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onToggleSaveHistory: (Boolean) -> Unit,
    onClearChatHistory: () -> Unit,
    onClearAllLocalData: () -> Unit,
    onOpenMemoryVault: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
    onSaveTavilyApiKey: (String) -> Unit = {},
    onToggleAutoWebSearch: (Boolean) -> Unit = {},
    onSaveGeminiApiKey: (String) -> Unit = {},
    strings: AppStrings = AppLocalization.forLanguage(settings.language),
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    androidx.compose.runtime.LaunchedEffect(settings.groqApiKey) {
        if (settings.isConfigured && availableModels.isEmpty() && !isFetchingModels) {
            onRefreshModels()
        }
    }

    val colors = LocalZsNexusColors.current
    var apiKeyInput by remember(settings.groqApiKey) { mutableStateOf(settings.groqApiKey) }
    var tavilyKeyInput by remember(settings.tavilyApiKey) { mutableStateOf(settings.tavilyApiKey) }
    var geminiKeyInput by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var customModelInput by remember(settings.customModelId) { mutableStateOf(settings.customModelId) }
    var showApiKey by remember { mutableStateOf(false) }
    var showTavilyKey by remember { mutableStateOf(false) }
    var showGeminiKey by remember { mutableStateOf(false) }
    var keyValidationError by remember { mutableStateOf<String?>(null) }
    var tavilyKeyError by remember { mutableStateOf<String?>(null) }
    var geminiKeyError by remember { mutableStateOf<String?>(null) }
    var customModelExpanded by remember(settings.useCustomModel) { mutableStateOf(settings.useCustomModel) }
    var customModelError by remember { mutableStateOf<String?>(null) }
    var unavailableModelMessage by remember { mutableStateOf<String?>(null) }
    var confirmRemoveKey by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var confirmClearAllData by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        NexusReactiveBackdrop(modifier = Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Header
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
                        .testTag("settings_back_button")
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
                        text = strings.settingsHeaderTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.goldLight
                    )
                    Text(
                        text = strings.settingsHeaderSubtitle,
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
                // 1. Direct Groq API Configuration (No Account Required)
                SettingsSectionCard(
                    title = strings.apiSectionTitle,
                    icon = Icons.Outlined.Key
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val uriHandler = LocalUriHandler.current
                        Text(
                            text = "No account required. Your Groq API key is encrypted with Android Keystore before saving on this device and sent only to api.groq.com over HTTPS.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                try {
                                    uriHandler.openUri("https://console.groq.com/keys")
                                } catch (_: Exception) {}
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("get_groq_key_link")
                        ) {
                            Text("Get Key", color = colors.goldLight, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = {
                            apiKeyInput = it
                            keyValidationError = null
                        },
                        label = { Text("Groq API Key (gsk_...)") },
                        placeholder = { Text("Enter your Groq API key") },
                        singleLine = true,
                        isError = keyValidationError != null,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showApiKey = !showApiKey },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key",
                                    tint = colors.goldPrimary
                                )
                            }
                        },
                        colors = settingsFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("groq_api_key_input")
                    )

                    if (!keyValidationError.isNullOrBlank()) {
                        Text(
                            text = keyValidationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError,
                            modifier = Modifier.testTag("api_key_validation_error")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val keyErr = GroqApiService.validateApiKeyFormat(apiKeyInput)
                                if (keyErr != null) {
                                    keyValidationError = keyErr
                                } else {
                                    keyValidationError = null
                                    onSaveApiKey(apiKeyInput.trim())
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
                                .testTag("save_api_settings_button")
                        ) {
                            Text(strings.saveKeysButton, style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                val keyErr = GroqApiService.validateApiKeyFormat(apiKeyInput)
                                if (keyErr != null) {
                                    keyValidationError = keyErr
                                } else {
                                    keyValidationError = null
                                    onSaveApiKey(apiKeyInput.trim())
                                    onTestConnection(apiKeyInput.trim())
                                }
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_connection_button")
                        ) {
                            if (connectionTestState is ConnectionTestState.Testing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = colors.goldLight,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(strings.testConnectionButton, color = colors.goldLight, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }

                    if (settings.groqApiKey.isNotBlank() || apiKeyInput.isNotBlank()) {
                        OutlinedButton(
                            onClick = { confirmRemoveKey = true },
                            border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("remove_api_key_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.removeKeyButton,
                                color = CrimsonError,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    when (connectionTestState) {
                        is ConnectionTestState.Success -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Connected",
                                    tint = EmeraldSuccess,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = connectionTestState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EmeraldSuccess
                                )
                            }
                        }

                        is ConnectionTestState.Failure -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = "Connection failed",
                                    tint = CrimsonError,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = connectionTestState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CrimsonError
                                )
                            }
                        }

                        else -> Unit
                    }
                }

                // 1.5 Tavily Web Search API Configuration
                SettingsSectionCard(
                    title = "Tavily Web Search API",
                    icon = Icons.Outlined.Public
                ) {
                    Text(
                        text = "Enable live web search for breaking news, current weather, and real-time facts. Tavily offers 1,000 monthly free credits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Automatic Web Search",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Intelligently trigger search for recent queries",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Switch(
                            checked = settings.autoWebSearchEnabled,
                            onCheckedChange = onToggleAutoWebSearch,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF080807),
                                checkedTrackColor = colors.goldPrimary
                            ),
                            modifier = Modifier.testTag("auto_web_search_switch")
                        )
                    }

                    OutlinedTextField(
                        value = tavilyKeyInput,
                        onValueChange = {
                            tavilyKeyInput = it
                            tavilyKeyError = null
                        },
                        label = { Text("Tavily API Key (tvly-...)") },
                        placeholder = { Text("Enter your Tavily API key") },
                        singleLine = true,
                        isError = tavilyKeyError != null,
                        visualTransformation = if (showTavilyKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showTavilyKey = !showTavilyKey },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showTavilyKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showTavilyKey) "Hide Tavily key" else "Show Tavily key",
                                    tint = colors.goldPrimary
                                )
                            }
                        },
                        colors = settingsFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tavily_api_key_input")
                    )

                    if (!tavilyKeyError.isNullOrBlank()) {
                        Text(
                            text = tavilyKeyError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError,
                            modifier = Modifier.testTag("tavily_key_error")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val uriHandler = LocalUriHandler.current
                        Button(
                            onClick = {
                                val err = TavilyApiService.validateApiKeyFormat(tavilyKeyInput)
                                if (err != null && tavilyKeyInput.isNotBlank()) {
                                    tavilyKeyError = err
                                } else {
                                    tavilyKeyError = null
                                    onSaveTavilyApiKey(tavilyKeyInput.trim())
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
                                .testTag("save_tavily_key_button")
                        ) {
                            Text("Save Tavily Key", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    uriHandler.openUri("https://app.tavily.com/home")
                                } catch (_: Exception) {}
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("get_tavily_key_link")
                        ) {
                            Text("Get Key", color = colors.goldLight, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (settings.tavilyApiKey.isNotBlank() || tavilyKeyInput.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                tavilyKeyInput = ""
                                tavilyKeyError = null
                                onSaveTavilyApiKey("")
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("remove_tavily_key_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Remove Tavily Key",
                                color = CrimsonError,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // 1.6 Gemini API Key (AI Image Generation)
                SettingsSectionCard(
                    title = "Gemini API Key (Image Generation)",
                    icon = Icons.Outlined.AutoAwesome
                ) {
                    Text(
                        text = "Enter your personal Gemini API key to generate custom AI artwork and images inside chat. Encrypted locally via Android Keystore and sent only over HTTPS to generativelanguage.googleapis.com.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )

                    OutlinedTextField(
                        value = geminiKeyInput,
                        onValueChange = {
                            geminiKeyInput = it
                            geminiKeyError = null
                        },
                        label = { Text("Gemini API Key (AIza...)") },
                        placeholder = { Text("Enter your Gemini API key") },
                        singleLine = true,
                        isError = geminiKeyError != null,
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(
                                onClick = { showGeminiKey = !showGeminiKey },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showGeminiKey) "Hide Gemini key" else "Show Gemini key",
                                    tint = colors.goldPrimary
                                )
                            }
                        },
                        colors = settingsFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key_input")
                    )

                    if (!geminiKeyError.isNullOrBlank()) {
                        Text(
                            text = geminiKeyError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError,
                            modifier = Modifier.testTag("gemini_key_error")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val uriHandler = LocalUriHandler.current
                        Button(
                            onClick = {
                                val err = GeminiImageService.validateApiKeyFormat(geminiKeyInput)
                                if (err != null) {
                                    geminiKeyError = err
                                } else {
                                    geminiKeyError = null
                                    onSaveGeminiApiKey(geminiKeyInput.trim())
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
                                .testTag("save_gemini_key_button")
                        ) {
                            Text("Save Gemini Key", style = MaterialTheme.typography.labelLarge)
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    uriHandler.openUri("https://aistudio.google.com/apikey")
                                } catch (_: Exception) {}
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("get_gemini_key_link")
                        ) {
                            Text("Get Key", color = colors.goldLight, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (settings.geminiApiKey.isNotBlank() || geminiKeyInput.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                geminiKeyInput = ""
                                geminiKeyError = null
                                onSaveGeminiApiKey("")
                            },
                            border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("remove_gemini_key_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Remove Gemini Key",
                                color = CrimsonError,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                // 2. AI Model Selection
                SettingsSectionCard(
                    title = strings.modelsSectionTitle,
                    icon = Icons.Outlined.Psychology
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (availableModels.isNotEmpty()) {
                                "${availableModels.size} live models verified from Groq"
                            } else {
                                "Select model ID for chat completions"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (availableModels.isNotEmpty()) EmeraldSuccess else colors.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onRefreshModels,
                            enabled = !isFetchingModels,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("refresh_models_button")
                        ) {
                            if (isFetchingModels) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = colors.goldLight,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = strings.verifyModelsButton,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.goldLight
                                )
                            }
                        }
                    }

                    if (!modelsFetchError.isNullOrBlank()) {
                        Text(
                            text = modelsFetchError,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError
                        )
                    }

                    if (!unavailableModelMessage.isNullOrBlank()) {
                        Text(
                            text = unavailableModelMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = CrimsonError
                        )
                    }

                    GroqModels.catalog.forEach { model ->
                        val selected = !settings.useCustomModel && settings.selectedModelId == model.id
                        val isVerifiedActive = availableModels.isEmpty() ||
                            availableModels.any { it.equals(model.id, ignoreCase = true) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .alpha(if (isVerifiedActive || selected) 1f else 0.58f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) colors.goldPrimary.copy(alpha = 0.14f) else colors.background.copy(alpha = 0.4f)
                                )
                                .border(
                                    1.dp,
                                    if (selected) colors.goldPrimary else colors.goldBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (isVerifiedActive) {
                                        unavailableModelMessage = null
                                        onSelectModel(model.id)
                                    } else {
                                        unavailableModelMessage = strings.modelUnavailableClickWarning
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("model_option_${model.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                enabled = isVerifiedActive || selected,
                                onClick = {
                                    if (isVerifiedActive) {
                                        unavailableModelMessage = null
                                        onSelectModel(model.id)
                                    } else {
                                        unavailableModelMessage = strings.modelUnavailableClickWarning
                                    }
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.goldLight,
                                    unselectedColor = colors.textMuted
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = model.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (selected) colors.goldLight else colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.goldPrimary.copy(alpha = 0.18f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = model.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.goldLight
                                        )
                                    }
                                    if (availableModels.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isVerifiedActive) EmeraldSuccess.copy(alpha = 0.18f)
                                                    else CrimsonError.copy(alpha = 0.18f)
                                                )
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isVerifiedActive) strings.modelActiveBadge else strings.modelUnavailableBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isVerifiedActive) EmeraldSuccess else CrimsonError
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "ID: ${model.id} • ${model.contextWindowTokens / 1024}K ctx / ${model.maxSafeOutputTokens} max",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.goldPrimary.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = model.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                                if (availableModels.isNotEmpty() && !isVerifiedActive && model.recommendedReplacementId != null) {
                                    Text(
                                        text = "Unavailable on Groq — use ${model.recommendedReplacementId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrimsonError
                                    )
                                }
                            }
                        }
                    }

                    // Custom Model ID
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Use Custom Model ID",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Switch(
                            checked = settings.useCustomModel || customModelExpanded,
                            onCheckedChange = { enabled ->
                                customModelExpanded = enabled
                                if (enabled && customModelInput.trim().isEmpty()) {
                                    customModelError = "Enter a valid Groq model ID first."
                                } else {
                                    customModelError = null
                                    onSaveCustomModel(customModelInput.trim(), enabled)
                                }
                            },
                            colors = switchColors(),
                            modifier = Modifier.testTag("custom_model_switch")
                        )
                    }

                    if (settings.useCustomModel || customModelExpanded || customModelError != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customModelInput,
                                onValueChange = {
                                    customModelInput = it
                                    customModelError = null
                                },
                                label = { Text("Custom Groq Model ID") },
                                singleLine = true,
                                isError = customModelError != null,
                                colors = settingsFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("custom_model_input")
                            )
                            Button(
                                onClick = {
                                    val cleanId = customModelInput.trim()
                                    if (cleanId.isEmpty()) {
                                        customModelError = "Please enter a valid Groq model ID."
                                    } else {
                                        customModelError = null
                                        onSaveCustomModel(cleanId, true)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.goldPrimary,
                                    contentColor = Color(0xFF080807)
                                ),
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("apply_custom_model_button")
                            ) {
                                Text("Apply")
                            }
                        }
                        if (!customModelError.isNullOrBlank()) {
                            Text(
                                text = customModelError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonError,
                                modifier = Modifier.testTag("custom_model_error")
                            )
                        }
                    }
                }

                // 3. Language & Voice Settings
                SettingsSectionCard(
                    title = strings.languageVoiceSectionTitle,
                    icon = Icons.AutoMirrored.Outlined.VolumeUp
                ) {
                    Text(
                        text = strings.languageSwitcherLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.goldLight
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistantLanguage.primaryOptions.forEach { lang ->
                            val active = settings.language == lang
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) colors.goldPrimary else colors.background.copy(alpha = 0.5f))
                                    .border(1.dp, if (active) colors.goldLight else colors.goldBorder, RoundedCornerShape(12.dp))
                                    .clickable { onSelectLanguage(lang) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                                    .testTag("language_option_${lang.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lang.nativeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) Color(0xFF080807) else colors.textPrimary,
                                    maxLines = 2,
                                    textAlign = TextAlign.Center,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Speak AI Responses",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Read incoming answers aloud via Text-to-Speech",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Switch(
                            checked = settings.autoSpeakResponses,
                            onCheckedChange = onToggleAutoSpeak,
                            colors = switchColors()
                        )
                    }

                    Column {
                        Text(
                            text = "Speech Rate: ${(settings.voiceRate * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Slider(
                            value = settings.voiceRate,
                            onValueChange = onVoiceRateChange,
                            valueRange = 0.6f..1.5f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.goldLight,
                                activeTrackColor = colors.goldPrimary,
                                inactiveTrackColor = colors.goldBorder
                            )
                        )
                    }

                    Column {
                        Text(
                            text = "Voice Pitch: ${(settings.voicePitch * 100).roundToInt()}%",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                        Slider(
                            value = settings.voicePitch,
                            onValueChange = onVoicePitchChange,
                            valueRange = 0.7f..1.3f,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.goldLight,
                                activeTrackColor = colors.goldPrimary,
                                inactiveTrackColor = colors.goldBorder
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = onTestVoice,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_voice_button")
                    ) {
                        Text("Preview Voice Output", color = colors.goldLight, style = MaterialTheme.typography.labelLarge)
                    }
                }

                // 4. Appearance & Theme Settings
                SettingsSectionCard(
                    title = strings.themeSectionTitle,
                    icon = Icons.Outlined.Palette
                ) {
                    ThemePreset.entries.forEach { preset ->
                        val active = settings.themePreset == preset
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (active) colors.goldPrimary.copy(alpha = 0.14f) else colors.background.copy(alpha = 0.4f)
                                )
                                .border(
                                    1.dp,
                                    if (active) colors.goldPrimary else colors.goldBorder,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectTheme(preset) }
                                .padding(12.dp)
                                .testTag("theme_option_${preset.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when (preset) {
                                            ThemePreset.OBSIDIAN_GOLD -> Color(0xFFD8AD55)
                                            ThemePreset.CHAMPAGNE_NOIR -> Color(0xFFE6C27A)
                                            ThemePreset.IMPERIAL_AMBER -> Color(0xFFF0B949)
                                            ThemePreset.ROYAL_IVORY -> Color(0xFFF7F3EA)
                                        }
                                    )
                                    .border(1.dp, colors.goldBorder, CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = preset.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (active) colors.goldLight else colors.textPrimary
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            RadioButton(
                                selected = active,
                                onClick = { onSelectTheme(preset) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = colors.goldLight,
                                    unselectedColor = colors.textMuted
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Glassmorphism Surfaces",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Translucent layered cards over obsidian backdrop",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Switch(
                            checked = settings.glassmorphismEnabled,
                            onCheckedChange = onToggleGlassmorphism,
                            colors = switchColors()
                        )
                    }
                }

                // 5. Privacy & Local Storage
                SettingsSectionCard(
                    title = strings.privacySectionTitle,
                    icon = Icons.Outlined.Security
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Save Chat History Locally",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Turn off for private ephemeral sessions",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        Switch(
                            checked = settings.saveChatHistory,
                            onCheckedChange = onToggleSaveHistory,
                            colors = switchColors()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { confirmClearHistory = true },
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Chats", color = colors.textPrimary, style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = { confirmClearAllData = true },
                            border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonError.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_clear_all_data_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = CrimsonError,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Reset All Data", color = CrimsonError, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenMemoryVault,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_open_memory_vault_button")
                    ) {
                        Text(
                            text = strings.memoryAndHealing,
                            color = colors.goldLight,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // 6. About & App Info
                SettingsSectionCard(
                    title = strings.aboutSectionTitle,
                    icon = Icons.Outlined.Info
                ) {
                    Text(
                        text = strings.aboutShortSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                    Text(
                        text = "ZS Nexus AI v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.goldLight
                    )
                    OutlinedButton(
                        onClick = onOpenAbout,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.goldPrimary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_open_about_button")
                    ) {
                        Text(
                            text = strings.aboutApp,
                            color = colors.goldLight,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
        }
    }

    if (confirmRemoveKey) {
        AlertDialog(
            onDismissRequest = { confirmRemoveKey = false },
            containerColor = colors.card,
            titleContentColor = colors.goldLight,
            textContentColor = colors.textPrimary,
            title = { Text(strings.removeApiKeyTitle) },
            text = { Text(strings.removeApiKeyMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveApiKey()
                        apiKeyInput = ""
                        keyValidationError = null
                        confirmRemoveKey = false
                    },
                    modifier = Modifier.testTag("confirm_remove_api_key_button")
                ) {
                    Text(strings.removeKeyButton, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemoveKey = false }) {
                    Text(strings.cancelLabel, color = colors.textMuted)
                }
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            containerColor = colors.card,
            titleContentColor = colors.goldLight,
            textContentColor = colors.textPrimary,
            title = { Text(strings.clearHistoryTitle) },
            text = { Text(strings.clearHistoryMessage) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearChatHistory()
                        confirmClearHistory = false
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button")
                ) {
                    Text(strings.clearAllLabel, color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text(strings.cancelLabel, color = colors.textMuted)
                }
            }
        )
    }

    if (confirmClearAllData) {
        AlertDialog(
            onDismissRequest = { confirmClearAllData = false },
            containerColor = colors.card,
            titleContentColor = colors.goldLight,
            textContentColor = colors.textPrimary,
            title = { Text("Reset All Local Data?") },
            text = { Text("This will delete all chat history, preferences, and your locally stored API key.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllLocalData()
                        apiKeyInput = ""
                        tavilyKeyInput = ""
                        geminiKeyInput = ""
                        customModelInput = ""
                        keyValidationError = null
                        tavilyKeyError = null
                        geminiKeyError = null
                        customModelExpanded = false
                        customModelError = null
                        confirmClearAllData = false
                    },
                    modifier = Modifier.testTag("confirm_clear_all_data_button")
                ) {
                    Text("Reset Everything", color = CrimsonError)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAllData = false }) {
                    Text(strings.cancelLabel, color = colors.textMuted)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalZsNexusColors.current
    Column(
        modifier = Modifier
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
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

@Composable
private fun settingsFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalZsNexusColors.current.goldPrimary,
    unfocusedBorderColor = LocalZsNexusColors.current.goldBorder,
    focusedTextColor = LocalZsNexusColors.current.textPrimary,
    unfocusedTextColor = LocalZsNexusColors.current.textPrimary,
    focusedLabelColor = LocalZsNexusColors.current.goldLight,
    unfocusedLabelColor = LocalZsNexusColors.current.textMuted,
    cursorColor = LocalZsNexusColors.current.goldLight
)

@Composable
private fun switchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color(0xFF080807),
    checkedTrackColor = LocalZsNexusColors.current.goldPrimary,
    uncheckedThumbColor = LocalZsNexusColors.current.textMuted,
    uncheckedTrackColor = LocalZsNexusColors.current.cardElevated
)
