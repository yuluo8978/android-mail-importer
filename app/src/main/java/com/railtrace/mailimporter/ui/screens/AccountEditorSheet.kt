package com.railtrace.mailimporter.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.model.MailProvider
import com.railtrace.mailimporter.storage.MailAccount
import com.railtrace.mailimporter.ui.components.DaylightField
import com.railtrace.mailimporter.ui.components.DaylightGlyph
import com.railtrace.mailimporter.ui.components.DaylightIcon
import com.railtrace.mailimporter.ui.components.DaylightSheet
import com.railtrace.mailimporter.ui.components.DaylightSwitch
import com.railtrace.mailimporter.ui.components.GlassButton
import com.railtrace.mailimporter.ui.components.InfoTile
import com.railtrace.mailimporter.ui.components.PrimaryGradientButton
import com.railtrace.mailimporter.ui.components.describe
import com.railtrace.mailimporter.ui.theme.Daylight

@Composable
internal fun AccountEditorSheet(
    account: MailAccount?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (MailProvider, String, String, String, Boolean, (String) -> Unit) -> Unit,
) {
    var provider by remember(account) { mutableStateOf(account?.provider ?: MailProvider.QQ) }
    var name by remember(account) { mutableStateOf(account?.displayName.orEmpty()) }
    var email by remember(account) { mutableStateOf(account?.email.orEmpty()) }
    var authCode by remember(account) { mutableStateOf(account?.savedAuthCode.orEmpty()) }
    var rememberCode by remember(account) { mutableStateOf(account?.rememberAuthCode ?: true) }
    var codeVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val gmail = provider == MailProvider.GMAIL
    DaylightSheet(
        onDismiss = onDismiss,
        dismissEnabled = !saving,
        title = {
            Text(
                if (account == null) "添加邮箱" else "编辑邮箱",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        },
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!saving) GlassButton("取消", onDismiss, Modifier.weight(1f))
                PrimaryGradientButton(
                    if (saving) "连接中…" else "测试并保存",
                    onClick = {
                        focusManager.clearFocus()
                        error = ""
                        codeVisible = false
                        onSave(provider, name, email, authCode, rememberCode) { error = it }
                    },
                    modifier = Modifier.weight(if (saving) 1f else 1.6f),
                    enabled = email.isNotBlank() && authCode.isNotBlank(),
                    loading = saving,
                )
            }
        },
    ) {
        if (error.isNotBlank()) InfoTile(error, Daylight.DangerInk, Daylight.DangerTint, DaylightIcon.WARNING)
        Column(
            Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            MailProvider.entries.filter { it != MailProvider.OUTLOOK }.chunked(2).forEach { providers ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    providers.forEach { option ->
                        val selected = provider == option
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = Daylight.Field,
                            color = if (selected) Daylight.Tint else Daylight.Glass,
                            border = BorderStroke(1.dp, if (selected) Daylight.Sky.copy(alpha = .5f) else Daylight.Line),
                        ) {
                            Text(
                                option.displayName,
                                Modifier.selectable(selected, enabled = !saving, role = Role.RadioButton) { provider = option }
                                    .padding(horizontal = 8.dp, vertical = 15.dp),
                                textAlign = TextAlign.Center,
                                color = if (selected) Daylight.Link else Daylight.Muted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
        DaylightField("账号备注（可选）", name, { name = it }, Modifier.fillMaxWidth(), enabled = !saving)
        DaylightField(
            "邮箱地址", email, { email = it }, Modifier.fillMaxWidth(),
            enabled = !saving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        DaylightField(
            if (gmail) "Google 应用专用密码" else "客户端授权码",
            authCode,
            { authCode = it },
            Modifier.fillMaxWidth(),
            enabled = !saving,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (codeVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(
                    onClick = { codeVisible = !codeVisible },
                    enabled = !saving,
                    modifier = Modifier.describe(if (codeVisible) "隐藏授权码" else "显示授权码"),
                ) {
                    DaylightGlyph(if (codeVisible) DaylightIcon.EYE_OFF else DaylightIcon.EYE, Daylight.Link, Modifier.size(21.dp))
                }
            },
        )
        DaylightSwitch("使用 Android Keystore 加密保存", rememberCode, { rememberCode = it }, enabled = !saving)
        InfoTile(
            if (gmail) "请开启 Google 两步验证并生成应用专用密码，部分账号无法使用此方式。"
            else "请在邮箱设置中开启 IMAP 服务，并填写邮箱服务商生成的客户端授权码。",
        )
    }
}
