package com.msmobile.usagesync.drive

import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Signs in through the browser, as Google requires for desktop apps, and keeps the access token fresh. */
class DesktopAuthorization(
    private val http: OkHttpClient,
    private val client: OAuthClient,
    private val vault: TokenVault,
    private val dateTimeProvider: DateTimeProvider,
    private val dispatcher: CoroutineDispatcher,
    private val openBrowser: (String) -> Unit,
) : AccessTokenProvider, DriveSignIn {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var current: AccessToken? = null

    override suspend fun token(): String {
        current?.takeIf { it.expiresAt > now() }?.let { return it.value }
        val refreshToken = withContext(dispatcher) { vault.read() } ?: throw DriveAuthException()
        return try {
            request("grant_type" to "refresh_token", "refresh_token" to refreshToken).accessToken
        } catch (e: DriveAuthException) {
            withContext(dispatcher) { vault.clear() }
            throw e
        }
    }

    override suspend fun invalidate(token: String) {
        if (current?.value == token) current = null
    }

    /** The whole sign-in happens in the browser, so there is never a consent screen left to show. */
    override suspend fun connect(): Consent? {
        if (client.id.isEmpty()) throw IOException("This build has no OAuth client")
        val verifier = randomText()
        val state = randomText()
        LoopbackReceiver().use { receiver ->
            openBrowser(consentUrl(receiver.redirectUri, verifier, state))
            val code = runInterruptible(dispatcher) { receiver.awaitCode(state) } ?: throw IOException("The user refused")
            val reply = try {
                request(
                    "grant_type" to "authorization_code",
                    "code" to code,
                    "code_verifier" to verifier,
                    "redirect_uri" to receiver.redirectUri,
                )
            } catch (e: DriveAuthException) {
                throw IOException("Google didn't accept the code", e)
            }
            val refreshToken = reply.refreshToken ?: throw IOException("Google sent no refresh token")
            withContext(dispatcher) { vault.write(refreshToken) }
        }
        return null
    }

    private fun consentUrl(redirectUri: String, verifier: String, state: String): String = client.authUrl.newBuilder()
        .addQueryParameter("client_id", client.id)
        .addQueryParameter("redirect_uri", redirectUri)
        .addQueryParameter("response_type", "code")
        .addQueryParameter("scope", "https://www.googleapis.com/auth/drive.appdata")
        .addQueryParameter("code_challenge", encode(MessageDigest.getInstance("SHA-256").digest(verifier.encodeToByteArray())))
        .addQueryParameter("code_challenge_method", "S256")
        .addQueryParameter("state", state)
        // Without it, Google may leave out the refresh token when access was granted before.
        .addQueryParameter("prompt", "consent")
        .build()
        .toString()

    private suspend fun request(vararg fields: Pair<String, String>): Reply = withContext(dispatcher) {
        val form = FormBody.Builder().add("client_id", client.id).add("client_secret", client.secret)
        fields.forEach { (name, value) -> form.add(name, value) }
        val request = Request.Builder().url(client.tokenUrl).post(form.build()).build()
        http.newCall(request).execute().use { response ->
            val body = response.body.string()
            // The user removed access, or the token or code expired.
            if (response.code == 400 && "invalid_grant" in body) throw DriveAuthException()
            if (!response.isSuccessful) throw IOException("Google returned HTTP ${response.code}")
            try {
                json.decodeFromString<Reply>(body)
            } catch (e: SerializationException) {
                throw IOException(e)
            }
        }
    }.also { current = AccessToken(it.accessToken, now() + (it.expiresIn - EXPIRY_MARGIN_S) * 1000) }

    private fun randomText(): String = encode(ByteArray(32).also(SecureRandom()::nextBytes))

    private fun encode(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun now(): Long = dateTimeProvider.nowDate().time

    private class AccessToken(val value: String, val expiresAt: Long)

    @Serializable
    private data class Reply(
        @SerialName("access_token") val accessToken: String,
        @SerialName("expires_in") val expiresIn: Long,
        @SerialName("refresh_token") val refreshToken: String? = null,
    )

    private companion object {
        const val EXPIRY_MARGIN_S = 60
    }
}
