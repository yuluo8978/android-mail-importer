package com.railtrace.mailimporter

import android.net.Uri
import android.util.Base64
import com.railtrace.mailimporter.mail.MicrosoftOAuth
import kotlinx.coroutines.runBlocking
import net.openid.appauth.AuthorizationResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.security.MessageDigest

class MicrosoftOAuthTest {
    @Test
    fun authorizationRequestUsesUniqueStateAndS256() {
        assumeTrue(MicrosoftOAuth.isConfigured)
        val request = MicrosoftOAuth.authorizationRequest("test@example.com")
        val nextRequest = MicrosoftOAuth.authorizationRequest("test@example.com")
        val uri = request.toUri()
        val challenge = MessageDigest.getInstance("SHA-256").digest(request.codeVerifier!!.toByteArray())
        val redirectUri = Uri.parse(uri.getQueryParameter("redirect_uri"))

        assertEquals("login.microsoftonline.com", uri.host)
        assertEquals(BuildConfig.OUTLOOK_CLIENT_ID, uri.getQueryParameter("client_id"))
        assertEquals("code", uri.getQueryParameter("response_type"))
        assertEquals("S256", uri.getQueryParameter("code_challenge_method"))
        assertEquals("msauth", redirectUri.scheme)
        assertEquals(BuildConfig.APPLICATION_ID, redirectUri.authority)
        assertEquals(BuildConfig.OUTLOOK_REDIRECT_PATH, redirectUri.path)
        assertEquals(
            Base64.encodeToString(challenge, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
            uri.getQueryParameter("code_challenge"),
        )
        assertNotEquals(request.codeVerifier, nextRequest.codeVerifier)
        assertNotEquals(request.state, nextRequest.state)
    }

    @Test
    fun rejectsCallbackWithIncorrectState() {
        assumeTrue(MicrosoftOAuth.isConfigured)
        val request = MicrosoftOAuth.authorizationRequest("test@example.com")
        val response = AuthorizationResponse.Builder(request)
            .setState("incorrect-state")
            .setAuthorizationCode("unused-code")
            .build()

        val error = assertThrows(MicrosoftOAuth.OAuthException::class.java) {
            runBlocking { MicrosoftOAuth.exchange(response, request.redirectUri) }
        }
        assertEquals("invalid_callback", error.code)
    }

    @Test
    fun rejectsCallbackWithIncorrectPath() {
        assumeTrue(MicrosoftOAuth.isConfigured)
        val request = MicrosoftOAuth.authorizationRequest("test@example.com")
        val response = AuthorizationResponse.Builder(request)
            .setState(request.state)
            .setAuthorizationCode("unused-code")
            .build()
        val unexpectedUri = request.redirectUri.buildUpon().path("/unexpected").build()

        val error = assertThrows(MicrosoftOAuth.OAuthException::class.java) {
            runBlocking { MicrosoftOAuth.exchange(response, unexpectedUri) }
        }
        assertEquals("invalid_callback", error.code)
    }
}
