package dev.ducpham.nestworth

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.ProgressBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.ducpham.nestworth.bridge.NativeBridge
import dev.ducpham.nestworth.data.LedgerStatus
import dev.ducpham.nestworth.data.SyncConfig
import dev.ducpham.nestworth.permission.AppPermissions
import dev.ducpham.nestworth.permission.PermissionPrompter
import dev.ducpham.nestworth.permission.ReminderStore
import dev.ducpham.nestworth.push.PushController
import dev.ducpham.nestworth.sync.SyncScheduler
import dev.ducpham.nestworth.service.BankNotificationListener
import dev.ducpham.nestworth.update.AppUpdater
import dev.ducpham.nestworth.update.UpdateAttemptStore
import dev.ducpham.nestworth.update.UpdateManifest
import dev.ducpham.nestworth.update.UpdateProblem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private val updater by lazy { AppUpdater(this) }
    private val updateAttempts by lazy { UpdateAttemptStore(this) }
    private var pendingUpdate: UpdateManifest? = null
    private var updateInProgress = false
    /** The update offer or problem on screen; only one at a time. */
    private var updateDialog: AlertDialog? = null
    /** Problem (status, detail) to show again when the user returns from the security settings. */
    private var reopenProblem: Pair<Int, String?>? = null
    private val permissionPrompter = PermissionPrompter(this)
    /** Completed when the user answers the notification prompt opened for push. */
    private var pushPermissionAnswer: CompletableDeferred<Unit>? = null
    private val pushPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { pushPermissionAnswer?.complete(Unit) }

    private val fileChooser = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        fileCallback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res.resultCode, res.data))
        fileCallback = null
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)
        webView = WebView(this)
        // WRAP_CONTENT would make WebView lay pages out with a zero-height viewport (vh/dvh = 0).
        setContentView(webView, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))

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

            override fun onPageFinished(view: WebView?, url: String?) {
                // After login the session cookie exists: send what was recorded while logged out.
                if (AppConfig.isAppUrl(url)) lifecycleScope.launch(Dispatchers.IO) {
                    CookieManager.getInstance().flush()
                    if (SyncConfig(applicationContext).isConfigured) {
                        SyncScheduler.enqueueByStatus(applicationContext, listOf(LedgerStatus.PENDING, LedgerStatus.RETRYING))
                    }
                }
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

        // A recreated activity, or one reopened from Recents, still carries the old notification's intent.
        val pushTarget = takePushTarget(intent).takeIf {
            savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        }
        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) {
            webView.loadUrl(pushTarget ?: AppConfig.APP_URL)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                UpdateAttemptStore.changes.collectLatest { reportUpdateOutcome() }
            }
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
        val push = PushController(applicationContext, ::showsNotificationRationale, ::requestNotificationPermission)
        val bridge = NativeBridge(applicationContext, push) { force ->
            withContext(Dispatchers.Main) { runUpdateFlow(force) }
        }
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

    private fun showsNotificationRationale(): Boolean =
        Build.VERSION.SDK_INT >= 33 &&
            ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.POST_NOTIFICATIONS)

    private suspend fun requestNotificationPermission(): Unit = withContext(Dispatchers.Main) {
        if (Build.VERSION.SDK_INT >= 33) {
            val answer = CompletableDeferred<Unit>()
            pushPermissionAnswer = answer
            // Shared with the setup guide, so both know whether Android will still show the prompt.
            ReminderStore(this@MainActivity).askedPostNotifications = true
            pushPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            answer.await()
        }
    }

    /** The page a tapped notification points to, or null; the extra is used once. */
    private fun takePushTarget(intent: Intent): String? {
        val path = intent.getStringExtra(EXTRA_PUSH_URL) ?: return null
        intent.removeExtra(EXTRA_PUSH_URL)
        return AppConfig.pushTargetUrl(path)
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
        reopenProblem?.let { (status, detail) ->
            reopenProblem = null
            showUpdateProblem(status, detail)
        }
        if (updater.isEnabled && !updateInProgress) {
            val pending = pendingUpdate
            if (pending != null) {
                // Back from "Install unknown apps" settings.
                pendingUpdate = null
                if (packageManager.canRequestPackageInstalls()) lifecycleScope.launch { install(pending) }
                else showUpdateProblem(UpdateProblem.NO_PERMISSION, null)
            } else if (updater.isCheckDue()) {
                lifecycleScope.launch { runUpdateFlow(force = false) }
            }
        }
        if (AppPermissions.hasNotificationAccess(this)) {
            NotificationListenerService.requestRebind(ComponentName(this, BankNotificationListener::class.java))
        }
        if (!updateInProgress) {
            // Tapping the reminder notification shows the dialog even though that reminder was just counted.
            val fromReminder = intent.getBooleanExtra(EXTRA_CHECK_PERMISSIONS, false)
            intent.removeExtra(EXTRA_CHECK_PERMISSIONS)
            permissionPrompter.check(force = fromReminder)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        takePushTarget(intent)?.let { webView.loadUrl(it) }
    }

    /**
     * Checks for a newer release and, after the user agrees, downloads and installs it.
     * Automatic checks (force = false) stay quiet on errors and do not re-offer a version the user postponed,
     * unless it is mandatory.
     * @return true when an update was found.
     */
    private suspend fun runUpdateFlow(force: Boolean): Boolean {
        if (updateInProgress) return true
        val m = try { updater.checkForUpdate() } catch (e: Exception) {
            Log.w(TAG, "Update check failed", e)
            if (force) toast("Không kiểm tra được bản cập nhật: ${e.message}")
            return false
        } ?: run { if (force) toast("Bạn đang dùng bản mới nhất"); return false }
        if (!force && !m.mandatory && m.versionCode == updater.skippedVersionCode) return true
        if (!force && updateDialog?.isShowing == true) return true

        val msg = buildString {
            append("Phiên bản ${m.versionName} đã sẵn sàng (bạn đang dùng ${BuildConfig.VERSION_NAME}).")
            if (m.notes.isNotBlank()) append("\n\n").append(m.notes.take(800))
        }
        updateDialog?.dismiss()
        updateDialog = AlertDialog.Builder(this)
            .setTitle("Có bản cập nhật")
            .setMessage(msg)
            .setCancelable(!m.mandatory)
            .setPositiveButton("Cập nhật") { _, _ -> lifecycleScope.launch { install(m) } }
            .apply {
                if (!m.mandatory) setNegativeButton("Để sau") { _, _ -> updater.skippedVersionCode = m.versionCode }
            }
            .show()
        return true
    }

    /** Tells the user when the system did not install the update; the installer itself may show nothing. */
    private suspend fun reportUpdateOutcome() {
        val attempt = updateAttempts.attempt ?: return
        if (BuildConfig.VERSION_CODE >= attempt.versionCode) return updateAttempts.clear()
        if (!attempt.needsReport) return
        if (attempt.failure != null) {
            updateAttempts.clear()
            showUpdateProblem(attempt.failure, attempt.detail)
            return
        }
        // Counted from the last resume, so time spent in the system's confirmation is not included.
        // A result arriving during the wait restarts this function (collectLatest).
        delay(UpdateProblem.RESPONSE_TIMEOUT_MS)
        if (updateAttempts.attempt != attempt) return // finished or replaced meanwhile
        // The attempt is kept: the system may still be installing, and a later failure must be reported too.
        updateAttempts.markNoResponseReported()
        showUpdateProblem(UpdateProblem.NO_RESPONSE, null)
    }

    private fun showUpdateProblem(status: Int, detail: String?) {
        updateDialog?.dismiss()
        updateDialog = AlertDialog.Builder(this)
            .setTitle("Chưa cập nhật được")
            .setMessage(UpdateProblem.message(status, detail, Build.MANUFACTURER))
            .setPositiveButton("Thử lại") { _, _ -> lifecycleScope.launch { runUpdateFlow(force = true) } }
            .setNegativeButton("Đóng", null)
            .apply {
                if (UpdateProblem.mayBeAutoBlocker(status, Build.MANUFACTURER)) {
                    setNeutralButton("Mở cài đặt") { _, _ -> openSecuritySettings(status, detail) }
                }
            }
            .show()
    }

    /** Auto Blocker has no public intent; the security screen is the closest one. */
    private fun openSecuritySettings(status: Int, detail: String?) {
        reopenProblem = status to detail
        try { startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS)) } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    private suspend fun install(m: UpdateManifest) {
        updateInProgress = true
        pendingUpdate = null
        updateAttempts.clear() // a new try replaces the previous one
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; isIndeterminate = m.size <= 0; setPadding(48, 32, 48, 0)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Đang tải ${m.versionName}…")
            .setView(bar)
            .setCancelable(false)
            .show()
        val result = updater.downloadAndInstall(m) { pct -> runOnUiThread { bar.isIndeterminate = false; bar.progress = pct } }
        dialog.dismiss()
        updateInProgress = false
        when (result) {
            is AppUpdater.InstallResult.Started -> toast("Đang cài đặt… mở lại NestWorth sau khi cài xong")
            is AppUpdater.InstallResult.NeedsInstallPermission -> {
                pendingUpdate = m
                toast("Bật \"Cho phép từ nguồn này\" rồi quay lại NestWorth")
            }
            is AppUpdater.InstallResult.Error -> toast("Cập nhật thất bại: ${result.message}")
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView.saveState(outState)
    }

    override fun onDestroy() {
        fileCallback?.onReceiveValue(null)
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CHECK_PERMISSIONS = "checkPermissions"
        const val EXTRA_PUSH_URL = "pushUrl"
        private const val TAG = "NestWorthMain"
    }
}
