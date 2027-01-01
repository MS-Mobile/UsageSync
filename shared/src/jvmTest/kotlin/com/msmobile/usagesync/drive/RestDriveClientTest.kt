package com.msmobile.usagesync.drive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class RestDriveClientTest {
    private val server = MockWebServer()
    private val tokens = FakeTokens()
    private lateinit var client: RestDriveClient

    @Before
    fun setUp() {
        server.start()
        client = RestDriveClient(OkHttpClient(), tokens, server.url("/"), Dispatchers.Unconfined) { _, _ -> }
    }

    @After
    fun tearDown() = server.close()

    @Test
    fun `list follows pages and asks for the app folder`() = runBlocking {
        respond(200, """{"nextPageToken":"p2","files":[{"id":"1","name":"a","md5Checksum":"x","modifiedTime":"2026-01-01T00:00:00Z"}]}""")
        respond(200, """{"files":[{"id":"2","name":"b","modifiedTime":"2026-01-02T00:00:00Z"}]}""")

        assertEquals(listOf("1", "2"), client.list().map { it.id })
        val first = server.takeRequest()
        assertEquals("appDataFolder", first.url.queryParameter("spaces"))
        assertEquals("Bearer token-1", first.headers["Authorization"])
        assertEquals("p2", server.takeRequest().url.queryParameter("pageToken"))
    }

    @Test
    fun `create puts the file in the app folder`() = runBlocking {
        respond(200, "{}")
        client.create("a.json", "{\"x\":1}")
        val body = server.takeRequest().body!!.utf8()
        assertTrue(body.contains("\"parents\":[\"appDataFolder\"]"))
        assertTrue(body.contains("{\"x\":1}"))
    }

    @Test
    fun `expired token is replaced once`() = runBlocking {
        respond(401, "")
        respond(200, "content")
        assertEquals("content", client.download("1"))
        assertEquals(listOf("token-1"), tokens.invalidated)
    }

    @Test
    fun `repeated 401 means sign-in is needed`() {
        respond(401, "")
        respond(401, "")
        assertThrows(DriveAuthException::class.java) { runBlocking { client.download("1") } }
    }

    @Test
    fun `full storage and server errors are told apart`() {
        respond(403, """{"error":{"errors":[{"reason":"storageQuotaExceeded"}]}}""")
        respond(503, "")
        assertThrows(DriveFullException::class.java) { runBlocking { client.update("1", "x") } }
        assertThrows(IOException::class.java) { runBlocking { client.update("1", "x") } }
    }

    private fun respond(code: Int, body: String) = server.enqueue(MockResponse(code = code, body = body))

    private class FakeTokens : AccessTokenProvider {
        val invalidated = mutableListOf<String>()
        override suspend fun token() = "token-${invalidated.size + 1}"
        override suspend fun invalidate(token: String) { invalidated += token }
    }
}
