package com.livetranslate.app.ui.subtitle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.livetranslate.app.R
import com.livetranslate.app.data.AiModelConfig
import com.livetranslate.app.data.AudioSourceMode
import com.livetranslate.app.data.BuiltInModels
import com.livetranslate.app.data.LanguageOption
import com.livetranslate.app.data.ModelRole
import com.livetranslate.app.data.SupportedLanguages
import com.livetranslate.app.data.UserSettings
import com.livetranslate.app.service.SessionBus
import com.livetranslate.app.ui.theme.Booth
import com.livetranslate.app.util.ExportContent
import com.livetranslate.app.util.ExportFormat
import com.livetranslate.app.util.SessionUsageTracker
import com.livetranslate.app.util.SrtExporter
import top.yukonga.miuix.kmp.basic.Text

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleScreen(
    modifier: Modifier = Modifier,
    settings: UserSettings,
    session: SessionBus.UiState,
    exportMessage: String?,
    onTargetLanguage: (String) -> Unit,
    onAudioSource: (AudioSourceMode) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onRestart: () -> Unit,
    cacheInfo: SrtExporter.CacheInfo? = null,
    onExportSession: (ExportContent, ExportFormat, Boolean) -> Unit = { _, _, _ -> },
    canDrawOverlays: Boolean,
    onSelectAsr: (AiModelConfig) -> Unit = {},
    onSelectTranslator: (AiModelConfig) -> Unit = {},
) {
    val running = session.status == SessionBus.Status.Running ||
        session.status == SessionBus.Status.Starting

    var showTargetPicker by remember { mutableStateOf(false) }
    var showAsrPicker by remember { mutableStateOf(false) }
    var showTranslatorPicker by remember { mutableStateOf(false) }

    val customModels = remember(settings.customModelsJson) {
        BuiltInModels.decodeCustomModels(settings.customModelsJson)
    }
    val allAsrModels = remember(customModels) {
        BuiltInModels.defaultAsrModels + customModels.filter { it.role == ModelRole.ASR }
    }
    val allTranslatorModels = remember(customModels) {
        BuiltInModels.defaultTranslatorModels + customModels.filter { it.role == ModelRole.TRANSLATOR }
    }
    val activeAsr = allAsrModels.firstOrNull { it.id == settings.selectedAsrModelId } ?: allAsrModels.first()
    val activeTranslator = allTranslatorModels.firstOrNull { it.id == settings.selectedTranslatorModelId } ?: allTranslatorModels.first()
    val usage by SessionUsageTracker.usage.collectAsState()

    val statusColor = when (session.status) {
        SessionBus.Status.Running -> Booth.Success
        SessionBus.Status.Starting -> Booth.Accent
        SessionBus.Status.Error -> Booth.Danger
        SessionBus.Status.Stopped -> Booth.Warning
        SessionBus.Status.Idle -> Booth.TextSub
    }
    val statusText = when (session.status) {
        SessionBus.Status.Running -> "LIVE"
        SessionBus.Status.Starting -> "STARTING"
        SessionBus.Status.Error -> "ERROR"
        SessionBus.Status.Stopped -> "STOPPED"
        SessionBus.Status.Idle -> "STANDBY"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Booth.BgVoid)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Top Cyber-Neon Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "LiveSub",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Booth.TextMain,
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(Brush.horizontalGradient(listOf(Booth.Accent, Booth.Violet)))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "GemiNi-Neon",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF05080F),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(statusColor.copy(alpha = 0.14f))
                    .border(1.dp, statusColor.copy(alpha = 0.45f), RoundedCornerShape(99.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (running) "$statusText · ${usage.summaryText()}" else statusText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                )
            }
        }

        // 2. Hero Live Control Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF131B2E), Booth.BgCard),
                    ),
                )
                .border(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(
                        if (running) listOf(Booth.Success, Booth.Accent)
                        else listOf(Booth.Accent.copy(alpha = 0.6f), Booth.Violet.copy(alpha = 0.6f)),
                    ),
                    shape = RoundedCornerShape(22.dp),
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (running) "กำลังแปลซับไตเติลสด..." else "พร้อมแปลเสียงวิดีโอแบบเรียลไทม์",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Booth.TextMain,
                )
                Text(
                    text = "${activeAsr.displayName}  ➔  ${activeTranslator.displayName}  ➔  ${stringResource(SupportedLanguages.labelResOf(settings.targetLanguageCode))}",
                    fontSize = 12.sp,
                    color = Booth.Accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (session.message.isNotBlank()) {
                Text(
                    text = session.message,
                    fontSize = 12.sp,
                    color = if (session.status == SessionBus.Status.Error) Booth.Danger else Booth.TextSub,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (running) Brush.horizontalGradient(listOf(Booth.Danger, Color(0xFFD92648)))
                            else Brush.horizontalGradient(listOf(Booth.Accent, Color(0xFF00C2FF))),
                        )
                        .clickable { if (running) onStop() else onStart() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (running) "⏹ หยุดแปลซับ" else "▶ เริ่มแปลซับสด",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (running) Color.White else Color(0xFF040812),
                    )
                }

                val canRestart = session.status != SessionBus.Status.Idle &&
                    session.status != SessionBus.Status.Stopped
                Box(
                    modifier = Modifier
                        .height(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Booth.BgInput)
                        .border(1.dp, if (canRestart) Booth.BorderDim else Booth.BorderDim.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .clickable(enabled = canRestart) { onRestart() }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "↻",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (canRestart) Booth.TextMain else Booth.TextSub.copy(alpha = 0.4f),
                    )
                }
            }

            if (!canDrawOverlays) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Booth.Warning.copy(alpha = 0.16f))
                        .border(1.dp, Booth.Warning, RoundedCornerShape(12.dp))
                        .clickable {
                            ctx.startActivity(android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${ctx.packageName}")
                            ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }.padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("🔓 แตะที่นี่เพื่อเปิดสิทธิ์ Overlay", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Booth.Warning) }
            }
        }

        // 3. AI Pipeline Quick Selectors (2 Columns)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            NeonQuickCard(
                label = "🎙️ ถอดเสียง (ASR)",
                value = activeAsr.displayName,
                accent = Booth.Accent,
                enabled = !running,
                onClick = { showAsrPicker = true },
                modifier = Modifier.weight(1f),
            )
            NeonQuickCard(
                label = "🤖 แปลภาษา",
                value = activeTranslator.displayName,
                accent = Booth.Violet,
                enabled = !running,
                onClick = { showTranslatorPicker = true },
                modifier = Modifier.weight(1f),
            )
        }

        // 4. Compact Quick Bar (Target Language + Media Only)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Booth.BgCard)
                .border(1.dp, Booth.BorderDim, RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { showTargetPicker = true },
            ) {
                Text("🌐 แปลเป็นภาษา (แตะเปลี่ยน)", fontSize = 11.sp, color = Booth.TextSub)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(SupportedLanguages.labelResOf(settings.targetLanguageCode)),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Booth.TextMain,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Booth.Success.copy(alpha = 0.14f))
                    .border(1.dp, Booth.Success.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("◉ Media Only", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Booth.Success)
            }
        }

        // 5. Live Subtitle Preview Stage
        if (session.outputPreview.isNotBlank() || session.inputPreview.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF05070C))
                    .border(1.dp, Booth.Accent.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("LIVE PREVIEW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Booth.Accent)
                if (session.inputPreview.isNotBlank()) {
                    Text(
                        text = session.inputPreview,
                        fontSize = 13.sp,
                        color = Booth.TextSub,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (session.outputPreview.isNotBlank()) {
                    Text(
                        text = session.outputPreview,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Booth.TextMain,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if ((session.canExport || cacheInfo != null) && !running) {
            ExportPanel(
                fromCache = !session.canExport,
                cacheInfo = cacheInfo,
                message = exportMessage,
                onExport = onExportSession,
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showAsrPicker) {
        ModalBottomSheet(onDismissRequest = { showAsrPicker = false }, containerColor = Booth.BgCard) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text("เลือก AI ถอดเสียง (ASR)", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Booth.TextMain, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                allAsrModels.forEach { m ->
                    val sel = m.id == activeAsr.id
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onSelectAsr(m); showAsrPicker = false }.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) Booth.Accent else Booth.TextMain)
                            Text(if (m.isOffline) "Offline · ดาวน์โหลดลงเครื่อง" else m.modelId, fontSize = 12.sp, color = Booth.TextSub)
                        }
                        if (sel) Text("✓", color = Booth.Accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showTranslatorPicker) {
        ModalBottomSheet(onDismissRequest = { showTranslatorPicker = false }, containerColor = Booth.BgCard) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text("เลือก AI แปลภาษา", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Booth.TextMain, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                allTranslatorModels.forEach { m ->
                    val sel = m.id == activeTranslator.id
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onSelectTranslator(m); showTranslatorPicker = false }.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) Booth.Violet else Booth.TextMain)
                            Text(m.modelId.ifBlank { m.baseUrl }, fontSize = 12.sp, color = Booth.TextSub)
                        }
                        if (sel) Text("✓", color = Booth.Violet, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showTargetPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val options: List<LanguageOption> = SupportedLanguages.targetOptions
        val selected = settings.targetLanguageCode
          ModalBottomSheet(onDismissRequest = { showTargetPicker = false }, sheetState = sheetState, containerColor = Booth.BgCard) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(stringResource(R.string.subtitle_pick_target), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Booth.TextMain, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 520.dp)) {
                    itemsIndexed(options) { _, option ->
                        val selectedRow = option.code == selected
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { onTargetLanguage(option.code); showTargetPicker = false }.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(stringResource(option.labelRes), modifier = Modifier.weight(1f), fontWeight = if (selectedRow) FontWeight.Bold else FontWeight.Normal, color = if (selectedRow) Booth.Accent else Booth.TextMain)
                            if (selectedRow) Text(stringResource(R.string.subtitle_selected), color = Booth.Accent, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NeonQuickCard(
    label: String,
    value: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Booth.BgCard)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, fontSize = 11.sp, color = accent, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Booth.TextMain, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
        NeonCard(borderColor = if (running) Booth.Accent.copy(0.7f) else Booth.Border) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (running) "กำลังแปลซับไตเติลสด..." else stringResource(R.string.subtitle_hero_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Booth.TextMain)
                        Text("${activeAsr.displayName} → ${activeTranslator.displayName} → ${stringResource(SupportedLanguages.labelResOf(settings.targetLanguageCode))}", fontSize = 12.sp, color = Booth.Accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    StatusPill(label = statusLabel, tone = tone)
                }
                if (session.message.isNotBlank()) {
                    Text(session.message, fontSize = 12.sp, color = if (session.status == SessionBus.Status.Error) Booth.Danger else Booth.TextSub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { if (running) onStop() else onStart() },
                        modifier = Modifier.weight(1f).height(52.dp),
                        colors = ButtonDefaults.buttonColors(color = if (running) Booth.Danger else Booth.Accent, contentColor = if (running) Color.White else Color(0xFF041016)),
                    ) { Text(if (running) "⏹ หยุดแปลซับ" else "▶ เริ่มแปลซับสด", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                    Button(
                        onClick = onRestart,
                        modifier = Modifier.height(52.dp),
                        colors = ButtonDefaults.buttonColors(color = Color(0xFF1A2236), contentColor = Booth.TextMain),
                        enabled = session.status != SessionBus.Status.Idle && session.status != SessionBus.Status.Stopped,
                    ) { Text("↻", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                }
                if (!canDrawOverlays) Text("⚠️ " + stringResource(R.string.subtitle_need_overlay), color = Booth.Warning, fontSize = 12.sp)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NeonChipCard("🎙️ ถอดเสียง (ASR)", activeAsr.displayName, Booth.Accent, { if (!running) showAsrPicker = true }, Modifier.weight(1f))
            NeonChipCard("🤖 แปลภาษา", activeTranslator.displayName, Booth.Violet, { if (!running) showTranslatorPicker = true }, Modifier.weight(1f))
        }

        if (!settings.geminiFlashTestMode) {
            NeonCard(borderColor = Booth.Border) {
                Row(modifier = Modifier.fillMaxWidth().clickable { showTargetPicker = true }.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🌐 แปลเป็นภาษา (แตะเปลี่ยน)", fontSize = 11.sp, color = Booth.TextSub)
                        Spacer(Modifier.height(3.dp))
                        Text(stringResource(SupportedLanguages.labelResOf(settings.targetLanguageCode)), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Booth.TextMain)
                    }
                    Box(modifier = Modifier.clip(RoundedCornerShape(50)).background(Booth.Success.copy(0.14f)).border(1.dp, Booth.Success.copy(0.5f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp)) {
                        Text("◉ Media Only", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Booth.Success)
                    }
                }
            }
        }

        if (session.outputPreview.isNotBlank() || session.inputPreview.isNotBlank()) {
            NeonCard(borderColor = Booth.Accent.copy(0.35f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LIVE PREVIEW", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Booth.Accent)
                    if (session.inputPreview.isNotBlank()) Text(session.inputPreview, fontSize = 13.sp, color = Booth.TextSub, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    if (session.outputPreview.isNotBlank()) Text(session.outputPreview, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Booth.TextMain, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if ((session.canExport || cacheInfo != null) && !running) {
            ExportPanel(fromCache = !session.canExport, cacheInfo = cacheInfo, message = exportMessage, onExport = onExportSession)
        }
        Spacer(Modifier.height(24.dp))
    }
    if (showAsrPicker) {
        ModalBottomSheet(onDismissRequest = { showAsrPicker = false }, containerColor = Booth.BgCard) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text("เลือก AI ถอดเสียง (ASR)", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Booth.TextMain, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                allAsrModels.forEach { m ->
                    val sel = m.id == activeAsr.id
                    Row(modifier = Modifier.fillMaxWidth().clickable { onSelectAsr(m); showAsrPicker = false }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) Booth.Accent else Booth.TextMain)
                            Text(if (m.isOffline) "Offline · ดาวน์โหลดลงเครื่อง" else m.modelId, fontSize = 12.sp, color = Booth.TextSub)
                        }
                        if (sel) Text("✓", color = Booth.Accent, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showTranslatorPicker) {
        ModalBottomSheet(onDismissRequest = { showTranslatorPicker = false }, containerColor = Booth.BgCard) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text("เลือก AI แปลภาษา", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Booth.TextMain, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                allTranslatorModels.forEach { m ->
                    val sel = m.id == activeTranslator.id
                    Row(modifier = Modifier.fillMaxWidth().clickable { onSelectTranslator(m); showTranslatorPicker = false }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.displayName, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, color = if (sel) Booth.Violet else Booth.TextMain)
                            Text(m.modelId.ifBlank { m.baseUrl }, fontSize = 12.sp, color = Booth.TextSub)
                        }
                        if (sel) Text("✓", color = Booth.Violet, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (showTargetPicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val options: List<LanguageOption> = SupportedLanguages.targetOptions
        val selected = settings.targetLanguageCode
        ModalBottomSheet(onDismissRequest = { showTargetPicker = false }, sheetState = sheetState, containerColor = Booth.BgCard) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(stringResource(R.string.subtitle_pick_target), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Booth.TextMain, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 520.dp)) {
                    itemsIndexed(options) { _, option ->
                        val selectedRow = option.code == selected
                        Row(modifier = Modifier.fillMaxWidth().clickable { onTargetLanguage(option.code); showTargetPicker = false }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(option.labelRes), modifier = Modifier.weight(1f), fontWeight = if (selectedRow) FontWeight.Bold else FontWeight.Normal, color = if (selectedRow) Booth.Accent else Booth.TextMain)
                            if (selectedRow) Text(stringResource(R.string.subtitle_selected), color = Booth.Accent, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
@Composable
private fun NeonCard(borderColor: Color, content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Booth.BgCard).border(BorderStroke(1.dp, borderColor), RoundedCornerShape(18.dp))) { content() }
}

@Composable
private fun NeonChipCard(title: String, value: String, accent: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Booth.BgCard).border(1.dp, accent.copy(0.45f), RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accent)
        Spacer(Modifier.height(4.dp))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Booth.TextMain)
    }
}
