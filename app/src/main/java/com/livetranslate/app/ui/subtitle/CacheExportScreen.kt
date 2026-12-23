package com.livetranslate.app.ui.subtitle

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.livetranslate.app.util.CachedSession
import com.livetranslate.app.util.CollisionPolicy
import com.livetranslate.app.util.ExportContent
import com.livetranslate.app.util.ExportFileNaming
import com.livetranslate.app.util.ExportFormat
import com.livetranslate.app.util.ExportTranslator
import com.livetranslate.app.util.SessionExport
import com.livetranslate.app.util.SessionLibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun CacheExportScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sessions by remember { mutableStateOf<List<CachedSession>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var search by remember { mutableStateOf("") }
    var includeOriginal by remember { mutableStateOf(false) }
    var includeTranslation by remember { mutableStateOf(true) }
    var prefixesEnabled by remember { mutableStateOf(true) }
    var collisionPolicy by remember { mutableStateOf(CollisionPolicy.APPEND_NUMBER) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    var storageLabel by remember { mutableStateOf(SessionLibraryRepository.storageFolderName(context) ?: "พื้นที่ส่วนตัวของแอป") }
    var exportTreeUri by remember { mutableStateOf(context.getSharedPreferences("export_storage", 0).getString("tree_uri", null)?.let(Uri::parse)) }
    var exportFolderLabel by remember { mutableStateOf(exportTreeUri?.let { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, it)?.name } ?: "Downloads") }
    var sourceNameInput by remember { mutableStateOf("") }
    var customPrefix by remember { mutableStateOf("") }
    var activityExpanded by remember { mutableStateOf(false) }
    fun reload() {
        scope.launch {
            sessions = withContext(Dispatchers.IO) { SessionLibraryRepository.list(context) }
            if (selectedId == null || sessions.none { it.id == selectedId }) selectedId = sessions.firstOrNull()?.id
        }
    }
    val cacheImportPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            scope.launch {
                status = "กำลังนำเข้า Cache…"
                val result = runCatching { withContext(Dispatchers.IO) { SessionLibraryRepository.importFromUri(context, uri) } }
                status = result.fold({ "นำเข้า Session แล้ว: ${it.title}" }, { "นำเข้าไม่สำเร็จ: ${it.message.orEmpty()}" })
                reload()
            }
        }
    }
    val exportFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                exportTreeUri = uri
                context.getSharedPreferences("export_storage", 0).edit().putString("tree_uri", uri.toString()).apply()
                exportFolderLabel = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri)?.name ?: "Selected folder"
            }.onFailure { status = "เลือกโฟลเดอร์ส่งออกไม่สำเร็จ: ${it.message}" }
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
                SessionLibraryRepository.setStorageTreeUri(context, uri)
                storageLabel = SessionLibraryRepository.storageFolderName(context) ?: "พื้นที่ส่วนตัวของแอป"
                status = "ตั้งค่าโฟลเดอร์ Cache แล้ว"
                reload()
            }.onFailure { status = "เลือกโฟลเดอร์ไม่สำเร็จ: ${it.message}" }
        }
    }

    LaunchedEffect(Unit) { reload() }

    val selected = sessions.firstOrNull { it.id == selectedId }
    val visible = sessions.filter {
        search.isBlank() || it.title.contains(search, true) ||
            it.sourceMediaName.contains(search, true)
    }
    LaunchedEffect(selected?.id) {
        sourceNameInput = selected?.let { it.sourceMediaName.ifBlank { it.title } }.orEmpty()
    }
    LaunchedEffect(selected?.targetLanguageCode) {
        customPrefix = selected?.targetLanguageCode?.let {
            context.getSharedPreferences("export_prefixes", 0).getString(it, "").orEmpty()
        }.orEmpty()
    }
    val baseName = sourceNameInput.ifBlank { selected?.let { it.sourceMediaName.ifBlank { it.title } }.orEmpty() }
    val targetPreview = selected?.let {
        ExportFileNaming.fileName(baseName, it.targetLanguageCode, prefixesEnabled = prefixesEnabled, customPrefixes = mapOf(it.targetLanguageCode to customPrefix))
    }.orEmpty()
    val sourcePreview = selected?.let {
        val base = ExportFileNaming.sanitizeBaseName(baseName)
        if (prefixesEnabled) "ORIG_$base.srt" else "$base-original.srt"
    }.orEmpty()

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Subtitle Cache", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("เก็บแต่ละ Session แยกกัน · ลบ Cache ไม่กระทบไฟล์ที่ Export แล้ว", fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ตำแหน่ง Cache", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(storageLabel, fontSize = 11.sp)
            }
            Button(onClick = { folderPicker.launch(SessionLibraryRepository.storageTreeUri(context)) }) {
                Text("เลือกโฟลเดอร์")
            }
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { androidx.compose.material3.Text("ค้นหา Session") },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Cache Activity · Saved · ${sessions.size} sessions", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                if (activityExpanded) Text("บันทึกอัตโนมัติทุก 5 cues และเมื่อหยุด Session · มี internal fallback", fontSize = 11.sp)
            }
            TextButton(onClick = { activityExpanded = !activityExpanded }) {
                androidx.compose.material3.Text(if (activityExpanded) "ย่อ" else "รายละเอียด")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                scope.launch {
                    status = "กำลังตรวจและซ่อม Cache…"
                    val result = withContext(Dispatchers.IO) { SessionLibraryRepository.repair(context) }
                    status = "ซ่อม Cache เสร็จ: กู้คืน ${result.restored} · แยกไฟล์เสีย ${result.quarantined} · ลบไฟล์ชั่วคราว ${result.removedTemporary}" +
                        if (result.migratedLegacy) " · กู้ Legacy Cache แล้ว" else ""
                    reload()
                }
            }) { Text("ซ่อม Cache") }
            Button(onClick = { reload() }) { Text("รีเฟรช") }
            Button(onClick = { cacheImportPicker.launch(arrayOf("application/json", "text/json", "*/*")) }) { Text("นำเข้า Cache") }
            Button(onClick = { confirmClear = true }, enabled = sessions.isNotEmpty()) { Text("ล้าง Cache ทั้งหมด") }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(visible, key = { it.id }) { item ->
                val active = item.id == selectedId
                Column(
                    modifier = Modifier.fillMaxWidth().clickable { selectedId = item.id }
                        .padding(vertical = 9.dp, horizontal = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.title, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                            Text(
                                "${item.cueCount} cues · ${item.targetLanguageCode.uppercase()} · " +
                                    java.text.DateFormat.getDateTimeInstance(
                                        java.text.DateFormat.SHORT, java.text.DateFormat.SHORT,
                                    ).format(java.util.Date(item.updatedAtMs)),
                                fontSize = 11.sp,
                            )
                            if (item.sourceMediaName.isNotBlank()) Text(item.sourceMediaName, fontSize = 11.sp)
                        }
                        if (active) Text("✓")
                        TextButton(onClick = { confirmDeleteId = item.id }) { androidx.compose.material3.Text("ลบ") }
                    }
                }
            }
        }
        if (selected != null) {
            androidx.compose.material3.HorizontalDivider()

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Session ที่เลือก", fontWeight = FontWeight.Bold)
                    Text("กู้คืนไปยัง Cache ล่าสุดสำหรับดู/Export · ไม่ได้เริ่มจับเสียงใหม่", fontSize = 11.sp)
                }
                Button(onClick = {
                    scope.launch {
                        val restored = withContext(Dispatchers.IO) { SessionLibraryRepository.restoreToLatest(context, selected.id) }
                        status = if (restored != null) "กู้คืน Session ล่าสุดแล้ว: ${restored.title}" else "ไม่พบ Session ที่ต้องการกู้คืน"
                    }
                }) { Text("กู้คืน Session") }
            }
            Text("Export Manager", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            OutlinedTextField(
                value = sourceNameInput,
                onValueChange = { sourceNameInput = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { androidx.compose.material3.Text("ชื่อสื่อต้นฉบับสำหรับตั้งชื่อไฟล์") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            SessionLibraryRepository.save(context, selected.copy(sourceMediaName = sourceNameInput.trim()))
                        }
                        reload()
                    }
                }) { Text("บันทึกชื่อ") }
                Column(modifier = Modifier.weight(1f)) {
                    Text("ปลายทาง: $exportFolderLabel", fontSize = 11.sp)
                }
                Button(onClick = { exportFolderPicker.launch(exportTreeUri) }) { Text("เลือกโฟลเดอร์ส่งออก") }
            }
            Text("ชื่อไฟล์ตัวอย่าง", fontSize = 12.sp)
            Text(if (includeTranslation) targetPreview else "—", fontWeight = FontWeight.Medium)
            if (includeOriginal) Text(sourcePreview, fontWeight = FontWeight.Medium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = includeTranslation, onCheckedChange = { includeTranslation = it })
                Text("คำแปล (${selected.targetLanguageCode})")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = includeOriginal, onCheckedChange = { includeOriginal = it })
                Text("ต้นฉบับ (แยกไฟล์)")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = prefixesEnabled, onCheckedChange = { prefixesEnabled = it })
                Text("ใช้ Language Prefix")
            }
            OutlinedTextField(
                value = customPrefix,
                onValueChange = {
                    customPrefix = it
                    selected.targetLanguageCode.let { code ->
                        context.getSharedPreferences("export_prefixes", 0).edit().putString(code, it).apply()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { androidx.compose.material3.Text("Prefix สำหรับ ${selected.targetLanguageCode}") },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = { collisionPolicy = CollisionPolicy.APPEND_NUMBER }) {
                    androidx.compose.material3.Text(if (collisionPolicy == CollisionPolicy.APPEND_NUMBER) "✓ ต่อเลข" else "ต่อเลข")
                }
                TextButton(onClick = { collisionPolicy = CollisionPolicy.SKIP }) {
                    androidx.compose.material3.Text(if (collisionPolicy == CollisionPolicy.SKIP) "✓ ข้าม" else "ข้าม")
                }
                TextButton(onClick = { collisionPolicy = CollisionPolicy.REPLACE }) {
                    androidx.compose.material3.Text(if (collisionPolicy == CollisionPolicy.REPLACE) "✓ แทนที่" else "แทนที่")
                }
            }
            Button(
                onClick = {
                    if (!includeOriginal && !includeTranslation) {
                        status = "เลือกอย่างน้อยหนึ่งภาษา"
                        return@Button
                    }
                    scope.launch {
                        status = "กำลังส่งออก…"
                        val result = runCatching { withContext(Dispatchers.IO) {
                            val outputs = mutableListOf<Pair<String, String>>()
                            if (includeTranslation) {
                                outputs += ExportFileNaming.fileName(
                                    baseName, selected.targetLanguageCode, prefixesEnabled = prefixesEnabled,
                                    customPrefixes = mapOf(selected.targetLanguageCode to customPrefix),
                                ) to SessionExport.buildSrt(selected.cues, ExportContent.TRANSLATION)
                            }
                            if (includeOriginal) {
                                val name = if (prefixesEnabled) {
                                    "ORIG_${ExportFileNaming.sanitizeBaseName(baseName)}.srt"
                                } else {
                                    "${ExportFileNaming.sanitizeBaseName(baseName)}-original.srt"
                                }
                                outputs += name to SessionExport.buildSrt(selected.cues, ExportContent.SOURCE)
                            }
                            val existing = exportTreeUri?.let { ExportTranslator.existingTreeNames(context, it) } ?: ExportTranslator.existingDownloadNames(context)
                            val saved = mutableListOf<String>()
                            val skipped = mutableListOf<String>()
                            var names = existing
                            for ((requested, body) in outputs) {
                                val resolved = ExportFileNaming.resolveCollision(requested, names, collisionPolicy)
                                if (resolved == null) {
                                    skipped += requested
                                    continue
                                }
                                if (body.isBlank()) {
                                    skipped += resolved
                                    continue
                                }
                                val write = exportTreeUri?.let { treeUri ->
                                    ExportTranslator.saveToTree(
                                        context, treeUri, resolved, body, ExportFormat.SRT.mimeType,
                                        replaceExisting = collisionPolicy == CollisionPolicy.REPLACE,
                                    )
                                } ?: ExportTranslator.saveToDownloads(
                                    context, resolved, body, ExportFormat.SRT.mimeType,
                                    replaceExisting = collisionPolicy == CollisionPolicy.REPLACE,
                                )
                                write.getOrThrow()
                                saved += resolved
                                names = names + resolved
                            }
                            "บันทึก ${saved.size} ไฟล์" +
                                if (skipped.isNotEmpty()) " · ข้าม ${skipped.size} ไฟล์ที่ชื่อซ้ำ" else ""
                        } }
                        status = result.getOrElse { "ส่งออกไม่สำเร็จ: ${it.message.orEmpty()}" }
                    }
                },
                enabled = includeOriginal || includeTranslation,
            ) { Text(if (exportTreeUri == null) "Export ไปยัง Downloads" else "Export ไปยัง $exportFolderLabel") }

            Button(
                onClick = {
                    scope.launch {
                        status = "กำลังสร้าง ZIP ต้นฉบับ + คำแปล…"
                        val result = runCatching { withContext(Dispatchers.IO) {
                            val bytes = SessionExport.buildZip(selected.cues)
                            val requested = "${ExportFileNaming.sanitizeBaseName(baseName)}-Livesubx.zip"
                            val existing = exportTreeUri?.let { ExportTranslator.existingTreeNames(context, it) }
                                ?: ExportTranslator.existingDownloadNames(context)
                            val resolved = ExportFileNaming.resolveCollision(requested, existing, collisionPolicy)
                                ?: error("ข้ามไฟล์ ZIP เพราะชื่อซ้ำ")
                            val write = exportTreeUri?.let { tree ->
                                ExportTranslator.saveBytesToTree(context, tree, resolved, bytes, "application/zip", collisionPolicy == CollisionPolicy.REPLACE)
                            } ?: ExportTranslator.saveBytesToDownloads(context, resolved, bytes, "application/zip", collisionPolicy == CollisionPolicy.REPLACE)
                            write.getOrThrow()
                        } }
                        status = result.fold({ "สร้าง ZIP สำเร็จ: $it" }, { "สร้าง ZIP ไม่สำเร็จ: ${it.message.orEmpty()}" })
                    }
                },
                enabled = selected.cues.isNotEmpty(),
            ) { Text("Export ZIP · Original + Translation") }
            status?.let { Text(it, fontSize = 12.sp) }
        } else if (sessions.isEmpty()) {
            Text("ยังไม่มี Session ใน Cache", fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { androidx.compose.material3.Text("ล้าง Cache ทั้งหมด?") },
            text = { androidx.compose.material3.Text("จะลบเฉพาะข้อมูล Session ภายใน Cache ไม่ลบไฟล์ที่ Export แล้ว") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        withContext(Dispatchers.IO) { SessionLibraryRepository.clearAll(context) }
                        selectedId = null
                        reload()
                    }
                }) { androidx.compose.material3.Text("ล้างทั้งหมด") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { androidx.compose.material3.Text("ยกเลิก") } },
        )
    }
    confirmDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmDeleteId = null },
            title = { androidx.compose.material3.Text("ลบ Session นี้?") },
            text = { androidx.compose.material3.Text("ไฟล์ Export ที่บันทึกไว้จะไม่ถูกลบ") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteId = null
                    scope.launch {
                        withContext(Dispatchers.IO) { SessionLibraryRepository.delete(context, id) }
                        reload()
                    }
                }) { androidx.compose.material3.Text("ลบ") }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteId = null }) { androidx.compose.material3.Text("ยกเลิก") } },
        )
    }
}
