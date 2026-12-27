package com.sosodo.convenientauthenticator.data

import com.sosodo.convenientauthenticator.domain.Entry
import com.sosodo.convenientauthenticator.domain.NetworkError
import com.sosodo.convenientauthenticator.ui.toUiState
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RemoteEntrySourceTest {
    private val server = MockWebServer()
    private val session = Session()
    private val source = RemoteEntrySource(createEntryApi(session, server.url("/").toString()), session)
    private val item = """{"id":"10000000-0000-4000-8000-000000000001","issuer":"Git Lab",
        "username":"test@example.org","group":"Work","code":"012345"}"""

    @After
    fun close() = server.shutdown()

    @Test
    fun requestAndMapping() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"items":[$item],"hasMore":true}"""))
        val page = source.load("Git Lab", "Work", 1)
        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/entries?query=Git%20Lab&group=Work&page=1&limit=3", request.path)
        assertEquals("Bearer demo", request.getHeader("Authorization"))
        assertTrue(page.hasMore)
        val entry = page.items.single()
        assertEquals("Git Lab", entry.issuer)
        assertEquals("Work", entry.group)
        assertEquals("test@example.org", entry.username)
        assertEquals("012 345", entry.toUiState().code)
        assertTrue(entry.secret.isEmpty())
    }

    @Test
    fun httpErrorsIgnoreUntrustedBodies() = runBlocking {
        for ((status, expected) in mapOf(
            401 to NetworkError.Unauthorized, 404 to NetworkError.Missing,
            409 to NetworkError.Conflict, 429 to NetworkError.RateLimited,
            500 to NetworkError.Server, 418 to NetworkError.Unknown,
        )) {
            server.enqueue(MockResponse().setResponseCode(status).setBody("<html>error"))
            assertEquals(expected, source.load("", "All", 1).error)
        }
    }

    @Test
    fun malformedJson() = runBlocking {
        server.enqueue(MockResponse().setBody("{"))
        assertEquals(NetworkError.InvalidData, source.load("", "All", 1).error)
    }

    @Test
    fun timeout() = runBlocking {
        val client = OkHttpClient.Builder().addInterceptor {
            it.withReadTimeout(100, TimeUnit.MILLISECONDS).proceed(it.request())
        }.build()
        server.enqueue(MockResponse().setBody("{}").setBodyDelay(1, TimeUnit.SECONDS))
        val slow = RemoteEntrySource(createEntryApi(session, server.url("/").toString(), client), session)
        assertEquals(NetworkError.Timeout, slow.load("", "All", 1).error)
    }

    @Test
    fun cancellation() = runBlocking {
        server.enqueue(MockResponse().setBody("{}").setBodyDelay(1, TimeUnit.SECONDS))
        val request = async(Dispatchers.IO) { source.load("", "All", 1) }
        assertNotNull(server.takeRequest(3, TimeUnit.SECONDS))
        request.cancel()
        try {
            request.await()
            fail("Expected cancellation")
        } catch (_: CancellationException) {
            assertTrue(request.isCancelled)
        }
    }

    @Test
    fun retrySecondPagePreservesFirst() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"items":[$item],"hasMore":true}"""))
        server.enqueue(MockResponse().setResponseCode(500))
        val second = item.replace("000001", "000002")
        server.enqueue(MockResponse().setBody("""{"items":[$second],"hasMore":false}"""))
        val store = object : EntryStore {
            override val entries = MutableStateFlow(emptyList<Entry>())
            override suspend fun save(entries: List<Entry>) {
                this.entries.value = this.entries.value + entries
            }
        }
        val repository = DefaultAuthenticatorRepository(store, source)
        withTimeout(5.seconds) {
            repository.search("Git Lab", "Work").takeWhile { result ->
                if (result.loading) return@takeWhile true
                if (result.hasMore || result.error != null) {
                    assertEquals(1, result.matches.size)
                    repository.loadMore()
                    true
                } else {
                    assertEquals(2, result.matches.size)
                    false
                }
            }.collect()
        }
        assertEquals(listOf("1", "2", "2"), List(3) {
            server.takeRequest().requestUrl!!.queryParameter("page")
        })
    }
}
