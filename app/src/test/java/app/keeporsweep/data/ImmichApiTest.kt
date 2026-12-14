package app.keeporsweep.data

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImmichApiTest {
    private val server = MockWebServer().apply { start() }
    private val api = ImmichApi(server.url("/api").toString().trimEnd('/'), "KEY")

    @After fun tearDown() = server.shutdown()

    private fun ok(body: String) = server.enqueue(MockResponse().setBody(body))

    private fun asset(id: String, type: String = "IMAGE", vis: String = "timeline") = """
        {"id":"$id","type":"$type","originalFileName":"$id.jpg","localDateTime":"2024-05-03T14:22:11.000Z",
         "fileCreatedAt":"2024-05-03T12:22:11.000Z","duration":"0:01:05.123000","visibility":"$vis",
         "exifInfo":{"city":"Zagreb","country":"Croatia"}}"""

    @Test fun normalizeUrl() {
        assertEquals("https://photos.example.com/api", ImmichApi.normalizeUrl("photos.example.com/"))
        assertEquals("http://10.0.0.2:2283/api", ImmichApi.normalizeUrl(" http://10.0.0.2:2283/api "))
    }

    @Test fun meSendsKey() = runTest {
        ok("""{"name":"Mateo","email":"m@x.y"}""")
        assertEquals("Mateo (m@x.y)", api.me())
        val r = server.takeRequest()
        assertEquals("/api/users/me", r.path)
        assertEquals("KEY", r.getHeader("x-api-key"))
    }

    @Test fun errors() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Invalid API key"}"""))
        val e = runCatching { api.me() }.exceptionOrNull() as ApiException
        assertEquals(401, e.code)
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"message":"Missing required permission: asset.delete"}"""))
        val e2 = runCatching { api.trashAssets(listOf("a")) }.exceptionOrNull() as ApiException
        assertTrue(e2.message!!.contains("asset.delete"))
    }

    @Test fun searchPagesThenCursor() = runTest {
        ok("""{"assets":{"items":[${asset("a")},${asset("h", vis = "hidden")}],"nextPage":"2","count":2}}""")
        val p1 = api.search(ImmichApi.PageToken.FIRST, 100, "asc", "IMAGE", "2024-05-01T00:00:00Z", "2024-06-01T00:00:00Z")
        assertEquals(2, p1.items.size)
        assertTrue(p1.items[0].visible); assertFalse(p1.items[1].visible)
        assertEquals("Zagreb, Croatia", p1.items[0].locationLabel)
        assertEquals("1:05", p1.items[0].durationLabel)
        assertEquals(ImmichApi.PageToken(2, null), p1.next)
        val b1 = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals(1, b1.getInt("page")); assertEquals("IMAGE", b1.getString("type")); assertTrue(b1.getBoolean("withExif"))

        ok("""{"assets":{"items":[${asset("b", "VIDEO")}],"nextPage":null,"nextCursor":"CUR","count":1}}""")
        val p2 = api.search(p1.next!!, 100, "asc", null)
        assertTrue(p2.items[0].isVideo)
        assertEquals(ImmichApi.PageToken(null, "CUR"), p2.next)
        server.takeRequest()

        ok("""{"assets":{"items":[],"nextPage":null,"nextCursor":null,"count":0}}""")
        assertNull(api.search(p2.next!!, 100, "asc", null).next)
        val b3 = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals("CUR", b3.getString("cursor")); assertFalse(b3.has("page")); assertFalse(b3.has("type"))
    }

    @Test fun albumFallsBackToSearch() = runTest {
        ok("""{"id":"al","albumName":"Trip","assetCount":2}""")   // v2+: no embedded assets
        ok("""{"assets":{"items":[${asset("x")},${asset("y")}],"nextPage":null}}""")
        val list = api.albumAssets(Album("al", "Trip", 2, null))
        assertEquals(listOf("x", "y"), list.map { it.id })
        server.takeRequest()
        val body = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals("al", body.getJSONArray("albumIds").getString(0))
    }

    @Test fun albumEmbedded() = runTest {
        ok("""{"id":"al","albumName":"Trip","assetCount":1,"assets":[${asset("z")}]}""")
        assertEquals(listOf("z"), api.albumAssets(Album("al", "Trip", 1, null)).map { it.id })
    }

    @Test fun monthsBothFormats() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("{}"))
        ok("""[{"timeBucket":"2023-01-01","count":4},{"timeBucket":"2024-05-01T00:00:00.000Z","count":9}]""")
        val m = api.months()
        assertEquals(listOf("2024-05", "2023-01"), m.map { it.key })
        assertEquals(9, m[0].count)
        assertEquals(2024, m[0].year); assertEquals(5, m[0].month)
    }

    @Test fun trashUsesSoftDelete() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))
        api.trashAssets(listOf("a", "b"))
        val r = server.takeRequest()
        assertEquals("DELETE", r.method)
        val b = JSONObject(r.body.readUtf8())
        assertFalse(b.getBoolean("force")); assertEquals(2, b.getJSONArray("ids").length())
    }

    @Test fun monthRange() {
        val (a, b) = ImmichApi.monthRange(MonthBucket("2024-12", 1))
        assertEquals("2024-12-01T00:00:00Z", a); assertEquals("2025-01-01T00:00:00Z", b)
    }
}
