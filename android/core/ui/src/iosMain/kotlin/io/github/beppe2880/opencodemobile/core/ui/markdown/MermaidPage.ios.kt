package io.github.beppe2880.opencodemobile.core.ui.markdown

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.beppe2880.opencodemobile.core.ui.resources.Res
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject

@Composable
internal actual fun rememberMermaidRenderer(): MermaidRenderer =
    remember { sharedMermaidRenderer(Res.getUri(MERMAID_PAGE)) { uri, listener -> IosMermaidPage(uri, listener) } }

private const val HANDLER = "ocMermaid"

/** The page's `OcMermaid` bridge over WebKit messages. */
private const val BRIDGE = """
window.OcMermaid = (function () {
  const post = (message) => window.webkit.messageHandlers.$HANDLER.postMessage(message);
  return {
    ready() { post({ t: "ready" }); },
    done(id, png, scale) { post({ t: "done", id: id, png: png, scale: scale }); },
    fail(id, message) { post({ t: "fail", id: id, message: message }); },
  };
})();
"""

/** An offscreen WKWebView that only shows the bundled page. */
@OptIn(ExperimentalForeignApi::class)
private class IosMermaidPage(uri: String, listener: MermaidPageListener) : MermaidPage {
    // WKWebView keeps its navigation delegate weakly.
    private val navigation = BundledPageOnly()
    private val webView: WKWebView

    init {
        val configuration = WKWebViewConfiguration()
        val content = configuration.userContentController
        content.addUserScript(
            WKUserScript(source = BRIDGE, injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart, forMainFrameOnly = true),
        )
        content.addScriptMessageHandler(Messages(listener), HANDLER)
        webView = WKWebView(frame = CGRectMake(0.0, 0.0, 1024.0, 1024.0), configuration = configuration)
        webView.navigationDelegate = navigation
        val url = NSURL.URLWithString(uri) ?: error("Bad Mermaid page URI")
        webView.loadFileURL(url, allowingReadAccessToURL = url.URLByDeletingLastPathComponent ?: url)
    }

    override fun evaluate(script: String) {
        webView.evaluateJavaScript(script, completionHandler = null)
    }

    override fun destroy() {
        webView.configuration.userContentController.removeScriptMessageHandlerForName(HANDLER)
        webView.stopLoading()
    }
}

/** Calls of the page's bridge; WebKit delivers them on the main thread. */
private class Messages(private val listener: MermaidPageListener) :
    NSObject(),
    WKScriptMessageHandlerProtocol {
    override fun userContentController(userContentController: WKUserContentController, didReceiveScriptMessage: WKScriptMessage) {
        val body = didReceiveScriptMessage.body as? Map<*, *> ?: return
        val id = body["id"] as? String
        when (body["t"]) {
            "ready" -> listener.onReady()
            "done" -> listener.onDone(id ?: return, body["png"] as? String ?: return, body["scale"] as? String ?: return)
            "fail" -> listener.onFail(id ?: return, body["message"] as? String ?: "")
        }
    }
}

/** Nothing but the bundled page is ever shown. */
private class BundledPageOnly :
    NSObject(),
    WKNavigationDelegateProtocol {
    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val fileUrl = decidePolicyForNavigationAction.request.URL?.isFileURL() == true
        decisionHandler(
            if (fileUrl) WKNavigationActionPolicy.WKNavigationActionPolicyAllow else WKNavigationActionPolicy.WKNavigationActionPolicyCancel,
        )
    }
}
