package com.railtrace.mailimporter.mail

import android.net.Uri
import com.railtrace.mailimporter.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Microsoft authorization code flow for the Android public client. */
object MicrosoftOAuth {
    val CLIENT_ID: String = BuildConfig.OUTLOOK_CLIENT_ID
    private const val BASE = "https://login.microsoftonline.com/common/oauth2/v2.0/"
    private const val SCOPE = "https://outlook.office.com/IMAP.AccessAsUser.All offline_access"

    val isConfigured: Boolean
        get() = CLIENT_ID.isNotBlank() && BuildConfig.OUTLOOK_REDIRECT_PATH.isNotBlank()

    private val redirectUri: Uri = Uri.Builder()
        .scheme("msauth")
        .authority(BuildConfig.APPLICATION_ID)
        .path(BuildConfig.OUTLOOK_REDIRECT_PATH)
        .build()
    private val serviceConfiguration = AuthorizationServiceConfiguration(
        Uri.parse(BASE + "authorize"),
        Uri.parse(BASE + "token"),
    )

    data class Tokens(val accessToken: String, val refreshToken: String)
    class OAuthException(val code: String) : Exception("Microsoft 授权失败：$code")

    fun authorizationRequest(email: String): AuthorizationRequest {
        require(isConfigured) { "Microsoft OAuth client is not configured" }
        return AuthorizationRequest.Builder(serviceConfiguration, CLIENT_ID, ResponseTypeValues.CODE, redirectUri)
            .setScope(SCOPE)
            .setLoginHint(email)
            .build()
            .also { check(it.codeVerifierChallengeMethod == "S256") }
    }

    suspend fun exchange(response: AuthorizationResponse, callback: Uri?): Tokens {
        if (!isConfigured) throw OAuthException("not_configured")
        val request = response.request
        val code = response.authorizationCode
        val verifier = request.codeVerifier
        if (callback == null ||
            callback.scheme != redirectUri.scheme ||
            callback.authority != redirectUri.authority ||
            callback.path != redirectUri.path ||
            request.redirectUri != redirectUri ||
            request.state.isNullOrBlank() || request.state != response.state ||
            request.codeVerifierChallengeMethod != "S256" ||
            code.isNullOrBlank() || verifier.isNullOrBlank()
        ) {
            throw OAuthException("invalid_callback")
        }
        return requestTokens(
            mapOf(
                "client_id" to CLIENT_ID,
                "grant_type" to "authorization_code",
                "code" to code,
                "code_verifier" to verifier,
                "redirect_uri" to redirectUri.toString(),
                "scope" to SCOPE,
            ),
        )
    }

    suspend fun refresh(refreshToken: String): Tokens {
        if (!isConfigured) throw OAuthException("not_configured")
        return requestTokens(
            mapOf(
                "client_id" to CLIENT_ID,
                "grant_type" to "refresh_token",
                "refresh_token" to refreshToken,
                "scope" to SCOPE,
            ),
            previousRefreshToken = refreshToken,
        )
    }

    private suspend fun requestTokens(
        fields: Map<String, String>,
        previousRefreshToken: String? = null,
    ): Tokens = withContext(Dispatchers.IO) {
        val body = fields.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }.toByteArray(Charsets.UTF_8)
        val connection = URL(BASE + "token").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = false
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(response) }.getOrElse { throw OAuthException("HTTP_$status") }
            if (status !in 200..299) throw OAuthException(json.optString("error", "HTTP_$status"))
            val accessToken = json.optString("access_token").takeIf { it.isNotBlank() }
                ?: throw OAuthException("missing_access_token")
            val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
                ?: previousRefreshToken ?: throw OAuthException("missing_refresh_token")
            Tokens(accessToken, refreshToken)
        } finally { connection.disconnect() }
    }
}
