package com.livetranslate.app.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.livetranslate.app.util.DiagnosticsLog
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LogViewerDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var errorsOnly by remember { mutableStateOf(false) }
    var logs by remember { mutableStateOf(DiagnosticsLog.snapshot().reversed()) }
    val filtered = remember(logs, errorsOnly) {
        if (errorsOnly) logs.filter {
            it.contains("[error]", ignoreCase = true) ||
                it.contains("fail", ignoreCase = true) ||
                it.contains("[fallback]", ignoreCase = true)
        } else logs
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Log File Viewer (${filtered.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = if (errorsOnly) "ดูทั้งหมด" else "เฉพาะ Error",
                        onClick = { errorsOnly = !errorsOnly },
                    )
                    TextButton(
                        text = "รีเฟรช",
                        onClick = { logs = DiagnosticsLog.snapshot().reversed() },
                    )
                    TextButton(
                        text = "ล้าง Log",
                        onClick = {
                            DiagnosticsLog.clear()
                            logs = emptyList()
                        },
                    )
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF12161E))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = "ยังไม่มีบันทึก Log ในรอบนี้",
                                color = Color.LightGray,
                                fontSize = 12.sp,
                            )
                        }
                    } else {
                        items(filtered) { line ->
                            val isErr = line.contains("[error]", true) || line.contains("fail", true)
                            Text(
                                text = line,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (isErr) Color(0xFFFF8A80) else Color(0xFFE2E8F0),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                text = "Copy ทั้งหมด",
                onClick = {
                    val report = DiagnosticsLog.buildReport("Livesubx Log Snapshot")
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("livesubx_log", report))
                    Toast.makeText(context, "คัดลอก Log แล้ว", Toast.LENGTH_SHORT).show()
                },
            )
        },
        dismissButton = {
            TextButton(text = "ปิด", onClick = onDismiss)
        },
        containerColor = MiuixTheme.colorScheme.surfaceContainer,
    )
}
