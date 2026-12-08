package com.railtrace.mailimporter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.ui.theme.Daylight

internal enum class ImportStep(val label: String, val title: String, val subtitle: String, val icon: DaylightIcon) {
    SCAN("邮箱扫描", "铁路邮件导入器", "邮件仅在本机读取和解析", DaylightIcon.MAIL),
    REVIEW("审核行程", "审核行程", "核对乘车人、补全异常字段后导出", DaylightIcon.TICKET),
    EXPORT("导出 XML", "导出 XML", "生成火车旅行足迹小程序兼容备份文件", DaylightIcon.EXPORT),
}

@Composable
internal fun StepHeader(step: ImportStep) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                step.title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Daylight.Ink,
            )
            Text(step.subtitle, color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Row(
            Modifier.background(Daylight.SuccessTint, Daylight.Pill).padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            DaylightGlyph(DaylightIcon.SHIELD, Daylight.SuccessInk, Modifier.size(14.dp))
            Text("本机只读", color = Daylight.SuccessInk, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
internal fun NoticeCard(message: String, error: String, onDismiss: () -> Unit) {
    val text = error.ifBlank { message }
    if (text.isBlank()) return

    val failed = error.isNotBlank()
    val ink = if (failed) Daylight.DangerInk else Daylight.SuccessInk
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp)
            .background(if (failed) Daylight.DangerTint else Daylight.SuccessTint, Daylight.Tile)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 11.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        DaylightGlyph(if (failed) DaylightIcon.WARNING else DaylightIcon.CHECK, ink)
        Text(text, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = onDismiss) { Text("关闭") }
    }
}

@Composable
internal fun FloatingStepBar(
    activeStep: ImportStep,
    validCount: Int,
    selectedCount: Int,
    onStepChange: (ImportStep) -> Unit,
) {
    GlassCard(
        padding = PaddingValues(5.dp),
        color = Daylight.Glass,
        border = Daylight.Line,
        shape = Daylight.Pill,
    ) {
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            ImportStep.entries.forEach { step ->
                val selected = step == activeStep
                val count = when (step) {
                    ImportStep.SCAN -> 0
                    ImportStep.REVIEW -> validCount
                    ImportStep.EXPORT -> if (selected) 0 else selectedCount
                }
                val ink = if (selected) Daylight.Link else Daylight.Muted
                Box(
                    Modifier.weight(1f).heightIn(min = 55.dp).clip(Daylight.Pill)
                        .then(if (selected) Modifier.background(Daylight.Tint) else Modifier)
                        .selectable(selected, role = Role.Tab, onClick = { onStepChange(step) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            DaylightGlyph(step.icon, ink, Modifier.size(18.dp))
                            if (count > 0) {
                                DaylightTag(
                                    if (count > 99) "99+" else count.toString(),
                                    if (step == ImportStep.EXPORT) Daylight.SuccessInk else Daylight.Link,
                                    if (step == ImportStep.EXPORT) Daylight.SuccessTint else Daylight.NeutralTint,
                                )
                            }
                        }
                        Text(
                            step.label,
                            color = ink,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
