package app.workshopmanager.ui.preview

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.workshopmanager.content.ContentFile
import app.workshopmanager.content.ContentSource
import app.workshopmanager.content.FileKind
import app.workshopmanager.i18n.t
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicBoolean

private const val HOST = "item.invalid"

/**
 * Runs a page from the item in a sandbox: requests are answered from the item's own files
 * (fetched on demand) and everything else, including the internet, is refused.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun AndroidWebPreview(source: ContentSource, page: ContentFile) {
    // A page whose images or styles silently vanish looks broken; say why once.
    var failed by remember(page.path) { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.blockNetworkLoads = false
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    webViewClient = SandboxClient(source) { failed = true }
                    loadUrl("https://$HOST/${Uri.encode(page.path, "/")}")
                }
            },
            modifier = Modifier.fillMaxSize(),
            onRelease = { it.destroy() },
        )
        if (failed) {
            Text(
                t("部分页面资源加载失败"),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(8.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private class SandboxClient(
    source: ContentSource,
    private val onFailure: () -> Unit = {},
) : WebViewClient() {
    private val source = source
    private val files = source.files.associateBy { it.path.lowercase() }
    private val reported = AtomicBoolean(false)

    /** Called on a WebView worker thread, so blocking on the fetch is fine. */
    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
        val url = request.url
        val file = url.takeIf { it.scheme == "https" && it.host == HOST }
            ?.path?.removePrefix("/")?.let { files[it.lowercase()] }
            ?: return missing(view)
        return runCatching {
            val onDisk = runBlocking { source.fetch(file) }
            WebResourceResponse(FileKind.mimeType(file.name), null, onDisk.inputStream())
        }.getOrElse { missing(view) }
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
        request.url.scheme != "https" || request.url.host != HOST

    private fun missing(view: WebView): WebResourceResponse {
        if (reported.compareAndSet(false, true)) view.post(onFailure)
        return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
    }
}
