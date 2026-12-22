package dev.ducpham.nestworth.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.webkit.CookieManager
import dev.ducpham.nestworth.AppConfig
import dev.ducpham.nestworth.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Self-update: manifest and APK come from the NestWorth backend (which reads the private GitHub releases with
 * its own token). The APK is checked by SHA-256 and by signing certificate before it is handed to
 * PackageInstaller; Android itself also refuses an update signed with a different key.
 */
class AppUpdater(context: Context) {
    private val ctx = context.applicationContext
    private val prefs = ctx.getSharedPreferences("nestworth_update", Context.MODE_PRIVATE)

    sealed class InstallResult {
        data object Started : InstallResult()
        /** User must allow "Install unknown apps" for NestWorth first; the settings screen has been opened. */
        data object NeedsInstallPermission : InstallResult()
        data class Error(val message: String) : InstallResult()
    }

    /** Updates are only offered to release builds; debug builds have a different signing key. */
    val isEnabled: Boolean get() = !BuildConfig.DEBUG

    var lastCheckAt: Long
        get() = prefs.getLong("last_check", 0)
        private set(v) = prefs.edit().putLong("last_check", v).apply()

    /** Version the user chose "Later" for; not offered again automatically (still visible via the bridge). */
    var skippedVersionCode: Int
        get() = prefs.getInt("skipped", 0)
        set(v) = prefs.edit().putInt("skipped", v).apply()

    fun isCheckDue(intervalMs: Long = CHECK_INTERVAL_MS) = System.currentTimeMillis() - lastCheckAt >= intervalMs

    /** @return the manifest when a newer version is available, null when up to date. Throws on network errors. */
    suspend fun checkForUpdate(): UpdateManifest? = withContext(Dispatchers.IO) {
        val body = client.newCall(authed(Request.Builder().url(AppConfig.UPDATE_MANIFEST_URL)).build()).execute()
            .use { res ->
                check(res.isSuccessful || res.code == 404) { "Update check failed: HTTP ${res.code}" }
                lastCheckAt = System.currentTimeMillis()
                if (res.code == 204 || res.code == 404) return@withContext null
                res.body?.string().orEmpty()
            }
        val m = UpdateManifest.parse(body) ?: error("Invalid update manifest")
        require(AppConfig.isAppUrl(m.apkUrl)) { "APK URL is not on ${AppConfig.APP_HOST}" }
        m.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
    }

    /** Downloads, verifies and starts installing [m]. Call from the foreground (the system may show a prompt). */
    suspend fun downloadAndInstall(m: UpdateManifest, onProgress: (Int) -> Unit = {}): InstallResult {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return InstallResult.NeedsInstallPermission
        }
        return try {
            val apk = withContext(Dispatchers.IO) { download(m, onProgress) }
            withContext(Dispatchers.IO) { verifySignature(apk) }
            withContext(Dispatchers.IO) { install(apk, m.versionCode) }
            InstallResult.Started
        } catch (e: Exception) {
            InstallResult.Error(e.message ?: e.javaClass.simpleName)
        }
    }

    private fun download(m: UpdateManifest, onProgress: (Int) -> Unit): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val out = File(dir, "nestworth-${m.versionCode}.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        client.newCall(authed(Request.Builder().url(m.apkUrl)).build()).execute().use { res ->
            check(res.isSuccessful) { "Download failed: HTTP ${res.code}" }
            val body = res.body ?: error("Empty download")
            val total = if (m.size > 0) m.size else body.contentLength()
            body.byteStream().use { input ->
                out.outputStream().use { output ->
                    val buf = ByteArray(64 * 1024)
                    var read = 0L
                    var lastPct = -1
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        output.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        read += n
                        if (total > 0) {
                            val pct = (read * 100 / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) { lastPct = pct; onProgress(pct) }
                        }
                    }
                }
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual != m.sha256) {
            out.delete()
            error("Checksum mismatch")
        }
        return out
    }

    private fun verifySignature(apk: File) {
        val pm = ctx.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(apk.path, flags) ?: error("Not a valid APK")
        check(archive.packageName == ctx.packageName) { "APK is for another app" }
        val installed = pm.getPackageInfo(ctx.packageName, flags)
        val newSigs = signers(archive)
        check(newSigs.isNotEmpty() && newSigs == signers(installed)) { "APK is signed with a different key" }
    }

    private fun signers(info: PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION") info.signatures
        }
        return sigs.orEmpty().map { it.toCharsString() }.toSet()
    }

    private fun install(apk: File, versionCode: Int) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            // Android 12+: no prompt when this app is already the installer of record (after the first self-update).
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("base.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val intent = Intent(ctx, UpdateInstallReceiver::class.java).setPackage(ctx.packageName)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val attempts = UpdateAttemptStore(ctx)
            attempts.start(sessionId, versionCode)
            try {
                session.commit(PendingIntent.getBroadcast(ctx, sessionId, intent, flags).intentSender)
            } catch (e: Exception) {
                attempts.clear() // reported to the caller as InstallResult.Error instead
                throw e
            }
        }
    }

    /** The backend serves updates to logged-in users only: send the web app's session cookie. */
    private fun authed(b: Request.Builder): Request.Builder {
        CookieManager.getInstance().getCookie(AppConfig.APP_URL)?.let { b.header("Cookie", it) }
        return b.header("User-Agent", "NestWorthAndroid/${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    }

    companion object {
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
