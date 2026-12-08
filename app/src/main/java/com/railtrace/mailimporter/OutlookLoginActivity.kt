package com.railtrace.mailimporter

import android.content.ActivityNotFoundException
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.railtrace.mailimporter.mail.MailCredentials
import com.railtrace.mailimporter.mail.MicrosoftOAuth
import com.railtrace.mailimporter.model.MailProvider
import com.railtrace.mailimporter.ui.screens.OutlookLoginScreen
import com.railtrace.mailimporter.ui.theme.RailTraceMailImporterTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import net.openid.appauth.AuthorizationException
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService

class OutlookLoginActivity : ComponentActivity() {
    private var email by mutableStateOf("")
    private var name by mutableStateOf("")
    private var status by mutableStateOf("")
    private var awaitingBrowser by mutableStateOf(false)
    private var connecting by mutableStateOf(false)
    private lateinit var authorizationService: AuthorizationService

    private val browser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (!awaitingBrowser) return@registerForActivityResult
        awaitingBrowser = false

        val data = result.data
        val response = if (result.resultCode == RESULT_OK && data != null) {
            AuthorizationResponse.fromIntent(data)
        } else null
        if (response == null) {
            val error = data?.let(AuthorizationException::fromIntent)
            status = when {
                error?.error == "access_denied" || result.resultCode == RESULT_CANCELED -> "授权已取消，可以重新登录。"
                else -> "未收到有效的微软授权，请重新登录。"
            }
            return@registerForActivityResult
        }

        val selectedEmail = email.trim()
        val selectedName = name.trim()
        connecting = true
        status = "正在完成微软授权…"
        lifecycleScope.launch {
            try {
                val tokens = MicrosoftOAuth.exchange(response, data?.data)
                status = "授权成功，正在测试邮箱连接…"
                val container = (application as RailTraceApplication).container
                container.mailGateway.testConnection(
                    MailCredentials(MailProvider.OUTLOOK, selectedEmail, tokens.accessToken, isAccessToken = true),
                )
                container.accountRepository.save(
                    id = intent.getStringExtra("accountId"),
                    provider = MailProvider.OUTLOOK,
                    displayName = selectedName,
                    email = selectedEmail,
                    authCode = tokens.refreshToken,
                    rememberAuthCode = true,
                )
                setResult(RESULT_OK)
                finish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: MicrosoftOAuth.OAuthException) {
                status = when (e.code) {
                    "not_configured" -> "当前构建未配置 Outlook 登录参数，请按 docs/MAIL_SETUP.md 配置 outlook.properties 后重新编译。"
                    "invalid_client", "unauthorized_client" -> "微软应用配置有误，请检查 Entra 中的 Android 回调地址。"
                    "invalid_grant", "invalid_callback" -> "微软授权无效或已过期，请重新登录。"
                    "missing_refresh_token" -> "微软未返回刷新令牌，请重新授权。"
                    else -> "微软授权失败，请检查网络后重试。"
                }
            } catch (_: Exception) {
                status = "连接失败。请检查网络、登录账号与填写的邮箱地址是否一致，以及 Outlook 的 IMAP 设置。"
            } finally {
                connecting = false
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        authorizationService = AuthorizationService(this)
        email = savedInstanceState?.getString("email") ?: intent.getStringExtra("email").orEmpty()
        name = savedInstanceState?.getString("name") ?: intent.getStringExtra("name").orEmpty()
        awaitingBrowser = savedInstanceState?.getBoolean("awaitingBrowser") ?: false
        status = if (awaitingBrowser) "请在浏览器中完成微软登录。" else ""

        setContent {
            RailTraceMailImporterTheme {
                OutlookLoginScreen(
                    email = email,
                    onEmailChange = { email = it },
                    name = name,
                    onNameChange = { name = it },
                    status = status,
                    awaitingBrowser = awaitingBrowser,
                    connecting = connecting,
                    oauthConfigured = MicrosoftOAuth.isConfigured,
                    onLogin = ::openBrowser,
                    onClose = ::finish,
                )
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("email", email)
        outState.putString("name", name)
        outState.putBoolean("awaitingBrowser", awaitingBrowser)
    }

    override fun onDestroy() {
        authorizationService.dispose()
        super.onDestroy()
    }

    private fun openBrowser() {
        if (!MicrosoftOAuth.isConfigured) {
            status = "当前构建未配置 Outlook 登录参数，请按 docs/MAIL_SETUP.md 配置 outlook.properties 后重新编译。"
            return
        }
        val request = MicrosoftOAuth.authorizationRequest(email.trim())
        awaitingBrowser = true
        status = "请在浏览器中完成微软登录。"
        try {
            browser.launch(authorizationService.getAuthorizationRequestIntent(request))
        } catch (_: ActivityNotFoundException) {
            awaitingBrowser = false
            status = "找不到可用的系统浏览器。"
        }
    }
}
