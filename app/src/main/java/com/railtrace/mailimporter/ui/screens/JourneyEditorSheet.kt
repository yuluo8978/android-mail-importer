package com.railtrace.mailimporter.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.model.JourneyDraft
import com.railtrace.mailimporter.ui.components.DaylightField
import com.railtrace.mailimporter.ui.components.DaylightSheet
import com.railtrace.mailimporter.ui.components.GlassButton
import com.railtrace.mailimporter.ui.components.PrimaryGradientButton
import com.railtrace.mailimporter.ui.components.TrainNoBadge
import com.railtrace.mailimporter.ui.theme.Daylight

@Composable
internal fun JourneyEditorSheet(journey: JourneyDraft, onDismiss: () -> Unit, onSave: (JourneyDraft) -> Unit) {
    var value by remember(journey) { mutableStateOf(journey) }
    var priceText by remember(journey) { mutableStateOf(journey.ticketPrice?.toString().orEmpty()) }
    val price = priceText.toDoubleOrNull()?.takeIf { it.isFinite() }
    DaylightSheet(
        onDismiss = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("编辑行程", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TrainNoBadge(value.trainNo, placeholder = "待填")
            }
        },
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("取消", onDismiss, Modifier.weight(1f))
                PrimaryGradientButton(
                    "保存",
                    onClick = {
                        onSave(
                            value.copy(
                                ticketPrice = price,
                                departureStation = value.departureStation.trim().removeSuffix("站"),
                                arrivalStation = value.arrivalStation.trim().removeSuffix("站"),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1.6f),
                    enabled = priceText.isBlank() || price != null,
                )
            }
        },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DaylightField("乘车人", value.passengerName, { value = value.copy(passengerName = it) }, Modifier.weight(1f))
            DaylightField(
                "票价（元）", priceText, { priceText = it }, Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DaylightField("乘车日期", value.travelDate, { value = value.copy(travelDate = it) }, Modifier.weight(1f), placeholder = "YYYY-MM-DD")
            DaylightField("车次", value.trainNo, { value = value.copy(trainNo = it.uppercase()) }, Modifier.weight(1f))
        }
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DaylightField("出发站", value.departureStation, { value = value.copy(departureStation = it) }, Modifier.weight(1f))
            Text("→", color = Daylight.Link)
            DaylightField("到达站", value.arrivalStation, { value = value.copy(arrivalStation = it) }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DaylightField("出发时间", value.departureTime, { value = value.copy(departureTime = it) }, Modifier.weight(1f), placeholder = "HH:MM")
            DaylightField("到达时间", value.arrivalTime, { value = value.copy(arrivalTime = it) }, Modifier.weight(1f), placeholder = "HH:MM")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DaylightField("席别", value.seatType, { value = value.copy(seatType = it) }, Modifier.weight(1f))
            DaylightField("车厢", value.carriageNo, { value = value.copy(carriageNo = it) }, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DaylightField("座位", value.seatNo, { value = value.copy(seatNo = it) }, Modifier.weight(1f))
            DaylightField("检票口", value.ticketGate, { value = value.copy(ticketGate = it) }, Modifier.weight(1f))
        }
    }
}
