package dev.ducpham.nestworth.update

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The install handed to the system whose outcome the user has not seen yet. Kept on disk because the result
 * can arrive while the app is in the background or after its process was killed.
 */
class UpdateAttemptStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("nestworth_update_attempt", Context.MODE_PRIVATE)

    data class Attempt(
        val sessionId: Int,
        val versionCode: Int,
        val failure: Int?,
        val detail: String?,
        val noResponseReported: Boolean,
    ) {
        /** False once "no response" was shown, until the system does report a failure. */
        val needsReport: Boolean get() = failure != null || !noResponseReported
    }

    val attempt: Attempt?
        get() = if (!prefs.contains(SESSION)) null else Attempt(
            sessionId = prefs.getInt(SESSION, 0),
            versionCode = prefs.getInt(VERSION, 0),
            failure = if (prefs.contains(FAILURE)) prefs.getInt(FAILURE, 0) else null,
            detail = prefs.getString(DETAIL, null),
            noResponseReported = prefs.getBoolean(NO_RESPONSE_REPORTED, false),
        )

    fun start(sessionId: Int, versionCode: Int) {
        prefs.edit().clear().putInt(SESSION, sessionId).putInt(VERSION, versionCode).commit()
        changed()
    }

    /** Ignored when [sessionId] is not the current attempt (an older session, or one already reported). */
    fun fail(sessionId: Int, status: Int, detail: String?) {
        if (!prefs.contains(SESSION) || prefs.getInt(SESSION, 0) != sessionId) return
        prefs.edit().putInt(FAILURE, status).putString(DETAIL, detail).commit()
        changed()
    }

    fun markNoResponseReported() {
        prefs.edit().putBoolean(NO_RESPONSE_REPORTED, true).commit()
    }

    fun clear() {
        prefs.edit().clear().commit()
    }

    private fun changed() = _changes.update { it + 1 }

    companion object {
        private const val SESSION = "session"
        private const val VERSION = "version"
        private const val NO_RESPONSE_REPORTED = "noResponseReported"
        private const val FAILURE = "failure"
        private const val DETAIL = "detail"
        private val _changes = MutableStateFlow(0)
        /** Changes whenever an attempt starts or fails, so a visible activity can react at once. */
        val changes: StateFlow<Int> = _changes.asStateFlow()
    }
}
