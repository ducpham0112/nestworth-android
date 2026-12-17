package dev.ducpham.nestworth.permission

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import dev.ducpham.nestworth.service.BankNotificationListener

/**
 * The in-app reminder. Must be created while the activity is being constructed (it registers a result launcher).
 */
class PermissionPrompter(private val activity: AppCompatActivity) {
    private val store by lazy { ReminderStore(activity) }
    private var dialog: AlertDialog? = null

    /** Set while the user is working through the list, so the next item is offered when they come back. */
    private var fixing = false

    private val requestPost =
        activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun check(force: Boolean = false) {
        if (dialog?.isShowing == true) return
        val missing = AppPermissions.missing(activity)
        if (missing.isEmpty()) {
            fixing = false
            return
        }
        if (!force && !fixing && !store.isDue()) return

        dialog = AlertDialog.Builder(activity)
            .setTitle("Thiết lập NestWorth (còn ${missing.size} bước)")
            .setView(guide(missing))
            .setNegativeButton("Để sau") { _, _ -> fixing = false }
            .setOnCancelListener { fixing = false }
            .show()
        store.markReminded()
    }

    private fun guide(missing: List<MissingPermission>): View {
        val pad = (20 * activity.resources.displayMetrics.density).toInt()
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, 0)
        }
        missing.forEachIndexed { index, permission ->
            list.addView(TextView(activity).apply {
                text = "${index + 1}. ${permission.label}"
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, pad / 2, 0, 0)
            })
            list.addView(TextView(activity).apply { text = steps(permission) })
            // Android 13+ greys out notification access for sideloaded apps until this is allowed.
            if (permission == MissingPermission.NOTIFICATION_ACCESS && Build.VERSION.SDK_INT >= 33) {
                list.addView(link("Mở Thông tin ứng dụng") { openAppDetails() })
            }
            list.addView(link("Mở cài đặt") { request(permission) })
        }
        list.addView(TextView(activity).apply {
            text = "Máy Xiaomi, Oppo, Vivo: bật thêm \"Tự khởi chạy\" (Autostart) cho NestWorth. " +
                "App không kiểm tra được mục này."
            textSize = 12f
            setPadding(0, pad / 2, 0, 0)
        })
        return ScrollView(activity).apply { addView(list) }
    }

    /** Closes the guide before leaving, so it is rebuilt with what is still missing on return. */
    private fun link(label: String, open: () -> Unit) = Button(activity).apply {
        text = label
        setOnClickListener {
            fixing = true
            dialog?.dismiss()
            open()
        }
    }

    private fun steps(permission: MissingPermission): String = when (permission) {
        MissingPermission.NOTIFICATION_ACCESS -> buildString {
            if (Build.VERSION.SDK_INT >= 33) {
                append("Nếu công tắc bị làm mờ: mở Thông tin ứng dụng → ⋮ → Cho phép cài đặt bị hạn chế.\n")
            }
            append("Bật quyền đọc thông báo cho NestWorth Bank Sync, rồi bấm Cho phép.")
        }
        MissingPermission.BATTERY ->
            if (AppPermissions.isBackgroundRestricted(activity)) "Vào Pin và chọn Không hạn chế."
            else "Bấm Cho phép để NestWorth được chạy nền."
        MissingPermission.POST_NOTIFICATIONS ->
            "Bấm Cho phép, hoặc bật thông báo cho NestWorth và mục Nhắc cấp quyền."
    }

    @SuppressLint("BatteryLife") // sideloaded app whose core function is a background listener
    private fun request(permission: MissingPermission) {
        when (permission) {
            MissingPermission.NOTIFICATION_ACCESS -> openNotificationAccess()
            MissingPermission.BATTERY ->
                if (AppPermissions.isBackgroundRestricted(activity)) {
                    openAppDetails()
                } else {
                    open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri()))
                }
            MissingPermission.POST_NOTIFICATIONS -> requestPostNotifications()
        }
    }

    /** Android 11+ can open NestWorth's own switch; older versions only have the list of all apps. */
    private fun openNotificationAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            val component = ComponentName(activity, BankNotificationListener::class.java).flattenToString()
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component)
            if (open(detail)) return
        }
        open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun requestPostNotifications() {
        if (Build.VERSION.SDK_INT >= 33) {
            val name = Manifest.permission.POST_NOTIFICATIONS
            val denied = ContextCompat.checkSelfPermission(activity, name) != PackageManager.PERMISSION_GRANTED
            // After a permanent denial Android no longer shows the prompt: fall through to Settings.
            val canAsk = !store.askedPostNotifications ||
                ActivityCompat.shouldShowRequestPermissionRationale(activity, name)
            if (denied && canAsk) {
                store.askedPostNotifications = true
                requestPost.launch(name)
                return
            }
        }
        open(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName)
        )
    }

    private fun packageUri() = Uri.parse("package:${activity.packageName}")

    private fun openAppDetails() {
        open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri()))
    }

    private fun open(intent: Intent): Boolean =
        try {
            activity.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            Log.w("NestWorthPermission", "No settings screen for ${intent.action}", e)
            false
        }
}
