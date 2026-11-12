package com.group12.vela.core

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Small in-app log shown in Developer options > Log. Everything also goes to Logcat under the
 * tag "Vela", so it can be read in Android Studio too.
 */
object EventLog {
    data class Entry(val timeMs: Long, val tag: String, val message: String)

    private const val MAX_ENTRIES = 400

    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    fun add(tag: String, message: String) {
        Log.d("Vela", "[$tag] $message")
        val entry = Entry(System.currentTimeMillis(), tag, message)
        _entries.update { old -> (old + entry).takeLast(MAX_ENTRIES) }
    }

    fun clear() {
        _entries.value = emptyList()
    }
}
