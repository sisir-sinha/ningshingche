package com.ningshingche.app.portal

import com.ningshingche.app.data.portal.PortalApi
import com.ningshingche.app.data.portal.PortalConfig
import com.ningshingche.app.data.portal.PortalError
import com.ningshingche.app.data.portal.PortalRepository
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class MusicPageTest {
    private fun repository(server: MockWebServer): PortalRepository = PortalRepository(
        Retrofit.Builder().baseUrl(server.url("/rest/v1/"))
            .addConverterFactory(MoshiConverterFactory.create(PortalConfig.moshi))
            .build().create(PortalApi::class.java)
    )

    private fun json(body: String, code: Int = 200) = MockResponse()
        .setResponseCode(code).setHeader("Content-Type", "application/json").setBody(body)

    @Test fun `pages request ten raw rows and advance past unplayable rows`() = runBlocking {
        MockWebServer().use { server ->
            val rows = (0 until 10).joinToString(",", "[", "]") {
                if (it == 0) """{"id":"$it","title":"unplayable"}"""
                else """{"id":"$it","title":"song","audio_url":"https://example.com/$it.mp3"}"""
            }
            server.enqueue(json(rows))
            server.enqueue(json("[]"))
            val repo = repository(server)
            val first = repo.musicTrackPage(0, forceNetwork = true).getOrThrow()
            assertEquals(10, first.rawCount)
            assertEquals(9, first.tracks.size)
            assertEquals(0, repo.musicTrackPage(first.rawCount, forceNetwork = true).getOrThrow().rawCount)
            val request = server.takeRequest()
            assertEquals("10", request.requestUrl!!.queryParameter("limit"))
            assertEquals("0", request.requestUrl!!.queryParameter("offset"))
            assertEquals("sort_order.asc,created_at.desc,id.asc", request.requestUrl!!.queryParameter("order"))
            assertEquals("no-cache", request.getHeader("Cache-Control"))
            assertEquals("10", server.takeRequest().requestUrl!!.queryParameter("offset"))
        }
    }

    @Test fun `missing optional columns fall back without changing page`() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("""{"code":"42703","message":"column views_count does not exist"}""", 400))
            server.enqueue(json("[]"))
            assertEquals(0, repository(server).musicTrackPage(20, true).getOrThrow().rawCount)
            assertEquals("20", server.takeRequest().requestUrl!!.queryParameter("offset"))
            assertEquals("20", server.takeRequest().requestUrl!!.queryParameter("offset"))
        }
    }

    @Test fun `server failures do not masquerade as an empty page`() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("""{"message":"temporary failure"}""", 503))
            assertTrue(repository(server).musicTrackPage(10, true).exceptionOrNull() is PortalError.Http)
            assertEquals(1, server.requestCount)
        }
    }
}
