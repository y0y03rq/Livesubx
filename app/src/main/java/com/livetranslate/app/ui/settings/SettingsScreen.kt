package com.livetranslate.app.ui.settings

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.livetranslate.app.BuildConfig
import com.livetranslate.app.R
import com.livetranslate.app.data.ApiKeyStore
import com.livetranslate.app.data.TranslationProvider
import com.livetranslate.app.data.UserSettings
import com.livetranslate.app.ui.components.PageTitle
import com.livetranslate.app.ui.components.SectionCard
import com.livetranslate.app.ui.components.SettingSwitchRow
import com.livetranslate.app.ui.components.StatusPill
import com.livetranslate.app.ui.components.StatusTone
import com.livetranslate.app.ui.theme.Booth
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel,
    onOpenOverlayPermission: () -> Unit,
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apiKeyFields by viewModel.apiKeyFields.collectAsStateWithLifecycle()
    val groqApiKey by viewModel.groqApiKey.collectAsStateWithLifecycle()
    val groqApiKeyFields by viewModel.groqApiKeyFields.collectAsStateWithLifecycle()
    val customApiKey by viewModel.customApiKey.collectAsStateWithLifecycle()
    val customAsrApiKey by viewModel.customAsrApiKey.collectAsStateWithLifecycle()
    val customTranslationApiKey by viewModel.customTranslationApiKey.collectAsStateWithLifecycle()
    val groqChatModel by viewModel.groqChatModel.collectAsStateWithLifecycle()
    val groqSpeechModel by viewModel.groqSpeechModel.collectAsStateWithLifecycle()
    val testResult by viewModel.testResult.collectAsStateWithLifecycle()
    val testing by viewModel.testing.collectAsStateWithLifecycle()

    var revealKey by remember { mutableStateOf(false) }
    var revealGroqKey by remember { mutableStateOf(false) }
    var showCustomAdvanced by rememberSaveable { mutableStateOf(false) }
    var customLabTab by rememberSaveable { mutableStateOf("ASR") }
    var page by rememberSaveable { mutableStateOf(SettingsPage.Home) }
    var showLogViewer by remember { mutableStateOf(false) }
    var includeKeysInBackup by remember { mutableStateOf(false) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            backupStatus = runCatching {
                val json = viewModel.exportBackupJson(includeKeysInBackup)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    ?: error("เปิดไฟล์ปลายทางไม่ได้")
                "ส่งออก Backup JSON สำเร็จ"
            }.fold({ "✅ " + it }, { "❌ ส่งออกไม่สำเร็จ: " + it.message })
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            backupStatus = runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("อ่านไฟล์ Backup ไม่ได้")
                viewModel.importBackupJson(raw).getOrThrow()
            }.fold({ "✅ " + it }, { "❌ นำเข้าไม่สำเร็จ: " + it.message })
        }
    }
    var newModelName by remember { mutableStateOf("") }
    var newModelBaseUrl by remember { mutableStateOf("https://api.openai.com/v1") }
    var newModelId by remember { mutableStateOf("") }
    var newModelApiKey by remember { mutableStateOf("") }
    var newModelIsAsr by remember { mutableStateOf(false) }

    val fieldColors = appFieldColors()
    val pipelineNeedsGroq = settings.independentAiPipelineEnabled &&
        (settings.asrProvider.equals("GROQ", true) || settings.textTranslationProvider.equals("GROQ", true) ||
            settings.asrBackupProvider.equals("GROQ", true) || settings.textTranslationBackupProvider.equals("GROQ", true))
    val pipelineNeedsGemini = settings.independentAiPipelineEnabled &&
        (settings.asrProvider.equals("GEMINI", true) || settings.textTranslationProvider.equals("GEMINI", true) ||
            settings.asrBackupProvider.equals("GEMINI", true) || settings.textTranslationBackupProvider.equals("GEMINI", true))
    val isGroq = if (settings.independentAiPipelineEnabled) pipelineNeedsGroq
        else settings.translationProvider != TranslationProvider.GEMINI
    val hasGeminiKey = apiKeyFields.any { it.text.isNotBlank() }
    val hasGroqKey = groqApiKeyFields.any { it.text.isNotBlank() }
    val hybridGeminiSelected = (settings.translationProvider == TranslationProvider.GROQ &&
        groqChatModel == "gemini-hybrid") || pipelineNeedsGemini


    val needsCustom = settings.independentAiPipelineEnabled &&
        (settings.asrProvider.equals("CUSTOM", true) || settings.textTranslationProvider.equals("CUSTOM", true) ||
            settings.asrBackupProvider.equals("CUSTOM", true) || settings.textTranslationBackupProvider.equals("CUSTOM", true))
    val hasCustomKey = when {
        (settings.asrProvider.equals("CUSTOM", true) || settings.asrBackupProvider.equals("CUSTOM", true)) &&
            (settings.textTranslationProvider.equals("CUSTOM", true) || settings.textTranslationBackupProvider.equals("CUSTOM", true)) -> customAsrApiKey.isNotBlank() && customTranslationApiKey.isNotBlank()
        settings.asrProvider.equals("CUSTOM", true) || settings.asrBackupProvider.equals("CUSTOM", true) -> customAsrApiKey.isNotBlank()
        settings.textTranslationProvider.equals("CUSTOM", true) || settings.textTranslationBackupProvider.equals("CUSTOM", true) -> customTranslationApiKey.isNotBlank()
        else -> false
    }
    val missing = mutableListOf<String>()
    if (settings.independentAiPipelineEnabled) {
        if (pipelineNeedsGroq && !hasGroqKey) missing.add("Groq API key")
        if (pipelineNeedsGemini && !hasGeminiKey) missing.add("Gemini API key")
        if (needsCustom && !hasCustomKey) missing.add("Custom API key")
    } else if (settings.translationProvider == TranslationProvider.GEMINI) {
        if (!hasGeminiKey) missing.add("Gemini API key")
    } else {
        if (!hasGroqKey) missing.add("Groq API key")
        if (hybridGeminiSelected && !hasGeminiKey) missing.add("Gemini API key")
    }
    val allReady = missing.isEmpty()
    val systemSummary = when {
        settings.independentAiPipelineEnabled -> "ถอดเสียง ${settings.asrProvider} → แปล ${settings.textTranslationProvider}"
        settings.translationProvider == TranslationProvider.GEMINI -> "Gemini Live"
        hybridGeminiSelected -> "Groq Whisper + Gemini Flash"
        else -> "Groq Whisper + Groq Chat"
    }
    val groqKeyCount = groqApiKeyFields.count { it.text.isNotBlank() }
    val geminiKeyCount = apiKeyFields.count { it.text.isNotBlank() }
    val keysSummary = "Groq " + (if (groqKeyCount == 0) "ยังไม่มี" else "$groqKeyCount คีย์") +
        " · Gemini " + (if (geminiKeyCount == 0) "ยังไม่มี" else "$geminiKeyCount คีย์")
    val scroll = rememberScrollState()
    LaunchedEffect(page) { scroll.scrollTo(0) }
    BackHandler(enabled = page != SettingsPage.Home) { page = SettingsPage.Home }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        when (page) {

            SettingsPage.Home -> {
                PageTitle(
                    title = stringResource(R.string.settings_title),
                    subtitle = stringResource(R.string.settings_subtitle),
                )
                SectionCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatusPill(
                            label = if (allReady) "พร้อมแปล · $systemSummary" else "ยังไม่พร้อม · ขาด " + missing.joinToString(" และ "),
                            tone = if (allReady) StatusTone.Ok else StatusTone.Warn,
                        )
                        if (!allReady) {
                            Button(
                                onClick = { page = SettingsPage.Keys },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) { Text("ใส่ API key", fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
                SectionCard {
                    NavRow("ระบบแปล", systemSummary) { page = SettingsPage.Ai }
                    NavRow("API Keys", keysSummary) { page = SettingsPage.Keys }
                    NavRow("ซับไตเติลลอย", "ขนาด ${settings.fontSizeSp.toInt()} sp · พื้นหลัง ${(settings.backgroundAlpha * 100).toInt()}% · สิทธิ์ overlay") { page = SettingsPage.Display }
                    NavRow("ขั้นสูง", "Prompt & Memory · เพิ่มโมเดลของคุณเอง") { page = SettingsPage.Advanced }
                    NavRow("ข้อมูลและเกี่ยวกับ", "สำรองข้อมูล · Log · เวอร์ชัน") { page = SettingsPage.Data }
                }
            }

            SettingsPage.Ai -> {
                SubPageHeader("ระบบแปล", "เลือกวิธีแปล แล้วตั้งค่าเฉพาะส่วนที่ใช้งาน") { page = SettingsPage.Home }
                SectionCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                GroupLabel("รูปแบบการทำงาน")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChoiceTile("แปลสดแบบรวม", "ใช้ระบบแปลสดเดิม", !settings.independentAiPipelineEnabled, Modifier.weight(1f)) {
                        viewModel.update { it.copy(independentAiPipelineEnabled = false) }
                    }
                    ChoiceTile("ถอดเสียง → แปล", "เลือก AI แยกสองขั้นตอน", settings.independentAiPipelineEnabled, Modifier.weight(1f)) {
                        viewModel.update { it.copy(independentAiPipelineEnabled = true) }
                    }
                }
                if (settings.independentAiPipelineEnabled) {
                    GroupLabel("1 · ถอดเสียง (ASR)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceTile("Groq", "Whisper", settings.asrProvider.equals("GROQ", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrProvider = "GROQ") } }
                        ChoiceTile("Gemini", "Audio", settings.asrProvider.equals("GEMINI", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrProvider = "GEMINI") } }
                        ChoiceTile("Custom", "API ของคุณ", settings.asrProvider.equals("CUSTOM", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrProvider = "CUSTOM") } }
                    }
                    GroupLabel("ASR Backup · สำรองการถอดเสียง")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceTile("ปิด", "ไม่ใช้สำรอง", settings.asrBackupProvider.equals("NONE", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrBackupProvider = "NONE") } }
                        ChoiceTile("Groq", "Whisper", settings.asrBackupProvider.equals("GROQ", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrBackupProvider = "GROQ") } }
                        ChoiceTile("Gemini", "Audio", settings.asrBackupProvider.equals("GEMINI", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrBackupProvider = "GEMINI") } }
                        ChoiceTile("Custom", "API", settings.asrBackupProvider.equals("CUSTOM", true), Modifier.weight(1f)) { viewModel.update { it.copy(asrBackupProvider = "CUSTOM") } }
                    }
                    GroupLabel("2 · แปลข้อความ (Translation)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceTile("Groq", "Chat", settings.textTranslationProvider.equals("GROQ", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationProvider = "GROQ") } }
                        ChoiceTile("Gemini", "Flash", settings.textTranslationProvider.equals("GEMINI", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationProvider = "GEMINI") } }
                        ChoiceTile("Custom", "OpenAI API", settings.textTranslationProvider.equals("CUSTOM", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationProvider = "CUSTOM") } }
                    }
                    GroupLabel("Translation Backup · สำรองการแปล")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceTile("ปิด", "ไม่ใช้สำรอง", settings.textTranslationBackupProvider.equals("NONE", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationBackupProvider = "NONE") } }
                        ChoiceTile("Groq", "Chat", settings.textTranslationBackupProvider.equals("GROQ", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationBackupProvider = "GROQ") } }
                        ChoiceTile("Gemini", "Flash", settings.textTranslationBackupProvider.equals("GEMINI", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationBackupProvider = "GEMINI") } }
                        ChoiceTile("Custom", "API", settings.textTranslationBackupProvider.equals("CUSTOM", true), Modifier.weight(1f)) { viewModel.update { it.copy(textTranslationBackupProvider = "CUSTOM") } }
                    }
                    StatusPill(label = "ASR: ${settings.asrProvider} → ${settings.asrBackupProvider}  ·  แปล: ${settings.textTranslationProvider} → ${settings.textTranslationBackupProvider}", tone = StatusTone.Ok)
                } else {
                    GroupLabel("ผู้ให้บริการแปลสด")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChoiceTile("Gemini Live", "แปลเสียงโดยตรง", settings.translationProvider == TranslationProvider.GEMINI, Modifier.weight(1f)) {
                            viewModel.clearTestResult()
                            viewModel.update { it.copy(translationProvider = TranslationProvider.GEMINI) }
                        }
                        ChoiceTile("Groq", "Whisper + Chat", settings.translationProvider == TranslationProvider.GROQ, Modifier.weight(1f)) {
                            viewModel.clearTestResult()
                            viewModel.update { it.copy(translationProvider = TranslationProvider.GROQ) }
                        }
                    }
                }
                    }
                }
                if (!settings.independentAiPipelineEnabled) {
                    SectionCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                val ready = when (settings.translationProvider) {
                    TranslationProvider.GEMINI -> hasGeminiKey
                    TranslationProvider.GROQ -> hasGroqKey && (!hybridGeminiSelected || hasGeminiKey)
                }
                StatusPill(
                    label = when (settings.translationProvider) {
                        TranslationProvider.GEMINI -> if (ready) "พร้อมใช้งาน · มี Gemini key แล้ว" else "ยังไม่ได้ใส่ Gemini API key"
                        TranslationProvider.GROQ -> when {
                            !hasGroqKey -> "ยังไม่ได้ใส่ Groq API key สำหรับ Whisper"
                            hybridGeminiSelected && !hasGeminiKey -> "โหมด Gemini Hybrid ต้องเพิ่ม Gemini API Key"
                            hybridGeminiSelected -> "พร้อมใช้งาน · Groq Whisper + Gemini Flash"
                            else -> "พร้อมใช้งาน · Groq Whisper + Groq Chat"
                        }
                    },
                    tone = if (ready) StatusTone.Ok else StatusTone.Warn,
                )
                if ((!settings.independentAiPipelineEnabled && settings.translationProvider == TranslationProvider.GROQ) ||
            (settings.independentAiPipelineEnabled && pipelineNeedsGemini && pipelineNeedsGroq)) {
                    Hint(
                        if (hybridGeminiSelected) {
                            "โหมดนี้ใช้ Groq Whisper ถอดเสียง แล้วส่งข้อความให้ Gemini Flash แปลเป็นไทยโดยตรง ต้องมีทั้ง Groq และ Gemini API Key"
                        } else if (hasGeminiKey) {
                            "มี Gemini เป็นตัวสำรอง จะสลับให้อัตโนมัติเมื่อ Groq เต็มโควตา หรือโมเดลปฏิเสธเนื้อหา"
                        } else {
                            "เพิ่ม Gemini API Key เพื่อเปิดใช้ Gemini เป็นตัวสำรองอัตโนมัติได้"
                        },
                    )
                }
                            if (!ready) {
                                TextButton(
                                    text = "ไปใส่ API key",
                                    onClick = { page = SettingsPage.Keys },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
        if (isGroq) {
            SectionTitle("โมเดล")
            SectionCard {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GroupLabel("ถอดเสียง (Speech-to-Text)")
                    listOf(
                        Triple("whisper-large-v3-turbo", "Whisper Large V3 Turbo", "เร็ว เหมาะกับแปลสด"),
                        Triple("whisper-large-v3", "Whisper Large V3", "เน้นความแม่นยำ"),
                    ).forEach { (model, title, desc) ->
                        OptionRow(
                            title = title,
                            description = desc,
                            selected = groqSpeechModel == model,
                        ) { viewModel.selectGroqSpeechModel(model) }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    GroupLabel("แปลภาษา (Text LLM)")
                    listOf(
                        Triple("gemini-hybrid", "Gemini แปลจากข้อความ (แนะนำ)", "ภาษาไทยลื่นสุด ใช้ประโยคก่อนหน้าเป็นบริบท ต้องมี Gemini key"),
                        Triple("openai/gpt-oss-120b", "GPT-OSS 120B", "คุณภาพและเข้าใจบริบทดี"),
                        Triple("openai/gpt-oss-20b", "GPT-OSS 20B", "เร็วกว่า"),
                        Triple("qwen/qwen3.8-27b", "Qwen 3.8 27B", "ตัวเลือกเพิ่มเติม"),
                    ).forEach { (model, title, desc) ->
                        OptionRow(
                            title = title,
                            description = desc,
                            selected = groqChatModel == model,
                        ) { viewModel.selectGroqChatModel(model) }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Hint("ภาษาต้นฉบับ: ตรวจจับอัตโนมัติ (Whisper ฟังแล้วเลือกภาษาให้เอง)")
                }
            }
        }
            }

            SettingsPage.Keys -> {
                SubPageHeader("API Keys", "จัดการคีย์หลัก คีย์สำรอง และทดสอบการเชื่อมต่อ") { page = SettingsPage.Home }
                if (isGroq || !settings.independentAiPipelineEnabled || pipelineNeedsGemini) {
        SectionTitle(if (isGroq) "Groq API Keys · สูงสุด 5 รายการ" else stringResource(R.string.settings_api))
        SectionCard {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isGroq) {
                    Hint("รับเฉพาะเสียงจากวิดีโอหรือสื่อที่กำลังเล่น ไม่ใช้ไมโครโฟน • แปลคำหยาบและเนื้อหา 18+ ตามบริบทของต้นฉบับ ไม่เซ็นเซอร์")
                    Hint("เพิ่ม Groq API Key ได้สูงสุด 5 รายการ ระบบจะเก็บคีย์ไว้ในพื้นที่จัดเก็บแบบเข้ารหัส และลองคีย์สำรองเมื่อคีย์หลักถูกจำกัดหรือใช้ไม่ได้ ทั้งนี้คีย์ใน Project เดียวกันอาจใช้โควต้าร่วมกัน")
                    GroqKeyFields(
                        apiKeyFields = groqApiKeyFields,
                        reveal = revealGroqKey,
                        viewModel = viewModel,
                        fieldColors = fieldColors,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            text = if (revealGroqKey) "ซ่อน API Keys" else "แสดง API Keys",
                            onClick = { revealGroqKey = !revealGroqKey },
                        )
                    }
                    Button(
                        onClick = {
                            viewModel.saveGroqApiKey()
                            viewModel.testGroqConnection()
                        },
                        enabled = !testing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(
                            text = if (testing) "กำลังทดสอบ..." else "บันทึกและทดสอบ Groq",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (settings.independentAiPipelineEnabled && pipelineNeedsGemini) {
                        Spacer(modifier = Modifier.height(8.dp))
                        GroupLabel("Gemini API Key · ใช้ในขั้นตอนที่เลือก Gemini")
                        GeminiKeyFields(
                            apiKeyFields = apiKeyFields,
                            reveal = revealKey,
                            viewModel = viewModel,
                            fieldColors = fieldColors,
                        )
                        Button(
                            onClick = { viewModel.saveApiKeys(); viewModel.testConnection() },
                            enabled = !testing,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColorsPrimary(),
                        ) {
                            Text(if (testing) "กำลังทดสอบ..." else "บันทึกและทดสอบ Gemini")
                        }
                    }
                } else if (!settings.independentAiPipelineEnabled || pipelineNeedsGemini) {
                    Hint(stringResource(R.string.settings_api_desc))
                    Hint(stringResource(R.string.settings_api_keys_hint))
                    GeminiKeyFields(
                        apiKeyFields = apiKeyFields,
                        reveal = revealKey,
                        viewModel = viewModel,
                        fieldColors = fieldColors,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            text = stringResource(if (revealKey) R.string.settings_hide else R.string.settings_show),
                            onClick = { revealKey = !revealKey },
                        )
                    }
                    Button(
                        onClick = { viewModel.saveApiKeys(); viewModel.testConnection() },
                        enabled = !testing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text(
                            text = stringResource(if (testing) R.string.settings_testing else R.string.settings_save_and_test),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    TextButton(
                        text = stringResource(R.string.settings_save_key_only),
                        onClick = viewModel::saveApiKeys,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!testResult.isNullOrBlank()) {
                    val resultText = testResult.orEmpty()
                    val hasOk = resultText.contains("✅")
                    val hasFail = resultText.contains("❌")
                    Text(
                        text = resultText,
                        fontSize = 13.sp,
                        color = when {
                            hasOk && !hasFail -> Booth.Success
                            hasFail && !hasOk -> Booth.Danger
                            else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        },
                    )
                }
            }
        }
                }
        if (!settings.independentAiPipelineEnabled && settings.translationProvider == TranslationProvider.GROQ) {
            SectionTitle(if (hybridGeminiSelected) "Gemini Flash API Key · จำเป็นสำหรับโหมดที่เลือก" else "Gemini สำรองอัตโนมัติ")
            SectionCard {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Hint(
                        if (hybridGeminiSelected) {
                            "Gemini Flash เป็นโมเดลแปลหลัก: Groq Whisper → Gemini Flash ต้องบันทึก Gemini API Key ก่อนเริ่มแปล"
                        } else {
                            "เมื่อ Groq ใช้งานไม่ได้ ระบบจะใช้ Gemini รับช่วงแปลชั่วคราว ควรเพิ่ม Gemini API Key อย่างน้อยหนึ่งรายการ"
                        },
                    )
                    GeminiKeyFields(
                        apiKeyFields = apiKeyFields,
                        reveal = revealKey,
                        viewModel = viewModel,
                        fieldColors = fieldColors,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            text = stringResource(if (revealKey) R.string.settings_hide else R.string.settings_show),
                            onClick = { revealKey = !revealKey },
                        )
                    }
                    Button(
                        onClick = { viewModel.saveApiKeys(); viewModel.clearTestResult() },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        Text("บันทึก Gemini สำรอง", fontWeight = FontWeight.SemiBold)
                    }
                    StatusPill(
                        label = if (hasGeminiKey) "มี Gemini สำรองพร้อมใช้" else "ยังไม่ได้ตั้งค่า Gemini สำรอง",
                        tone = if (hasGeminiKey) StatusTone.Ok else StatusTone.Warn,
                    )
                }
            }
        }
                if (needsCustom) {
                    SectionTitle("Custom Lab")
                    SectionCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            GroupLabel("เลือกงานที่ต้องการตั้งค่า")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { customLabTab = "ASR" },
                                    modifier = Modifier.weight(1f),
                                    colors = if (customLabTab == "ASR") ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                                ) { Text("ASR · ถอดเสียง") }
                                Button(
                                    onClick = { customLabTab = "TRANSLATION" },
                                    modifier = Modifier.weight(1f),
                                    colors = if (customLabTab == "TRANSLATION") ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                                ) { Text("Translation · แปลภาษา") }
                            }
                            if (customLabTab == "ASR") {
                                GroupLabel("Custom ASR")
                                OutlinedTextField(value = settings.customAsrBaseUrl, onValueChange = { v -> viewModel.update { it.copy(customAsrBaseUrl = v) } }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("ASR Base URL") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                OutlinedTextField(value = customAsrApiKey, onValueChange = viewModel::updateCustomAsrApiKey, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("ASR API Key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                OutlinedTextField(value = settings.customAsrModel, onValueChange = { v -> viewModel.update { it.copy(customAsrModel = v) } }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("ASR Model ID") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                OutlinedTextField(value = settings.customTranscriptionPath, onValueChange = { v -> viewModel.update { it.copy(customTranscriptionPath = v) } }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("ASR Endpoint Path") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                Button(onClick = { viewModel.testCustomAsrConnection(settings.customAsrBaseUrl, settings.customTranscriptionPath, settings.customAsrModel) }, modifier = Modifier.fillMaxWidth(), enabled = !testing, colors = ButtonDefaults.buttonColorsPrimary()) { Text(if (testing) "กำลังทดสอบ..." else "บันทึกและทดสอบ ASR") }
                            } else {
                                GroupLabel("Custom Translation")
                                OutlinedTextField(value = settings.customTranslationBaseUrl, onValueChange = { v -> viewModel.update { it.copy(customTranslationBaseUrl = v) } }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Translation Base URL") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                OutlinedTextField(value = customTranslationApiKey, onValueChange = viewModel::updateCustomTranslationApiKey, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Translation API Key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                OutlinedTextField(value = settings.customTranslationModel, onValueChange = { v -> viewModel.update { it.copy(customTranslationModel = v) } }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Translation Model ID") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                OutlinedTextField(value = settings.customChatPath, onValueChange = { v -> viewModel.update { it.copy(customChatPath = v) } }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Translation Endpoint Path") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                                Button(onClick = { viewModel.testCustomTranslationConnection(settings.customTranslationBaseUrl, settings.customChatPath, settings.customTranslationModel) }, modifier = Modifier.fillMaxWidth(), enabled = !testing, colors = ButtonDefaults.buttonColorsPrimary()) { Text(if (testing) "กำลังทดสอบ..." else "บันทึกและทดสอบ Translation") }
                            }
                            if (!testResult.isNullOrBlank()) Hint(testResult.orEmpty())
                        }
                    }
                }
            }

            SettingsPage.Display -> {
                SubPageHeader("ซับไตเติลลอย", "รูปแบบคำบรรยาย เสียง และหน้าต่างลอย") { page = SettingsPage.Home }
        SectionTitle(stringResource(R.string.settings_appearance))
        SectionCard {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Live preview of the floating subtitle box.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF4A5060))
                        .padding(horizontal = 14.dp, vertical = 16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = settings.backgroundAlpha.coerceIn(0f, 0.95f)))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "ตัวอย่างซับไตเติล · Sample subtitle",
                            fontSize = settings.fontSizeSp.sp,
                            color = Color.White,
                        )
                    }
                }

                // Quick presets.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PresetChip("กะทัดรัด", Modifier.weight(1f)) {
                        viewModel.update { it.copy(fontSizeSp = 14f, backgroundAlpha = 0.45f, bilingual = false) }
                    }
                    PresetChip("มาตรฐาน", Modifier.weight(1f)) {
                        viewModel.update { it.copy(fontSizeSp = 18f, backgroundAlpha = 0.65f) }
                    }
                    PresetChip("อ่านง่าย", Modifier.weight(1f)) {
                        viewModel.update { it.copy(fontSizeSp = 26f, backgroundAlpha = 0.8f, bilingual = true) }
                    }
                }

                SliderRow(
                    title = "ขนาดตัวอักษร",
                    valueText = "${settings.fontSizeSp.toInt()} sp",
                ) {
                    Slider(
                        value = settings.fontSizeSp,
                        onValueChange = { size -> viewModel.update { it.copy(fontSizeSp = size) } },
                        valueRange = 12f..32f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SliderRow(
                    title = "ความทึบพื้นหลัง",
                    valueText = "${(settings.backgroundAlpha * 100).toInt()}%",
                ) {
                    Slider(
                        value = settings.backgroundAlpha,
                        onValueChange = { a -> viewModel.update { it.copy(backgroundAlpha = a) } },
                        valueRange = 0f..0.95f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (settings.translationProvider == TranslationProvider.GEMINI) {
                SettingSwitchRow(
                    title = stringResource(R.string.settings_bilingual),
                    summary = stringResource(
                        if (settings.bilingual) {
                            R.string.settings_bilingual_on
                        } else {
                            R.string.settings_bilingual_off
                        },
                    ),
                    checked = settings.bilingual,
                    onCheckedChange = { c -> viewModel.update { it.copy(bilingual = c) } },
                )
            }
            TextButton(
                text = stringResource(R.string.settings_reset_appearance),
                onClick = viewModel::resetSubtitleAppearance,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        // ---------------------------------------------------------------- Voice (Gemini only)
        if (settings.translationProvider == TranslationProvider.GEMINI) {
            SectionTitle(stringResource(R.string.settings_voice))
            SectionCard {
                SettingSwitchRow(
                    title = stringResource(R.string.settings_play_voice),
                    summary = stringResource(R.string.settings_play_voice_summary),
                    checked = settings.playTranslatedAudio,
                    onCheckedChange = { c -> viewModel.update { it.copy(playTranslatedAudio = c) } },
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SliderRow(
                        title = "ระดับเสียง",
                        valueText = buildString {
                            append("${(settings.translatedVolume * 100).toInt()}%")
                            if (settings.translatedVolume > 1f) append(" (บูสต์)")
                        },
                    ) {
                        Slider(
                            value = settings.translatedVolume.coerceIn(0f, 2f),
                            onValueChange = { v ->
                                viewModel.update { it.copy(translatedVolume = v.coerceIn(0f, 2f)) }
                            },
                            valueRange = 0f..2f,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Hint(stringResource(R.string.settings_voice_volume_hint))
                }
            }
        }
                SectionTitle("หน้าต่างลอย")
                SectionCard {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                GroupLabel("เวลาซ่อน Top Bar หน้าต่างลอยอัตโนมัติ (Auto-Hide)")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("2 วิ" to 2_000L, "3 วิ" to 3_000L, "5 วิ" to 5_000L, "เปิดตลอด" to 0L).forEach { (label, ms) ->
                        val active = settings.overlayAutoHideMs == ms
                        Button(
                            onClick = { viewModel.update { it.copy(overlayAutoHideMs = ms) } },
                            modifier = Modifier.weight(1f),
                            colors = if (active) ButtonDefaults.buttonColorsPrimary() else ButtonDefaults.buttonColors(),
                        ) { Text(label, fontSize = 12.sp) }
                    }
                }
                    }
                }
        SectionTitle(stringResource(R.string.settings_permissions))
        SectionCard {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = stringResource(R.string.settings_open_overlay),
                    onClick = onOpenOverlayPermission,
                    modifier = Modifier.fillMaxWidth(),
                )
                Hint(stringResource(R.string.settings_permissions_hint))
            }
        }
            }

            SettingsPage.Advanced -> {
                SubPageHeader("ขั้นสูง", "Prompt, Memory และโมเดลที่เพิ่มเอง") { page = SettingsPage.Home }
                SectionTitle("Prompt & Memory")
                SectionCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (settings.independentAiPipelineEnabled) {
                    StatusPill(
                        label = "Pipeline ที่เลือก: ${settings.asrProvider} → ${settings.textTranslationProvider}",
                        tone = StatusTone.Ok,
                    )
                    GroupLabel("ASR System Memory")
                    OutlinedTextField(value = settings.asrSystemMemory, onValueChange = { v -> viewModel.update { it.copy(asrSystemMemory = v) } }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6, label = { androidx.compose.material3.Text("System Memory · ASR") }, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                    GroupLabel("ASR System Prompt")
                    OutlinedTextField(value = settings.asrSystemPrompt, onValueChange = { v -> viewModel.update { it.copy(asrSystemPrompt = v) } }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 8, label = { androidx.compose.material3.Text("System Prompt · ASR") }, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                    GroupLabel("Translation System Memory")
                    OutlinedTextField(value = settings.translationSystemMemory, onValueChange = { v -> viewModel.update { it.copy(translationSystemMemory = v) } }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6, label = { androidx.compose.material3.Text("System Memory · Translation") }, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                    GroupLabel("Translation System Prompt")
                    OutlinedTextField(value = settings.translationSystemPrompt, onValueChange = { v -> viewModel.update { it.copy(translationSystemPrompt = v) } }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 8, label = { androidx.compose.material3.Text("System Prompt · Translation") }, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Hint("บันทึกอัตโนมัติทุกครั้งที่พิมพ์")
                        TextButton(text = "ล้างทั้งหมด", onClick = { viewModel.update { it.copy(asrSystemMemory = "", asrSystemPrompt = "", translationSystemMemory = "", translationSystemPrompt = "") } })
                    }
                    val totalPromptChars = settings.translationSystemMemory.length + settings.translationSystemPrompt.length
                    val estTokens = (totalPromptChars / 3.5).toInt()
                    val warnColor = when {
                        totalPromptChars > 4000 -> Booth.Danger
                        totalPromptChars > 1500 -> Booth.Warning
                        else -> Booth.Success
                    }
                    Text(
                        text = "ความยาวรวม: $totalPromptChars ตัวอักษร (~$estTokens tokens)" +
                            when {
                                totalPromptChars > 4000 -> " • ⚠️ ยาวมาก อาจทำให้ซับดีเลย์"
                                totalPromptChars > 1500 -> " • ควรกระชับเพื่อลด Latency"
                                else -> " • เหมาะสมสำหรับ Real-time"
                            },
                        fontSize = 12.sp,
                        color = warnColor,
                    )
                    GroupLabel("สลับโปรไฟล์ Prompt & Memory (1 แตะ)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.livetranslate.app.data.BuiltInPromptProfiles.presets.take(2).forEach { p ->
                            Button(
                                onClick = {
                                    viewModel.update {
                                        it.copy(
                                            translationSystemPrompt = p.systemPrompt,
                                            translationSystemMemory = p.systemMemory,
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(),
                            ) { Text(p.name, fontSize = 12.sp) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.livetranslate.app.data.BuiltInPromptProfiles.presets.drop(2).forEach { p ->
                            Button(
                                onClick = {
                                    viewModel.update {
                                        it.copy(
                                            translationSystemPrompt = p.systemPrompt,
                                            translationSystemMemory = p.systemMemory,
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(),
                            ) { Text(p.name, fontSize = 12.sp) }
                        }
                    }
                    TextButton(text = "รีเซ็ต Prompt แปลเป็นค่าเริ่มต้น", onClick = { viewModel.update { it.copy(translationSystemPrompt = UserSettings.Defaults.DEFAULT_SYSTEM_PROMPT) } })
                    Hint("System Memory และ Prompt จะถูกบันทึกใน DataStore และส่งไปยังขั้นตอนที่เลือกจริง ส่วน API Key จัดเก็บใน EncryptedSharedPreferences")
                        } else {
                            Hint("ใช้ได้เมื่อเลือกโหมด “ถอดเสียง → แปล” ที่หน้า ระบบแปล")
                        }
                    }
                }
                SectionTitle("เพิ่มโมเดลของคุณเอง")
        SectionCard {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceTile("ตัวถอดเสียง (ASR)", "แสดงในหน้าหลักของแอป", newModelIsAsr, Modifier.weight(1f)) { newModelIsAsr = true }
                    ChoiceTile("ตัวแปลภาษา", "แสดงในหน้าหลักของแอป", !newModelIsAsr, Modifier.weight(1f)) { newModelIsAsr = false }
                }
                OutlinedTextField(value = newModelName, onValueChange = { newModelName = it }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("ชื่อโมเดล (เช่น Grok / Nemotron / MyAI)") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(value = newModelBaseUrl, onValueChange = { newModelBaseUrl = it }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Base URL") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(value = newModelId, onValueChange = { newModelId = it }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("Model ID") }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = fieldColors)
                OutlinedTextField(value = newModelApiKey, onValueChange = { newModelApiKey = it }, modifier = Modifier.fillMaxWidth(), label = { androidx.compose.material3.Text("API Key") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(16.dp), colors = fieldColors)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (newModelName.isNotBlank() && newModelId.isNotBlank()) {
                                val role = if (newModelIsAsr) com.livetranslate.app.data.ModelRole.ASR else com.livetranslate.app.data.ModelRole.TRANSLATOR
                                val path = if (newModelIsAsr) "/audio/transcriptions" else "/chat/completions"
                                val cfg = com.livetranslate.app.data.AiModelConfig(
                                    id = "custom_${System.currentTimeMillis()}",
                                    displayName = newModelName.trim(),
                                    role = role,
                                    engineType = com.livetranslate.app.data.ModelEngineType.OPENAI_COMPATIBLE,
                                    baseUrl = newModelBaseUrl.trim(),
                                    endpointPath = path,
                                    modelId = newModelId.trim(),
                                )
                                viewModel.addCustomModel(cfg, newModelApiKey.trim())
                                newModelName = ""
                                newModelId = ""
                                newModelApiKey = ""
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text("เพิ่มเข้ารายการในหน้าหลัก") }
                    Button(
                        onClick = {
                            viewModel.updateCustomApiKey(newModelApiKey.trim())
                            viewModel.testCustomAiConnection(
                                newModelBaseUrl.trim(),
                                if (newModelIsAsr) "/audio/transcriptions" else "/chat/completions",
                                newModelId.trim(),
                            )
                        },
                        enabled = !testing && newModelId.isNotBlank() && newModelApiKey.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(),
                    ) { Text("เทสคีย์") }
                }
                val savedCustoms = remember(settings.customModelsJson) {
                    com.livetranslate.app.data.BuiltInModels.decodeCustomModels(settings.customModelsJson)
                }
                if (savedCustoms.isNotEmpty()) {
                    GroupLabel("Custom Models ที่เพิ่มไว้ (${savedCustoms.size})")
                    savedCustoms.forEach { m ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${m.displayName} (${m.role.name})", fontWeight = FontWeight.Medium)
                                Hint(m.modelId)
                            }
                            TextButton(text = "ลบ", onClick = { viewModel.removeCustomModel(m.id) })
                        }
                    }
                }
            }
        }
            }

            SettingsPage.Data -> {
                SubPageHeader("ข้อมูลและเกี่ยวกับ", "สำรองข้อมูล ดู Log และข้อมูลแอป") { page = SettingsPage.Home }
        SectionTitle(stringResource(R.string.settings_about))
        SectionCard {
            val context = LocalContext.current
            val githubUrl = stringResource(R.string.github_url).trim()
            val diagnosticsCopied = stringResource(R.string.settings_diagnostics_copied)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME) +
                        " (" + BuildConfig.GIT_SHA + ")",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                SettingSwitchRow(
                    title = "เก็บซับรอบล่าสุดไว้ส่งออกภายหลัง",
                    summary = "เก็บต้นฉบับ + คำแปลไว้ในเครื่อง เปิดแอปใหม่แล้วบันทึกเป็น SRT/TXT/Markdown ได้ที่หน้าแรก",
                    checked = settings.cacheSessionSubtitles,
                    onCheckedChange = { c -> viewModel.update { it.copy(cacheSessionSubtitles = c) } },
                )
                TextButton(
                    text = "ล้างซับที่เก็บไว้",
                    onClick = {
                        com.livetranslate.app.util.SrtExporter.clearCache(context)
                        com.livetranslate.app.util.SessionHistoryCache.deleteDisk(context)
                        backupStatus = "ล้างซับที่เก็บไว้แล้ว"
                    },
                )
                SettingSwitchRow(
                    title = "รวม API Key ในไฟล์ Backup",
                    summary = "ปิดไว้เป็นค่าเริ่มต้นเพื่อความปลอดภัย (ห้ามแชร์ไฟล์หากเปิด)",
                    checked = includeKeysInBackup,
                    onCheckedChange = { includeKeysInBackup = it },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { exportBackupLauncher.launch("livesubx-backup.json") },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) { Text("Export ไฟล์ JSON") }
                    Button(
                        onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(),
                    ) { Text("Import ไฟล์ JSON") }
                }
                if (!backupStatus.isNullOrBlank()) Hint(backupStatus.orEmpty())
                Button(
                    onClick = {
                        val srt = com.livetranslate.app.util.SrtExporter.buildSrt(bilingual = settings.bilingual)
                        if (srt.isBlank()) {
                            backupStatus = "⚠️ ยังไม่มีข้อความซับในรอบล่าสุดสำหรับสร้าง .srt"
                        } else {
                            val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                            cm?.setPrimaryClip(android.content.ClipData.newPlainText("livesubx_subtitles.srt", srt))
                            backupStatus = "✅ คัดลอกซับ .srt (${com.livetranslate.app.util.SrtExporter.cueCount()} ประโยค) ลงคลิปบอร์ดแล้ว"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(),
                ) { Text("Export ซับเป็น .srt (พร้อม Timestamp)") }
                Button(
                    onClick = { showLogViewer = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(),
                ) { Text("เปิดดู Log File (Copy ได้)") }
                if (showLogViewer) {
                    LogViewerDialog(onDismiss = { showLogViewer = false })
                }
                TextButton(
                    text = stringResource(R.string.settings_copy_diagnostics),
                    onClick = {
                        // Never includes API keys; only versions, chosen models and recent events.
                        val header = buildString {
                            appendLine("live-translate diagnostics")
                            appendLine("version=${BuildConfig.VERSION_NAME} commit=${BuildConfig.GIT_SHA}")
                            appendLine("android=${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT}) device=${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                            appendLine("provider=${settings.translationProvider} geminiModel=${settings.modelId} target=${settings.targetLanguageCode} audio=${settings.audioSourceMode}")
                            appendLine("groqChatModel=$groqChatModel groqSpeechModel=$groqSpeechModel")
                            appendLine("translationPromptChars=${settings.translationSystemPrompt.length}")
                        }
                        val report = com.livetranslate.app.util.DiagnosticsLog.buildReport(header)
                        runCatching {
                            val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                            clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("diagnostics", report))
                            android.widget.Toast.makeText(context, diagnosticsCopied, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (githubUrl.isNotBlank()) {
                    TextButton(
                        text = stringResource(R.string.settings_github_open),
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(githubUrl)),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
            }

        }
        Spacer(modifier = Modifier.height(28.dp))
    }
}

// ====================================================================== helpers

@Composable
private fun appFieldColors(): TextFieldColors {
    // Dark-mode safe field colors (explicit text / cursor colors).
    val scheme = MiuixTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = scheme.onSurface,
        unfocusedTextColor = scheme.onSurface,
        disabledTextColor = scheme.disabledOnSurface,
        focusedBorderColor = Booth.Accent,
        unfocusedBorderColor = scheme.outline.copy(alpha = 0.45f),
        focusedLabelColor = Booth.Accent,
        unfocusedLabelColor = scheme.onSurfaceVariantSummary,
        cursorColor = Booth.Accent,
        focusedContainerColor = scheme.surface,
        unfocusedContainerColor = scheme.surface,
        focusedPlaceholderColor = scheme.onSurfaceVariantSummary,
        unfocusedPlaceholderColor = scheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun SectionTitle(text: String) {
    SmallTitle(
        text = text,
        modifier = Modifier.padding(horizontal = 24.dp),
    )
}

@Composable
private fun GroupLabel(text: String) {
    Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    )
}

/** Large tappable tile used for the provider switch. */
@Composable
private fun ChoiceTile(
    title: String,
    description: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Booth.Accent.copy(alpha = 0.14f) else MiuixTheme.colorScheme.secondaryContainer)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Booth.Accent else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Booth.Accent else MiuixTheme.colorScheme.onSurface,
        )
        Text(
            text = description,
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/** One selectable model row: title + short description, check mark on the right. */
@Composable
private fun OptionRow(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Booth.Accent.copy(alpha = 0.14f) else MiuixTheme.colorScheme.secondaryContainer)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Booth.Accent else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (selected) Booth.Accent else MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (selected) {
            Text(text = "✓", fontWeight = FontWeight.Bold, color = Booth.Accent)
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MiuixTheme.colorScheme.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** Title on the left, value chip on the right, slider below. */
@Composable
private fun SliderRow(
    title: String,
    valueText: String,
    slider: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Booth.AccentSoft.copy(alpha = 0.22f))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            ) {
                Text(
                    text = valueText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Booth.Accent,
                )
            }
        }
        slider()
    }
}

/** Groq credentials: the first row is primary; additional rows are failover keys. */
@Composable
private fun GroqKeyFields(
    apiKeyFields: List<TextFieldValue>,
    reveal: Boolean,
    viewModel: SettingsViewModel,
    fieldColors: TextFieldColors,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        apiKeyFields.forEachIndexed { index, field ->
            val canAdd = index == apiKeyFields.lastIndex && apiKeyFields.size < ApiKeyStore.MAX_GROQ_KEYS
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { viewModel.updateGroqApiKeyField(index, it) },
                    modifier = Modifier.weight(1f),
                    label = {
                        androidx.compose.material3.Text(
                            if (index == 0) "Groq Primary Key" else "Groq Backup Key $index",
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                )
                if (canAdd) {
                    IconButton(onClick = viewModel::addGroqApiKeyField, modifier = Modifier.size(40.dp)) {
                        Icon(Icons.Outlined.Add, contentDescription = "เพิ่ม Groq API Key", tint = Booth.Accent)
                    }
                }
                if (index > 0) {
                    IconButton(
                        onClick = { viewModel.removeGroqApiKeyField(index) },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(Icons.Outlined.Remove, contentDescription = "ลบ Groq API Key", tint = Booth.Danger)
                    }
                }
            }
        }
    }
}

/** Gemini API key rows (up to [ApiKeyStore.MAX_KEYS]) with add / remove buttons. */
@Composable
private fun GeminiKeyFields(
    apiKeyFields: List<TextFieldValue>,
    reveal: Boolean,
    viewModel: SettingsViewModel,
    fieldColors: TextFieldColors,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        apiKeyFields.forEachIndexed { index, field ->
            val canAdd = index == apiKeyFields.lastIndex && apiKeyFields.size < ApiKeyStore.MAX_KEYS
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = field,
                    onValueChange = { viewModel.updateApiKeyField(index, it) },
                    modifier = Modifier.weight(1f),
                    label = { androidx.compose.material3.Text(stringResource(R.string.settings_api_key_n, index + 1)) },
                    singleLine = true,
                    visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                )
                if (canAdd) {
                    IconButton(onClick = viewModel::addApiKeyField, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.settings_add_key),
                            tint = Booth.Accent,
                        )
                    }
                }
                if (index > 0) {
                    IconButton(onClick = { viewModel.removeApiKeyField(index) }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            Icons.Outlined.Remove,
                            contentDescription = stringResource(R.string.settings_remove_key),
                            tint = Booth.Danger,
                        )
                    }
                }
            }
        }
    }
}


private enum class SettingsPage { Home, Ai, Keys, Display, Advanced, Data }

@Composable
private fun NavRow(
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(text = title, fontWeight = FontWeight.Medium)
            Text(
                text = summary,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        Text(
            text = "›",
            fontSize = 22.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun SubPageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        TextButton(text = "‹ ตั้งค่า", onClick = onBack)
        Text(text = title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
