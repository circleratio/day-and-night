package io.github.circleratio.dayandnight

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** The bundled web version (web/public) is served at the app URL, and nothing else is. */
@RunWith(RobolectricTestRunner::class)
class WebContentTest {
    private val loader = WebContent.assetLoader(ApplicationProvider.getApplicationContext())
    private val webPublic = File(System.getProperty("web.dir")!!, "public")

    private fun get(path: String) = loader.shouldInterceptRequest(Uri.parse("https://${WebContent.HOST}/assets/$path"))

    @Test fun servesBundledFilesWithMimeTypes() {
        mapOf(
            "index.html" to "text/html",
            "js/app.js" to "javascript",
            "style.css" to "text/css",
            "data/coastline.json" to "application/json",
        ).forEach { (path, mime) ->
            val response = get(path)
            assertNotNull(path, response?.data)
            assertTrue("$path: ${response!!.mimeType}", response.mimeType.contains(mime))
            // The same bytes as web/public: the app bundles the web version as is.
            assertArrayEquals(path, File(webPublic, path).readBytes(), response.data.readBytes())
        }
        assertNotNull(get("manifest.webmanifest")?.data)
    }

    @Test fun startUrlIsTheWebVersion() {
        val html = loader.shouldInterceptRequest(Uri.parse(WebContent.START_URL))!!.data.readBytes().decodeToString()
        assertTrue(html.contains("<title>昼夜の長さシミュレータ</title>"))
    }

    @Test fun servesNothingElse() {
        assertNull(get("missing.txt")?.data)
        assertNull(loader.shouldInterceptRequest(Uri.parse("https://example.com/assets/index.html")))
        assertNull(loader.shouldInterceptRequest(Uri.parse("https://${WebContent.HOST}/res/index.html")))
    }

    @Test fun onlyAppUrlsMayBeOpened() {
        assertTrue(WebContent.isAppUrl(Uri.parse(WebContent.START_URL)))
        assertTrue(WebContent.isAppUrl(Uri.parse("https://${WebContent.HOST}/assets/js/app.js")))
        listOf(
            "http://${WebContent.HOST}/assets/index.html",
            "https://example.com/assets/index.html",
            "https://${WebContent.HOST}/other/index.html",
            "file:///android_asset/index.html",
            "intent://x#Intent;end",
        ).forEach { assertFalse(it, WebContent.isAppUrl(Uri.parse(it))) }
    }

    @Test fun blockedResponseIs404() {
        val r = WebContent.blockedResponse()
        assertEquals(404, r.statusCode)
        assertEquals(0, r.data.readBytes().size)
    }
}
