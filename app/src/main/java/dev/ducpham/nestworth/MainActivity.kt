package dev.ducpham.nestworth

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.util.Log
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.ducpham.nestworth.bridge.NativeBridge
import dev.ducpham.nestworth.service.BankNotificationListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data))
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        webView = WebView(this).also { setContentView(it) }

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = "$userAgentString NestWorthAndroid/${BuildConfig.VERSION_NAME}"
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }

        installBridge()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url ?: return false
                if (AppConfig.isAppUrl(url.toString())) return false
                openExternally(url)
                return true
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) showOffline(error?.description?.toString())
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?, callback: ValueCallback<Array<Uri>>?, params: FileChooserParams?,
            ): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = callback
                return try {
                    fileChooser.launch(params?.createIntent() ?: return false)
                    true
                } catch (e: ActivityNotFoundException) {
                    fileCallback = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) {
            webView.loadUrl(AppConfig.APP_URL)
        }
    }

    /**
     * The bridge is reachable only from the main frame of the app origin. If the WebView is too old to support
     * WebMessageListener, the page simply has no bridge (it should check `window.NativeBridge`).
     */
    @SuppressLint("RequiresFeature") // checked by the early return below; lint cannot see through it
    private fun installBridge() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            Log.w(TAG, "WebMessageListener not supported; native bridge disabled")
            return
        }
        val bridge = NativeBridge(applicationContext)
        WebViewCompat.addWebMessageListener(webView, "NativeBridge", setOf(AppConfig.APP_ORIGIN)) {
                _, message, sourceOrigin, isMainFrame, replyProxy ->
            val data = message.data ?: return@addWebMessageListener
            if (!isMainFrame || !AppConfig.isAppUrl(sourceOrigin.toString())) return@addWebMessageListener
            lifecycleScope.launch {
                val reply = withContext(Dispatchers.IO) { bridge.handle(data) }
                replyProxy.postMessage(reply)
            }
        }
    }

    private fun openExternally(uri: Uri) {
        val intent = if (uri.scheme == "intent") {
            try { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                addCategory(Intent.CATEGORY_BROWSABLE); component = null; selector = null
            } } catch (e: Exception) { return }
        } else Intent(Intent.ACTION_VIEW, uri)
        try { startActivity(intent) } catch (e: ActivityNotFoundException) { Log.w(TAG, "No handler for $uri") }
    }

    private fun showOffline(reason: String?) {
        val safe = android.text.Html.escapeHtml(reason ?: "")
        val html = """
            <html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head>
            <body style="font-family:sans-serif;padding:32px;text-align:center">
            <h2>Không kết nối được NestWorth</h2><p style="color:#777">$safe</p>
            <p><a href="${AppConfig.APP_URL}" style="font-size:18px">Thử lại</a></p>
            <p style="color:#777;font-size:13px">Thông báo ngân hàng vẫn được ghi lại và sẽ đồng bộ khi có mạng.</p>
            </body></html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    override fun onResume() {
        super.onResume()
        if (NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)) {
            NotificationListenerService.requestRebind(ComponentName(this, BankNotificationListener::class.java))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        webView.destroy()
        super.onDestroy()
    }

    private companion object { const val TAG = "NestWorthMain" }
}
