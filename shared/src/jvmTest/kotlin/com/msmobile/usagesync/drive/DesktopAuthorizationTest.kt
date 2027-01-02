package com.msmobile.usagesync.drive

import com.msmobile.usagesync.util.DateTimeProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.time.Duration.Companion.seconds

class DesktopAuthorizationTest {
    private val google = MockWebServer()
    private val http = OkHttpClient()
    private val vault = FakeVault()

    @Before
    fun start() = google.start()

    @After
    fun stop() = google.close()

    @Test
    fun `connecting stores the refresh token and gives an access token`() = runBlocking {
        google.enqueue(reply("""{"access_token":"access","expires_in":3600,"refresh_token":"refresh"}"""))
        val authorization = createAuthorization { "code=abc&state=$it" }

        assertNull(authorization.connect())
        assertEquals("refresh", vault.token)
        assertEquals("access", authorization.token())
        val sent = google.takeRequest().body!!.utf8()
        assertTrue(sent, "code=abc" in sent && "code_verifier=" in sent && "grant_type=authorization_code" in sent)
    }

    @Test
    fun `refusing consent stores nothing`() {
        val authorization = createAuthorization { "error=access_denied&state=$it" }
        assertThrows(IOException::class.java) { runBlocking { authorization.connect() } }
        assertNull(vault.token)
    }

    @Test
    fun `a code that Google rejects fails and keeps the old token`() {
        vault.token = "old"
        google.enqueue(MockResponse(code = 400, body = """{"error":"invalid_grant"}"""))
        val authorization = createAuthorization { "code=abc&state=$it" }
        assertThrows(IOException::class.java) { runBlocking { authorization.connect() } }
        assertEquals("old", vault.token)
    }

    @Test
    fun `an answer to another sign-in is ignored`() {
        val authorization = createAuthorization { "code=abc&state=other" }
        assertNull(runBlocking { withTimeoutOrNull(1.seconds) { authorization.connect() ?: "connected" } })
        assertEquals(0, google.requestCount)
    }

    @Test
    fun `cancelling stops waiting for the browser`() = runBlocking {
        val opened = CompletableDeferred<Unit>()
        val authorization = createAuthorizationWith(openBrowser = { opened.complete(Unit) })
        val connecting = launch { authorization.connect() }
        opened.await()
        withTimeout(5.seconds) { connecting.cancelAndJoin() }
    }

    @Test
    fun `a build without a client never opens the browser`() {
        val authorization = createAuthorizationWith(clientId = "", openBrowser = { error("opened $it") })
        assertThrows(IOException::class.java) { runBlocking { authorization.connect() } }
    }

    @Test
    fun `an invalidated token is refreshed`() = runBlocking {
        vault.token = "refresh"
        google.enqueue(reply("""{"access_token":"one","expires_in":3600}"""))
        google.enqueue(reply("""{"access_token":"two","expires_in":3600}"""))
        val authorization = createAuthorization()

        assertEquals("one", authorization.token())
        assertEquals("one", authorization.token())
        authorization.invalidate("one")
        assertEquals("two", authorization.token())
    }

    @Test
    fun `revoked access asks the user to sign in again`() {
        vault.token = "refresh"
        google.enqueue(MockResponse(code = 400, body = """{"error":"invalid_grant"}"""))
        assertThrows(DriveAuthException::class.java) { runBlocking { createAuthorization().token() } }
        assertNull(vault.token)
    }

    @Test
    fun `never connected asks the user to sign in`() {
        assertThrows(DriveAuthException::class.java) { runBlocking { createAuthorization().token() } }
    }

    private fun reply(body: String) = MockResponse(body = body)

    /** The fake browser returns to the app at once with the query [answer] gives for the state. */
    private fun createAuthorization(answer: (state: String) -> String = { "" }) = createAuthorizationWith(
        openBrowser = { address ->
            val url = address.toHttpUrl()
            val redirect = "${url.queryParameter("redirect_uri")}/?${answer(url.queryParameter("state")!!)}"
            thread { http.newCall(Request.Builder().url(redirect).build()).execute().close() }
        },
    )

    private fun createAuthorizationWith(clientId: String = "id", openBrowser: (String) -> Unit) = DesktopAuthorization(
        http = http,
        client = OAuthClient(clientId, "secret", google.url("/auth"), google.url("/token")),
        vault = vault,
        dateTimeProvider = DateTimeProvider(),
        dispatcher = Dispatchers.IO,
        openBrowser = openBrowser,
    )

    private class FakeVault : TokenVault {
        var token: String? = null
        override fun read() = token
        override fun write(refreshToken: String) {
            token = refreshToken
        }
        override fun clear() {
            token = null
        }
    }
}
