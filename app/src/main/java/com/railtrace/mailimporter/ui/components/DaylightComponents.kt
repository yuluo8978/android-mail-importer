package com.railtrace.mailimporter.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.ui.theme.Daylight
import com.railtrace.mailimporter.ui.theme.trainLivery

@Composable
internal fun DaylightCanvas(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Daylight.Canvas), content = content)
}

@Composable
internal fun GlassCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(16.dp),
    color: Color = Daylight.Card,
    border: Color = Daylight.Highlight,
    brush: Brush? = null,
    shape: Shape = Daylight.Panel,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .shadow(3.dp, shape, ambientColor = Daylight.Shadow, spotColor = Daylight.Shadow)
            .clip(shape)
            .then(if (brush != null) Modifier.background(brush) else Modifier.background(color))
            .border(1.dp, border, shape)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
internal fun PrimaryGradientButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
) {
    val active = enabled && !loading
    Row(
        modifier
            .defaultMinSize(minHeight = if (compact) 48.dp else 50.dp)
            .clip(Daylight.Pill)
            .then(
                if (active) Modifier.background(Daylight.PrimaryGradient)
                else Modifier.background(Daylight.Tint),
            )
            .clickable(enabled = active, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 14.dp else 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(16.dp), color = Daylight.Link, strokeWidth = 2.dp)
        }
        Text(
            label,
            color = if (active) Color.White else Daylight.Muted,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun GlassButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    icon: DaylightIcon? = null,
) {
    val color = if (danger) Daylight.DangerInk else Daylight.BlueInk
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = Daylight.Pill,
        border = BorderStroke(
            1.dp, if (danger) Daylight.Coral.copy(alpha = 0.24f) else Daylight.Line,
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (danger) Daylight.DangerTint else Daylight.Glass,
            contentColor = color,
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (icon != null) {
            DaylightGlyph(icon, color, Modifier.padding(end = 6.dp).size(17.dp))
        }
        Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun DaylightField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        enabled = enabled,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        trailingIcon = trailingIcon,
        shape = Daylight.Field,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.tabular(),
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Daylight.Tint,
            unfocusedContainerColor = Daylight.Tint,
            disabledContainerColor = Daylight.NeutralTint,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedLabelColor = Daylight.Link,
            unfocusedLabelColor = Daylight.Muted,
        ),
    )
}

@Composable
internal fun DaylightSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Daylight.Green,
                checkedThumbColor = Color.White,
                uncheckedTrackColor = Daylight.NeutralTint,
            ),
        )
    }
}

@Composable
internal fun DaylightTag(
    label: String,
    ink: Color,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = label,
        modifier = modifier.background(tint, Daylight.Pill).padding(horizontal = 8.dp, vertical = 3.dp),
        color = ink,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun InfoTile(
    text: String,
    ink: Color = Daylight.BlueInk,
    tint: Color = Daylight.Tint,
    icon: DaylightIcon? = null,
) {
    Row(
        Modifier.fillMaxWidth().background(tint, Daylight.Field).padding(11.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) DaylightGlyph(icon, ink)
        Text(text, color = ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
internal fun TrainNoBadge(trainNo: String, placeholder: String = "车次缺失") {
    val livery = trainLivery(trainNo)
    Box(
        Modifier
            .widthIn(min = 60.dp)
            .heightIn(min = 22.dp)
            .background(Brush.horizontalGradient(listOf(livery.leading, livery.trailing)), Daylight.Pill)
            .border(1.5.dp, livery.border, Daylight.Pill)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            trainNo.ifBlank { placeholder },
            color = livery.text,
            style = MaterialTheme.typography.labelSmall.tabular(),
            fontWeight = FontWeight.Bold,
        )
    }
}

internal fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
internal fun RoundCheck(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(48.dp)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange)
            .then(Modifier.describe(label)),
        contentAlignment = Alignment.Center,
    ) {
        RoundCheckMark(checked, enabled)
    }
}

@Composable
internal fun RoundCheckMark(checked: Boolean, enabled: Boolean = true) {
    val ink = if (enabled) Daylight.Link else Daylight.Tertiary
    Canvas(Modifier.size(19.dp)) {
        if (checked) {
            drawCircle(ink)
            drawLine(Color.White, center + Offset(-size.width * .21f, 0f),
                center + Offset(-size.width * .05f, size.height * .16f), 1.5.dp.toPx(), StrokeCap.Round)
            drawLine(Color.White, center + Offset(-size.width * .05f, size.height * .16f),
                center + Offset(size.width * .24f, -size.height * .16f), 1.5.dp.toPx(), StrokeCap.Round)
        } else {
            val stroke = 1.5.dp.toPx()
            drawCircle(ink.copy(alpha = .55f), radius = size.minDimension / 2 - stroke / 2,
                style = Stroke(stroke))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DaylightSheet(
    onDismiss: () -> Unit,
    title: @Composable () -> Unit,
    actions: @Composable () -> Unit,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val canDismiss by rememberUpdatedState(dismissEnabled)
    val confirm = remember { { value: SheetValue -> value != SheetValue.Hidden || canDismiss } }
    ModalBottomSheet(
        onDismissRequest = { if (canDismiss) onDismiss() },
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = confirm,
        ),
        containerColor = Daylight.Glass,
        contentColor = Daylight.Ink,
        shape = Daylight.Panel,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            title()
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content,
            )
            actions()
        }
    }
}
