package io.github.circleratio.dayandnight

import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {
    private fun request(url: String) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = true
        override fun isRedirect() = false
        override fun hasGesture() = true
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }

    private fun webView(): WebView {
        // Robolectric has no WebView provider for the service worker controller.
        var blocked = false
        MainActivity.blockServiceWorkers = { blocked = true }
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        assertTrue("service workers are blocked on start", blocked)
        return activity.findViewById(R.id.web_view)
    }

    @Test fun loadsTheWebVersion() {
        val view = webView()
        assertEquals(WebContent.START_URL, shadowOf(view).lastLoadedUrl)
        assertTrue(view.settings.javaScriptEnabled)
        assertFalse(view.settings.allowFileAccess)
        assertFalse(view.settings.allowContentAccess)
    }

    @Test fun servesBundledFilesAndBlocksTheNetwork() {
        val view = webView()
        val client = shadowOf(view).webViewClient
        val page = client.shouldInterceptRequest(view, request(WebContent.START_URL))
        assertEquals("text/html", page!!.mimeType)
        val outside = client.shouldInterceptRequest(view, request("https://example.com/x.js"))
        assertEquals(404, outside!!.statusCode)
    }

    @Test fun serviceWorkerRequestsFail() {
        assertEquals(404, BlockingServiceWorkerClient().shouldInterceptRequest(request("${'$'}{WebContent.START_URL}/../sw.js")).statusCode)
    }

    @Test fun staysInsideTheApp() {
        val view = webView()
        val client = shadowOf(view).webViewClient
        assertFalse(client.shouldOverrideUrlLoading(view, request(WebContent.START_URL)))
        assertTrue(client.shouldOverrideUrlLoading(view, request("https://example.com/")))
    }
}
