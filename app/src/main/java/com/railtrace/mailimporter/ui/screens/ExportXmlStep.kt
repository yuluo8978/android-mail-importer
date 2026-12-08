package com.railtrace.mailimporter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.export.XmlExportPart
import com.railtrace.mailimporter.ui.MainUiState
import com.railtrace.mailimporter.ui.components.DaylightGlyph
import com.railtrace.mailimporter.ui.components.DaylightIcon
import com.railtrace.mailimporter.ui.components.DaylightTag
import com.railtrace.mailimporter.ui.components.GlassButton
import com.railtrace.mailimporter.ui.components.GlassCard
import com.railtrace.mailimporter.ui.components.InfoTile
import com.railtrace.mailimporter.ui.components.PrimaryGradientButton
import com.railtrace.mailimporter.ui.components.tabular
import com.railtrace.mailimporter.ui.theme.Daylight

@Composable
internal fun ExportXmlStep(
    state: MainUiState,
    selectedCount: Int,
    onPrepare: () -> Unit,
    onSave: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        item("summary") {
            GlassCard(border = Daylight.Line) {
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        "待导出乘车人 · ${state.selectedPassenger.ifBlank { "未识别" }}",
                        color = Daylight.Muted,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    DaylightTag("railTraceBackup v1", Daylight.BlueInk, Daylight.Tint)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        selectedCount.toString(),
                        style = MaterialTheme.typography.headlineMedium.tabular(),
                        color = Daylight.Link,
                        fontWeight = FontWeight.Bold,
                    )
                    Text("条有效行程", color = Daylight.Muted, style = MaterialTheme.typography.bodyMedium)
                }
                InfoTile(
                    "XML 文件未加密，不包含邮箱授权码和邮件原文。单卷最多 1000 条、5 MB，请妥善保管。",
                    Daylight.WarningInk,
                    Daylight.WarningTint,
                    DaylightIcon.WARNING,
                )
                if (selectedCount == 0) {
                    Text("请先在「审核行程」中选中要导出的行程。", color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
                }
                PrimaryGradientButton("生成 XML", onPrepare, Modifier.fillMaxWidth(), enabled = selectedCount > 0)
            }
        }
        if (state.exportParts.isNotEmpty()) {
            item("result") { ExportResult(state.exportParts, onSave, onCopy, onShare) }
        }
        item("guide") { ImportGuide() }
    }
}

@Composable
private fun ExportResult(parts: List<XmlExportPart>, onSave: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit) {
    GlassCard {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DaylightGlyph(DaylightIcon.CHECK, Daylight.SuccessInk)
            Text("XML 已就绪", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = Daylight.SuccessInk)
            Text("${parts.sumOf { it.journeyCount }} 条行程 · ${parts.size} 个文件", style = MaterialTheme.typography.labelMedium.tabular(), color = Daylight.Muted)
        }
        Column(
            Modifier.fillMaxWidth().background(Daylight.Tint, Daylight.Field).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            parts.forEach { part ->
                Text(part.fileName, style = MaterialTheme.typography.bodySmall.tabular(), fontFamily = FontFamily.Monospace)
            }
        }
        PrimaryGradientButton("分享 XML", onShare, Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton("保存到本地", onSave, Modifier.weight(1f))
            if (parts.size == 1) GlassButton("复制 XML 文本", onCopy, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ImportGuide() {
    GlassCard {
        Text("导入到「火车旅行足迹」微信小程序", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        listOf(
            "点击「分享 XML」，把文件发送给微信「文件传输助手」或自己。",
            "打开「火车旅行足迹」小程序，进入底部的「导入」或「我的」。",
            "点击「恢复备份（XML）」，选择刚刚发送的文件。",
        ).forEachIndexed { index, line ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DaylightTag((index + 1).toString(), Daylight.BlueInk, Daylight.Tint)
                Text(line, color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
