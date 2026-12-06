package io.github.beppe2880.opencodemobile.core.ui.markdown

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.beppe2880.opencodemobile.core.ui.resources.Res

@Composable
internal actual fun rememberMermaidRenderer(): MermaidRenderer {
    val context = LocalContext.current.applicationContext
    return remember { sharedMermaidRenderer(Res.getUri(MERMAID_PAGE)) { uri, listener -> AndroidMermaidPage(context, uri, listener) } }
}

/** Size of the offscreen page; diagrams are laid out by Mermaid, not by the viewport. */
private const val VIEWPORT = 1024

/** A WebView never attached to a window that only loads the bundled page and has no network access. */
@SuppressLint("SetJavaScriptEnabled")
private class AndroidMermaidPage(context: Context, uri: String, listener: MermaidPageListener) : MermaidPage {
    private val webView = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.blockNetworkLoads = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.domStorageEnabled = false
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        addJavascriptInterface(Bridge(listener), BRIDGE)
        webViewClient = object : WebViewClient() {
            // Nothing but the bundled page is ever shown.
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true
        }
        measure(View.MeasureSpec.makeMeasureSpec(VIEWPORT, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(VIEWPORT, View.MeasureSpec.EXACTLY))
        layout(0, 0, VIEWPORT, VIEWPORT)
        loadUrl(uri)
    }

    override fun evaluate(script: String) = webView.evaluateJavascript(script, null)

    override fun destroy() {
        webView.removeJavascriptInterface(BRIDGE)
        webView.destroy()
    }

    private companion object {
        const val BRIDGE = "OcMermaid"
    }
}

/** Called by the page on a WebView thread; hands the calls to the main thread. */
private class Bridge(private val listener: MermaidPageListener) {
    private val main = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun ready() {
        main.post { listener.onReady() }
    }

    @JavascriptInterface
    fun done(id: String, png: String, scale: String) {
        main.post { listener.onDone(id, png, scale) }
    }

    @JavascriptInterface
    fun fail(id: String, message: String) {
        main.post { listener.onFail(id, message) }
    }
}
