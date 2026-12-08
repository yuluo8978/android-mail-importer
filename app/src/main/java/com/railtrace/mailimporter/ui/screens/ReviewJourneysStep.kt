package com.railtrace.mailimporter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.model.ReviewJourney
import com.railtrace.mailimporter.ui.MainUiState
import com.railtrace.mailimporter.ui.MainViewModel
import com.railtrace.mailimporter.ui.ReviewFilter
import com.railtrace.mailimporter.ui.components.DaylightCanvas
import com.railtrace.mailimporter.ui.components.DaylightIcon
import com.railtrace.mailimporter.ui.components.DaylightTag
import com.railtrace.mailimporter.ui.components.GlassButton
import com.railtrace.mailimporter.ui.components.GlassCard
import com.railtrace.mailimporter.ui.components.InfoTile
import com.railtrace.mailimporter.ui.components.PrimaryGradientButton
import com.railtrace.mailimporter.ui.components.RoundCheck
import com.railtrace.mailimporter.ui.components.RoundCheckMark
import com.railtrace.mailimporter.ui.components.TrainNoBadge
import com.railtrace.mailimporter.ui.components.tabular
import com.railtrace.mailimporter.ui.theme.Daylight
import com.railtrace.mailimporter.ui.theme.RailTraceMailImporterTheme

@Composable
internal fun ReviewJourneysStep(
    state: MainUiState,
    visible: List<ReviewJourney>,
    selectedCount: Int,
    viewModel: MainViewModel,
    onEdit: (ReviewJourney) -> Unit,
    onScan: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp),
    ) {
        if (state.journeys.isEmpty()) {
            item("empty") {
                GlassCard {
                    Text("暂无行程", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("扫描邮箱后，可在这里核对识别到的行程。", color = Daylight.Muted, style = MaterialTheme.typography.bodyMedium)
                    GlassButton("返回邮箱扫描", onScan, icon = DaylightIcon.MAIL)
                }
            }
        } else {
            item("passengers") {
                PassengerSelector(state, viewModel::setPassenger, viewModel::setIncludeUnnamed)
            }
            item("toolbar") {
                ReviewToolbar(state.reviewFilter, visible, selectedCount, viewModel)
            }
            if (visible.isEmpty()) {
                item("filtered") {
                    GlassCard {
                        Text("当前筛选条件下暂无行程", Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Daylight.Muted, textAlign = TextAlign.Center)
                    }
                }
            }
            items(visible, key = { it.id }) { item ->
                JourneyCard(
                    item,
                    onToggle = { viewModel.toggleJourney(item.id) },
                    onEdit = { onEdit(item) },
                    onDelete = { viewModel.removeJourney(item.id) },
                )
            }
        }
    }
}

@Composable
internal fun ReviewExportBar(selectedCount: Int, onExport: () -> Unit) {
    GlassCard(
        padding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
        color = Daylight.Glass,
        border = Daylight.Line,
        shape = Daylight.Tile,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                "已选 $selectedCount 条可导出",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.Bold,
                color = Daylight.BlueInk,
            )
            PrimaryGradientButton("前往导出 XML →", onExport, compact = true, enabled = selectedCount > 0)
        }
    }
}

@Composable
private fun PassengerSelector(
    state: MainUiState,
    onPassengerChange: (String) -> Unit,
    onIncludeUnnamed: (Boolean) -> Unit,
) {
    val counts = remember(state.journeys) { state.journeys.groupingBy { it.journey.passengerName.ifBlank { "" } }.eachCount() }
    GlassCard(padding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)) {
        Text("选择乘车人", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        if (counts.keys.any(String::isNotBlank)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                counts.forEach { (name, count) ->
                    if (name.isNotBlank()) {
                        ReviewChip(name, state.selectedPassenger == name, { onPassengerChange(name) }, count)
                    }
                }
            }
        }
        if (counts.containsKey("")) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(Daylight.Field)
                    .toggleable(state.includeUnnamed, role = Role.Checkbox, onValueChange = onIncludeUnnamed),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundCheckMark(state.includeUnnamed)
                Text("同时包含未识别乘车人的行程", color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ReviewToolbar(
    filter: ReviewFilter,
    visible: List<ReviewJourney>,
    selectedCount: Int,
    viewModel: MainViewModel,
) {
    val flagged = visible.count { !it.journey.isValid || it.journey.warnings.isNotEmpty() || it.excludedReason.isNotBlank() }
    GlassCard(padding = PaddingValues(horizontal = 13.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("共 ${visible.size} 条 · 已选 $selectedCount 条", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall.tabular())
            Text("异常/排除 $flagged", color = if (flagged > 0) Daylight.WarningInk else Daylight.SuccessInk, style = MaterialTheme.typography.labelMedium.tabular())
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ReviewFilter.entries.forEach { option ->
                ReviewChip(option.displayName, filter == option, { viewModel.setReviewFilter(option) })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { viewModel.setAllVisible(true) }, enabled = visible.any { it.journey.isValid && !it.selected }) {
                Text("全选")
            }
            TextButton(onClick = { viewModel.setAllVisible(false) }, enabled = selectedCount > 0) {
                Text("取消全选")
            }
        }
    }
}

@Composable
private fun ReviewChip(label: String, selected: Boolean, onClick: () -> Unit, count: Int? = null) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(label)
                if (count != null) DaylightTag(count.toString(), Daylight.BlueInk, Daylight.Tint)
            }
        },
        shape = Daylight.Pill,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.White,
            labelColor = Daylight.Muted,
            selectedContainerColor = Daylight.Tint,
            selectedLabelColor = Daylight.Link,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Daylight.Line,
            selectedBorderColor = Daylight.Sky.copy(alpha = .5f),
        ),
    )
}

