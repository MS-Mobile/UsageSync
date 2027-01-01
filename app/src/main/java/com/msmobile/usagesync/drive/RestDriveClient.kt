package com.msmobile.usagesync.drive

import com.msmobile.usagesync.util.Logger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class RestDriveClient(
    private val http: OkHttpClient,
    private val tokens: AccessTokenProvider,
    private val baseUrl: HttpUrl,
    private val dispatcher: CoroutineDispatcher,
    private val logger: Logger,
) : DriveClient {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun list(): List<DriveFile> {
        val files = mutableListOf<DriveFile>()
        var pageToken: String? = null
        do {
            val url = url("drive/v3/files") {
                addQueryParameter("spaces", "appDataFolder")
                addQueryParameter("pageSize", "1000")
                addQueryParameter("fields", "nextPageToken,files(id,name,md5Checksum,modifiedTime)")
                pageToken?.let { addQueryParameter("pageToken", it) }
            }
            val page = try {
                json.decodeFromString<Page>(execute(Request.Builder().url(url)))
            } catch (e: SerializationException) {
                throw IOException(e)
            }
            files += page.files
            pageToken = page.nextPageToken
        } while (pageToken != null)
        return files
    }

    override suspend fun download(id: String): String =
        execute(Request.Builder().url(url("drive/v3/files/$id") { addQueryParameter("alt", "media") }))

    override suspend fun create(name: String, content: String) {
        val metadata = json.encodeToString(Metadata(name, listOf("appDataFolder")))
        val body = MultipartBody.Builder()
            .setType("multipart/related".toMediaType())
            .addPart(metadata.toRequestBody(JSON))
            .addPart(content.toRequestBody(JSON))
            .build()
        val url = url("upload/drive/v3/files") { addQueryParameter("uploadType", "multipart") }
        execute(Request.Builder().url(url).post(body))
    }

    override suspend fun update(id: String, content: String) {
        val url = url("upload/drive/v3/files/$id") { addQueryParameter("uploadType", "media") }
        execute(Request.Builder().url(url).patch(content.toRequestBody(JSON)))
    }

    override suspend fun delete(id: String) {
        execute(Request.Builder().url(url("drive/v3/files/$id") {}).delete())
    }

    private fun url(path: String, configure: HttpUrl.Builder.() -> Unit): HttpUrl =
        baseUrl.newBuilder().addPathSegments(path).apply(configure).build()

    private suspend fun execute(request: Request.Builder): String {
        val token = tokens.token()
        val first = send(request, token)
        if (first.code != 401) return first.bodyOrThrow()

        tokens.invalidate(token)
        return send(request, tokens.token()).bodyOrThrow()
    }

    private suspend fun send(request: Request.Builder, token: String): Reply = withContext(dispatcher) {
        val call = http.newCall(request.header("Authorization", "Bearer $token").build())
        val start = System.nanoTime()
        try {
            call.execute().use { Reply(it.code, it.body.string()) }
        } finally {
            val millis = (System.nanoTime() - start) / 1_000_000
            // The path stops before the file id.
            val path = call.request().url.encodedPath.substringBefore("/files") + "/files"
            if (millis > SLOW_MILLIS) logger.log("${call.request().method} $path took $millis ms", null)
        }
    }

    private class Reply(val code: Int, private val body: String) {
        fun bodyOrThrow(): String = when {
            code in 200..299 -> body
            code == 401 -> throw DriveAuthException()
            code == 403 && "storageQuotaExceeded" in body -> throw DriveFullException()
            else -> throw IOException("Drive returned HTTP $code")
        }
    }

    @Serializable
    private data class Page(val nextPageToken: String? = null, val files: List<DriveFile> = emptyList())

    @Serializable
    private data class Metadata(val name: String, val parents: List<String>)

    private companion object {
        const val SLOW_MILLIS = 3_000
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
