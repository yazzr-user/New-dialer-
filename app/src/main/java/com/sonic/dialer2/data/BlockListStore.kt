package com.sonic.dialer2.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Local offline block list store persisted in SharedPreferences.
 * Used for explicit user-blocked numbers and "Block unknown numbers" toggle.
 */
class BlockListStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _blockedNumbers = MutableStateFlow(loadNumbers())
    val blockedNumbers: StateFlow<Set<String>> = _blockedNumbers.asStateFlow()

    private val _blockUnknown = MutableStateFlow(prefs.getBoolean(KEY_BLOCK_UNKNOWN, false))
    val blockUnknown: StateFlow<Boolean> = _blockUnknown.asStateFlow()

    fun addBlocked(rawNumber: String) {
        val normalized = normalize(rawNumber)
        if (normalized.isEmpty()) return
        val next = _blockedNumbers.value + normalized
        saveNumbers(next)
    }

    fun removeBlocked(rawNumber: String) {
        val normalized = normalize(rawNumber)
        saveNumbers(_blockedNumbers.value - normalized)
    }

    fun setBlockUnknown(enabled: Boolean) {
        _blockUnknown.value = enabled
        prefs.edit().putBoolean(KEY_BLOCK_UNKNOWN, enabled).apply()
    }

    fun isBlocked(rawNumber: String): Boolean {
        val normalized = normalize(rawNumber)
        if (normalized.isEmpty()) return _blockUnknown.value
        return _blockedNumbers.value.any { normalized.endsWith(it) || it.endsWith(normalized) }
    }

    private fun saveNumbers(set: Set<String>) {
        _blockedNumbers.value = set
        runCatching {
            prefs.edit().putString(KEY_BLOCKED_LIST, json.encodeToString(set.toList())).apply()
        }
    }

    private fun loadNumbers(): Set<String> {
        val raw = prefs.getString(KEY_BLOCKED_LIST, null) ?: return emptySet()
        return runCatching { json.decodeFromString<List<String>>(raw).toSet() }.getOrDefault(emptySet())
    }

    companion object {
        private const val PREFS_NAME = "sonic_dialer3_blocklist"
        private const val KEY_BLOCKED_LIST = "blocked_numbers_json"
        private const val KEY_BLOCK_UNKNOWN = "block_unknown"

        fun normalize(number: String): String = number.filter { it.isDigit() || it == '+' }
    }
}
