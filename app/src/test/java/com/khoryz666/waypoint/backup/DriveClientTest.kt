package com.khoryz666.waypoint.backup

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DriveClientTest {
    private val server = MockWebServer().apply { start() }
    // Trailing slash in the injected URL must not reach the request path.
    private val client = DriveClient(server.url("/").toString(), OkHttpClient())

    @After fun tearDown() = server.shutdown()

    @Test
    fun `list reads appDataFolder files and sends the bearer token`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"files":[{"id":"f1","name":"waypoint-20261215-010203.wpb","size":"123","createdTime":"2026-12-15T01:02:03.000Z"}]}""",
            ),
        )
        val files = client.list("tok")
        assertEquals(1, files.size)
        assertEquals("f1", files[0].id)
        assertEquals("waypoint-20261215-010203.wpb", files[0].name)
        assertEquals(123L, files[0].size)
        assertEquals(Instant.parse("2026-12-15T01:02:03.000Z").toEpochMilli(), files[0].createdAt)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("Bearer tok", request.getHeader("Authorization"))
        val path = request.path!!
        assertTrue(path.startsWith("/drive/v3/files?"))
        assertTrue(path.contains("spaces=appDataFolder"))
        assertTrue(path.contains("orderBy=createdTime%20desc"))
    }

    @Test
    fun `upload sends multipart metadata and bytes to appDataFolder`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":"new-id"}"""))
        val bytes = byteArrayOf(1, 2, 3, 4)
        assertEquals("new-id", client.upload("tok", "waypoint-test.wpb", bytes))

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/upload/drive/v3/files?uploadType=multipart&fields=id", request.path)
        assertEquals("Bearer tok", request.getHeader("Authorization"))
        assertTrue(request.getHeader("Content-Type")!!.startsWith("multipart/related"))
        val body = request.body.readUtf8()
        assertTrue(body.contains("\"name\":\"waypoint-test.wpb\""))
        assertTrue(body.contains("\"parents\":[\"appDataFolder\"]"))
    }

    @Test
    fun `download and delete hit the file endpoints`() = runTest {
        server.enqueue(MockResponse().setBody("CIPHERTEXT"))
        assertArrayEquals("CIPHERTEXT".toByteArray(), client.download("tok", "f1"))
        val download = server.takeRequest()
        assertEquals("GET", download.method)
        assertEquals("/drive/v3/files/f1?alt=media", download.path)
        assertEquals("Bearer tok", download.getHeader("Authorization"))

        server.enqueue(MockResponse().setResponseCode(204))
        client.delete("tok", "f1")
        val delete = server.takeRequest()
        assertEquals("DELETE", delete.method)
        assertEquals("/drive/v3/files/f1", delete.path)
        assertEquals("Bearer tok", delete.getHeader("Authorization"))
    }

    @Test
    fun `401 and 403 map to unauthorized, 404 and 500 do not`() = runTest {
        listOf(401, 403, 404, 500).forEach { code ->
            server.enqueue(MockResponse().setResponseCode(code))
            val e = runCatching { client.list("tok") }.exceptionOrNull()
            assertTrue("expected DriveException for $code", e is DriveException)
            e as DriveException
            assertEquals(code, e.code)
            assertEquals(code == 401 || code == 403, e.unauthorized)
            assertFalse(e.message.isNullOrBlank())
        }
    }
}
