package com.livetranslate.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

object Booth {
    val Accent = Color(0xFF00E5FF)
    val AccentSoft = Color(0xFF38BDF8)
    val Violet = Color(0xFFA855F7)
    val Success = Color(0xFF10B981)
    val Danger = Color(0xFFFF3B6B)
    val Warning = Color(0xFFF59E0B)
    val BgDark = Color(0xFF07090F)
    val BgCard = Color(0xFF111625)
    val Border = Color(0xFF1E293B)
    val TextMain = Color(0xFFF8FAFC)
    val TextSub = Color(0xFF94A3B8)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Booth.Accent,
        onPrimary = Color(0xFF041016),
        primaryVariant = Booth.Violet,
        surface = Booth.BgDark,
        onSurface = Booth.TextMain,
        surfaceContainer = Booth.BgCard,
        surfaceContainerHigh = Color(0xFF182035),
        onSurfaceSecondary = Color(0xFFCBD5E1),
        onSurfaceVariantSummary = Booth.TextSub,
        outline = Booth.Border,
    )
    MiuixTheme(colors = colors, content = content)
}
