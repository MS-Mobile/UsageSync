package com.msmobile.usagesync.drive

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.tasks.await
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GoogleAuthorization @Inject constructor(@ApplicationContext context: Context) : AccessTokenProvider {
    private val client = Identity.getAuthorizationClient(context)
    private val request = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.appdata")))
        .build()

    override suspend fun token(): String {
        val result = authorize()
        if (result.hasResolution()) throw DriveAuthException()
        return result.accessToken ?: throw DriveAuthException()
    }

    override suspend fun invalidate(token: String) {
        try {
            client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
        } catch (e: ApiException) {
            throw IOException(e)
        }
    }

    /** The consent screen to show, or null when access is already granted. */
    suspend fun consentRequest(): PendingIntent? = authorize().takeIf { it.hasResolution() }?.pendingIntent

    /** Whether the user granted access on the consent screen. */
    fun isGranted(data: Intent?): Boolean = try {
        client.getAuthorizationResultFromIntent(data).accessToken != null
    } catch (_: ApiException) {
        false
    }

    private suspend fun authorize(): AuthorizationResult = try {
        client.authorize(request).await()
    } catch (e: ApiException) {
        throw IOException(e)
    }
}
