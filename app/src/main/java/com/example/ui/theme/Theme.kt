package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemePreset

@Immutable
data class ZsNexusColors(
    val background: Color,
    val sidebar: Color,
    val card: Color,
    val cardElevated: Color,
    val glassSurface: Color,
    val goldPrimary: Color,
    val goldLight: Color,
    val goldDeep: Color,
    val goldBorder: Color,
    val cyberCyan: Color,
    val emberCrimson: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val codeBackground: Color,
    val codeText: Color,
    val isDark: Boolean,
    val glassEnabled: Boolean
)

val LocalZsNexusColors = staticCompositionLocalOf {
    ZsNexusColors(
        background = ObsidianBlack,
        sidebar = ObsidianSidebar,
        card = ObsidianCard,
        cardElevated = ObsidianElevated,
        glassSurface = ObsidianCard.copy(alpha = 0.80f),
        goldPrimary = RoyalGold,
        goldLight = LightGold,
        goldDeep = DeepGold,
        goldBorder = GoldHairline,
        cyberCyan = PlasmaCyan,
        emberCrimson = EmberCrimson,
        textPrimary = WarmIvoryText,
        textMuted = MutedTaupeText,
        codeBackground = ObsidianCodeBg,
        codeText = WarmIvoryText,
        isDark = true,
        glassEnabled = true
    )
}

private val ZsNexusShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZsNexusTheme(
    preset: ThemePreset = ThemePreset.OBSIDIAN_GOLD,
    glassEnabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val zsColors = when (preset) {
        ThemePreset.OBSIDIAN_GOLD -> ZsNexusColors(
            background = ObsidianBlack,
            sidebar = ObsidianSidebar,
            card = ObsidianCard,
            cardElevated = ObsidianElevated,
            glassSurface = if (glassEnabled) ObsidianCard.copy(alpha = 0.76f) else ObsidianCard,
            goldPrimary = RoyalGold,
            goldLight = LightGold,
            goldDeep = DeepGold,
            goldBorder = RoyalGold.copy(alpha = 0.34f),
            cyberCyan = PlasmaCyan,
            emberCrimson = EmberCrimson,
            textPrimary = WarmIvoryText,
            textMuted = MutedTaupeText,
            codeBackground = ObsidianCodeBg,
            codeText = WarmIvoryText,
            isDark = true,
            glassEnabled = glassEnabled
        )

        ThemePreset.CHAMPAGNE_NOIR -> ZsNexusColors(
            background = ChampagneBg,
            sidebar = ChampagneSidebar,
            card = ChampagneCard,
            cardElevated = Color(0xFF25232B),
            glassSurface = if (glassEnabled) ChampagneCard.copy(alpha = 0.76f) else ChampagneCard,
            goldPrimary = ChampagneGold,
            goldLight = ChampagneLight,
            goldDeep = Color(0xFFA88642),
            goldBorder = ChampagneGold.copy(alpha = 0.32f),
            cyberCyan = Color(0xFF56F0DE),
            emberCrimson = Color(0xFFFF4D73),
            textPrimary = WarmIvoryText,
            textMuted = Color(0xFFA39B8D),
            codeBackground = ObsidianCodeBg,
            codeText = WarmIvoryText,
            isDark = true,
            glassEnabled = glassEnabled
        )

        ThemePreset.IMPERIAL_AMBER -> ZsNexusColors(
            background = ImperialBg,
            sidebar = ImperialSidebar,
            card = ImperialCard,
            cardElevated = Color(0xFF2B1C10),
            glassSurface = if (glassEnabled) ImperialCard.copy(alpha = 0.76f) else ImperialCard,
            goldPrimary = ImperialAmber,
            goldLight = ImperialLight,
            goldDeep = Color(0xFFB36C12),
            goldBorder = ImperialAmber.copy(alpha = 0.36f),
            cyberCyan = Color(0xFF3BF5E0),
            emberCrimson = Color(0xFFFF4A3D),
            textPrimary = WarmIvoryText,
            textMuted = Color(0xFFA89885),
            codeBackground = ObsidianCodeBg,
            codeText = WarmIvoryText,
            isDark = true,
            glassEnabled = glassEnabled
        )

        ThemePreset.ROYAL_IVORY -> ZsNexusColors(
            background = IvoryBg,
            sidebar = IvorySidebar,
            card = IvoryCard,
            cardElevated = Color(0xFFF1EBD9),
            glassSurface = if (glassEnabled) IvoryCard.copy(alpha = 0.88f) else IvoryCard,
            goldPrimary = IvoryGoldPrimary,
            goldLight = IvoryGoldLight,
            goldDeep = Color(0xFF785511),
            goldBorder = IvoryGoldPrimary.copy(alpha = 0.30f),
            cyberCyan = Color(0xFF0A8F83),
            emberCrimson = Color(0xFFC92A4C),
            textPrimary = IvoryText,
            textMuted = IvoryMutedText,
            codeBackground = IvoryCodeBg,
            codeText = WarmIvoryText,
            isDark = false,
            glassEnabled = glassEnabled
        )
    }

    val colorScheme = if (zsColors.isDark) {
        darkColorScheme(
            primary = zsColors.goldPrimary,
            onPrimary = ObsidianBlack,
            primaryContainer = zsColors.goldDeep.copy(alpha = 0.34f),
            onPrimaryContainer = zsColors.goldLight,
            secondary = zsColors.cyberCyan,
            onSecondary = ObsidianBlack,
            background = zsColors.background,
            onBackground = zsColors.textPrimary,
            surface = zsColors.card,
            onSurface = zsColors.textPrimary,
            surfaceVariant = zsColors.cardElevated,
            onSurfaceVariant = zsColors.textMuted,
            outline = zsColors.goldBorder,
            error = CrimsonError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = zsColors.goldPrimary,
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEDE1C5),
            onPrimaryContainer = IvoryText,
            secondary = zsColors.cyberCyan,
            onSecondary = Color.White,
            background = zsColors.background,
            onBackground = zsColors.textPrimary,
            surface = zsColors.card,
            onSurface = zsColors.textPrimary,
            surfaceVariant = zsColors.cardElevated,
            onSurfaceVariant = zsColors.textMuted,
            outline = zsColors.goldBorder,
            error = CrimsonError,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !zsColors.isDark
                    isAppearanceLightNavigationBars = !zsColors.isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalZsNexusColors provides zsColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZsNexusTypography,
            shapes = ZsNexusShapes,
            content = content
        )
    }
}
