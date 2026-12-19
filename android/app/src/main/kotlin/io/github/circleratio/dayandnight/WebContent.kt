package io.github.circleratio.dayandnight

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import androidx.webkit.ServiceWorkerClientCompat
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

/**
 * Where the bundled web version (web/public, packaged as assets) is served from.
 * Serving it at an https URL keeps fetch() and the page's Content-Security-Policy
 * ('self') working as on the web, without any network access.
 */
object WebContent {
    const val HOST = WebViewAssetLoader.DEFAULT_DOMAIN
    const val PATH = "/assets/"
    const val START_URL = "https://$HOST${PATH}index.html"

    fun assetLoader(context: Context): WebViewAssetLoader = WebViewAssetLoader.Builder()
        .setDomain(HOST)
        .addPathHandler(PATH, WebViewAssetLoader.AssetsPathHandler(context))
        .build()

    /** Only the bundled files may be opened in the app. */
    fun isAppUrl(uri: Uri): Boolean =
        uri.scheme == "https" && uri.host == HOST && (uri.path ?: "").startsWith(PATH)

    /** Answer for requests that must not reach the network (and for service workers). */
    fun blockedResponse(): WebResourceResponse =
        WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
}

/** Fails every service worker request, so that sw.js is never registered. */
class BlockingServiceWorkerClient : ServiceWorkerClientCompat() {
    override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse = WebContent.blockedResponse()
}
