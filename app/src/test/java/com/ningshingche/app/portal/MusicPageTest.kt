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

    @Test fun `song search sends a paged server filter instead of filtering a catalogue`() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("[]"))
            repository(server).musicTrackPage(20, true, query = "বাংলা গান").getOrThrow()
            val request = server.takeRequest()
            assertEquals("10", request.requestUrl!!.queryParameter("limit"))
            assertEquals("20", request.requestUrl!!.queryParameter("offset"))
            val filter = request.requestUrl!!.queryParameter("and")!!
            assertTrue(filter.contains("title.ilike"))
            assertTrue(filter.contains("lyrics.ilike"))
            assertTrue(filter.contains("বাংলা"))
            assertEquals("no-cache", request.getHeader("Cache-Control"))
        }
    }

    @Test fun `ranking request body does not expose an unresolvable JVM wildcard`() {
        val method = PortalApi::class.java.declaredMethods.single { it.name == "musicDiscovery" }
        val body = method.genericParameterTypes.first() as java.lang.reflect.ParameterizedType
        assertEquals(String::class.java, body.actualTypeArguments[0])
        assertEquals(Any::class.java, body.actualTypeArguments[1])
    }

    @Test fun `ranked pages carry seed and server snapshot`() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("""[{"id":"a","title":"song","audio_url":"https://example.com/a.mp3","ranking_snapshot":"2026-01-01T00:00:00Z"}]"""))
            val page = repository(server).musicTrackPage(10, true, seed = "seed", snapshot = "2026-01-01T00:00:00Z", query = "song").getOrThrow()
            assertTrue(page.ranked)
            assertEquals("2026-01-01T00:00:00Z", page.rankingSnapshot)
            val request = server.takeRequest()
            assertEquals("POST", request.method)
            assertTrue(request.path!!.endsWith("/rpc/music_discovery"))
            val body = request.body.readUtf8()
            assertTrue(body.contains("\"p_seed\":\"seed\""))
            assertTrue(body.contains("\"p_offset\":10"))
            assertTrue(body.contains("\"p_snapshot\":\"2026-01-01T00:00:00Z\""))
        }
    }

    @Test fun `missing ranking endpoint falls back only for the first page`() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(json("""{"code":"PGRST202","message":"missing function"}""", 404))
            server.enqueue(json("[]"))
            val page = repository(server).musicTrackPage(0, true, seed = "seed", query = "song").getOrThrow()
            assertFalse(page.ranked)
            assertTrue(server.takeRequest().path!!.contains("rpc/music_discovery"))
            assertNotNull(server.takeRequest().requestUrl!!.queryParameter("or"))
        }
        MockWebServer().use { server ->
            server.enqueue(json("""{"code":"PGRST202","message":"missing function"}""", 404))
            assertTrue(repository(server).musicTrackPage(10, true, seed = "seed").isFailure)
            assertEquals(1, server.requestCount)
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
