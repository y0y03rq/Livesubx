package com.livetranslate.app.ui.subtitle
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.livetranslate.app.R
import com.livetranslate.app.ui.components.SectionCard
import com.livetranslate.app.ui.theme.Booth
import com.livetranslate.app.util.ExportContent
import com.livetranslate.app.util.ExportFormat
import com.livetranslate.app.util.SrtExporter
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.DateFormat
import java.util.Date
/**
 * First-page card for saving the finished session: pick what to keep
 * (original / translation / both) and the format, then save or copy.
 */
@Composable
fun ExportPanel(
    fromCache: Boolean,
    cacheInfo: SrtExporter.CacheInfo?,
    message: String?,
    onExport: (ExportContent, ExportFormat, Boolean) -> Unit,
) {
    var content by rememberSaveable { mutableStateOf(ExportContent.BOTH) }
    var format by rememberSaveable { mutableStateOf(ExportFormat.SRT) }
    SectionCard {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.export_panel_title),
                fontWeight = FontWeight.SemiBold,
            )
            val sourceLabel = if (fromCache && cacheInfo != null) {
                val whenText = DateFormat
                    .getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(Date(cacheInfo.savedAtMs))
                stringResource(R.string.export_panel_from_cache, cacheInfo.count, whenText)
            } else {
                stringResource(R.string.export_panel_from_session)
            }
            Text(
                text = sourceLabel,
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            Text(
                text = stringResource(R.string.export_panel_content),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionChip(
                    label = stringResource(R.string.export_content_source),
                    selected = content == ExportContent.SOURCE,
                    modifier = Modifier.weight(1f),
                ) { content = ExportContent.SOURCE }
                OptionChip(
                    label = stringResource(R.string.export_content_translation),
                    selected = content == ExportContent.TRANSLATION,
                    modifier = Modifier.weight(1f),
                ) { content = ExportContent.TRANSLATION }
                OptionChip(
                    label = stringResource(R.string.export_content_both),
                    selected = content == ExportContent.BOTH,
                    modifier = Modifier.weight(1f),
                ) { content = ExportContent.BOTH }
            }
            Text(
                text = stringResource(R.string.export_panel_format),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OptionChip(
                    label = "SRT",
                    selected = format == ExportFormat.SRT,
                    modifier = Modifier.weight(1f),
                ) { format = ExportFormat.SRT }
                OptionChip(
                    label = "TXT",
                    selected = format == ExportFormat.TXT,
                    modifier = Modifier.weight(1f),
                ) { format = ExportFormat.TXT }
                OptionChip(
                    label = "Markdown",
                    selected = format == ExportFormat.MD,
                    modifier = Modifier.weight(1f),
                ) { format = ExportFormat.MD }
            }
            if (format == ExportFormat.SRT) {
                Text(
                    text = stringResource(R.string.export_panel_srt_note),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onExport(content, format, false) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    Text(
                        text = stringResource(R.string.export_panel_save),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Button(
                    onClick = { onExport(content, format, true) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(),
                ) {
                    Text(
                        text = stringResource(R.string.export_panel_copy),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            if (!message.isNullOrBlank()) {
                Text(
                    text = message,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}
@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) Booth.Accent.copy(alpha = 0.14f) else MiuixTheme.colorScheme.secondaryContainer,
            )
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) Booth.Accent else Color.Transparent,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) Booth.Accent else MiuixTheme.colorScheme.onSurface,
        )
    }
}
