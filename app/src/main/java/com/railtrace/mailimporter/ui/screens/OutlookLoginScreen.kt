package com.railtrace.mailimporter.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.railtrace.mailimporter.ui.components.DaylightCanvas
import com.railtrace.mailimporter.ui.components.DaylightField
import com.railtrace.mailimporter.ui.components.DaylightGlyph
import com.railtrace.mailimporter.ui.components.DaylightIcon
import com.railtrace.mailimporter.ui.components.GlassButton
import com.railtrace.mailimporter.ui.components.GlassCard
import com.railtrace.mailimporter.ui.components.InfoTile
import com.railtrace.mailimporter.ui.components.MicrosoftMark
import com.railtrace.mailimporter.ui.components.PrimaryGradientButton
import com.railtrace.mailimporter.ui.components.describe
import com.railtrace.mailimporter.ui.theme.Daylight

@Composable
internal fun OutlookLoginScreen(
    email: String,
    onEmailChange: (String) -> Unit,
    name: String,
    onNameChange: (String) -> Unit,
    status: String,
    awaitingBrowser: Boolean,
    connecting: Boolean,
    oauthConfigured: Boolean = true,
    onLogin: () -> Unit,
    onClose: () -> Unit,
) {
    val busy = awaitingBrowser || connecting
    DaylightCanvas {
        Column(
            Modifier.align(Alignment.TopCenter).safeDrawingPadding().widthIn(max = 560.dp)
                .fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.describe("返回")) {
                    Box(
                        Modifier.size(36.dp).background(Daylight.Glass, Daylight.Pill),
                        contentAlignment = Alignment.Center,
                    ) {
                        DaylightGlyph(DaylightIcon.BACK, Daylight.Link, Modifier.size(21.dp))
                    }
                }
                Text(
                    "连接 Outlook",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.size(48.dp))
            }
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MicrosoftMark(42)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Microsoft OAuth 授权", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("在系统浏览器登录，仅申请只读 IMAP 权限。", color = Daylight.Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                DaylightField(
                    "完整 Outlook 邮箱地址", email, onEmailChange, Modifier.fillMaxWidth(),
                    placeholder = "name@outlook.com", enabled = !busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                DaylightField("账号备注（可选）", name, onNameChange, Modifier.fillMaxWidth(), enabled = !busy)
                InfoTile("刷新令牌加密保存在本机，用于后续扫描。", icon = DaylightIcon.SHIELD)
                if (!oauthConfigured) {
                    InfoTile(
                        "当前源码构建未配置 outlook.properties，无法发起 Microsoft OAuth 登录。请参考 docs/MAIL_SETUP.md 自行配置后编译。",
                        Daylight.WarningInk,
                        Daylight.WarningTint,
                        DaylightIcon.WARNING,
                    )
                }
                if (status.isNotBlank()) {
                    if (busy) InfoTile(status) else InfoTile(status, Daylight.DangerInk, Daylight.DangerTint, DaylightIcon.WARNING)
                }
                PrimaryGradientButton(
                    when {
                        awaitingBrowser -> "等待浏览器授权…"
                        connecting -> "正在连接…"
                        else -> "在浏览器中登录 Microsoft"
                    },
                    onLogin,
                    Modifier.fillMaxWidth(),
                    enabled = oauthConfigured && email.isNotBlank(),
                    loading = busy,
                )
                GlassButton("关闭", onClose, Modifier.fillMaxWidth())
            }
        }
    }
}
