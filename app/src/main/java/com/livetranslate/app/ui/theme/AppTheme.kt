package com.livetranslate.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme

object Booth {
    val BgVoid = Color(0xFF07090F)
    val BgCard = Color(0xFF0F1420)
    val BgInput = Color(0xFF0A0E17)
    val BorderDim = Color(0xFF1E293B)
    val Accent = Color(0xFF00F0FF)
    val AccentSoft = Color(0xFF14313D)
    val Violet = Color(0xFFA855F7)
    val Success = Color(0xFF10B981)
    val Danger = Color(0xFFFF3B5C)
    val Warning = Color(0xFFF59E0B)
    val TextMain = Color(0xFFF8FAFC)
    val TextSub = Color(0xFF94A3B8)
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val colors = darkColorScheme(
        primary = Booth.Accent,
        onPrimary = Color(0xFF05080F),
        surface = Booth.BgVoid,
        onSurface = Booth.TextMain,
        surfaceContainer = Booth.BgCard,
        onSurfaceSecondary = Booth.TextSub,
        onSurfaceVariantSummary = Booth.TextSub,
    )
    MiuixTheme(colors = colors, content = content)
}
