package dev.ducpham.nestworth.data

import android.content.Context

/**
 * Package names (only names, never content) of apps that posted notifications, so the user can confirm the
 * real package of a bank app. Capped to keep it small.
 */
class SeenPackages(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("nestworth_seen", Context.MODE_PRIVATE)

    fun record(pkg: String) {
        val current = prefs.getStringSet(KEY, emptySet()).orEmpty()
        if (pkg in current || current.size >= MAX) return
        prefs.edit().putStringSet(KEY, current + pkg).apply()
    }

    fun all(): List<String> = prefs.getStringSet(KEY, emptySet()).orEmpty().sorted()

    private companion object {
        const val KEY = "packages"
        const val MAX = 300
    }
}