@Composable
private fun JourneyCard(item: ReviewJourney, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val journey = item.journey
    val excluded = item.excludedReason.isNotBlank()
    val warning = !journey.isValid || journey.warnings.isNotEmpty()
    GlassCard(
        modifier = Modifier.alpha(if (excluded) .87f else 1f),
        padding = PaddingValues(start = 4.dp, top = 7.dp, end = 12.dp, bottom = 2.dp),
        border = if (warning && !excluded) Daylight.Amber.copy(alpha = .34f) else Daylight.Highlight,
    ) {
        Row(Modifier.fillMaxWidth()) {
            RoundCheck("选择 ${journey.trainNo.ifBlank { "此行程" }}", item.selected, { onToggle() }, enabled = journey.isValid)
            Column(
                Modifier.weight(1f).padding(top = 5.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        journey.travelDate.ifBlank { "日期缺失" },
                        modifier = Modifier.align(Alignment.CenterVertically),
                        color = Daylight.Muted,
                        style = MaterialTheme.typography.labelMedium.tabular(),
                    )
                    TrainNoBadge(journey.trainNo)
                    when {
                        excluded -> DaylightTag("已排除", Daylight.Muted, Daylight.NeutralTint)
                        warning -> DaylightTag("待补全", Daylight.WarningInk, Daylight.WarningTint)
                        else -> DaylightTag("可导出", Daylight.SuccessInk, Daylight.SuccessTint)
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TicketStation(journey.departureTime, journey.departureStation.ifBlank { "出发站缺失" }, Modifier.weight(1f))
                    Text("→", Modifier.padding(horizontal = 8.dp), color = Daylight.Link, style = MaterialTheme.typography.titleLarge)
                    TicketStation(journey.arrivalTime, journey.arrivalStation.ifBlank { "到达站缺失" }, Modifier.weight(1f), end = true)
                }
                val detail = listOfNotNull(
                    journey.seatType.takeIf(String::isNotBlank),
                    journey.carriageNo.takeIf(String::isNotBlank)?.plus("车"),
                    journey.seatNo.takeIf(String::isNotBlank)?.let(::displaySeatNo),
                    journey.ticketPrice?.let { "¥${it.toString().removeSuffix(".0")}" },
                    journey.ticketGate.takeIf(String::isNotBlank)?.let { "检票口 $it" },
                ).joinToString(" · ")
                if (detail.isNotBlank()) {
                    Text(detail, color = Daylight.Muted, style = MaterialTheme.typography.bodySmall.tabular())
                }
                if (excluded) InfoTile(item.excludedReason, Daylight.Muted, Daylight.NeutralTint)
                if (journey.warnings.isNotEmpty()) {
                    val ink = if (journey.isValid) Daylight.WarningInk else Daylight.DangerInk
                    val tint = if (journey.isValid) Daylight.WarningTint else Daylight.DangerTint
                    InfoTile(journey.warnings.joinToString("；"), ink, tint, DaylightIcon.WARNING)
                }
                HorizontalDivider(color = Daylight.NeutralTint)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onEdit) { Text("编辑") }
                    TextButton(onClick = onDelete) { Text("移除", color = Daylight.DangerInk) }
                }
            }
        }
    }
}

@Composable
private fun TicketStation(time: String, station: String, modifier: Modifier, end: Boolean = false) {
    val align = if (end) TextAlign.End else TextAlign.Start
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            time.ifBlank { "--:--" },
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            textAlign = align,
        )
        Text(
            station,
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = align,
        )
    }
}

private val sleeperSeatNumber = Regex("""^(\d{1,3})(上铺|中铺|下铺)$""")

private fun displaySeatNo(seatNo: String): String = sleeperSeatNumber.matchEntire(seatNo)?.let {
    "${it.groupValues[1]}号${it.groupValues[2]}"
} ?: "${seatNo}号"

@Preview
@Composable
private fun JourneyPreview() {
    RailTraceMailImporterTheme {
        DaylightCanvas {
            JourneyCard(
                ReviewJourney(
                    id = "preview",
                    journey = JourneyDraft(
                        travelDate = "2026-07-26", trainNo = "G1", departureStation = "北京南", arrivalStation = "上海虹桥",
                        departureTime = "12:00", arrivalTime = "16:30", seatType = "多功能座", carriageNo = "02", seatNo = "8A",
                    ),
                ),
                onToggle = {},
                onEdit = {},
                onDelete = {},
            )
        }
    }
}
