package com.kuswa.clashtimer.core

/**
 * Fast pre-check before invoking the full JSON parser on arbitrary clipboard text.
 * Rejects plain text, URLs, or unrelated JSON snippets in O(1) prefix + substring checks.
 */
object SyncPrecheck {
    private const val MAX_PREFIX_SCAN = 4096

    fun looksLikeVillageExport(text: String?): Boolean {
        if (text.isNullOrBlank()) return false
        val trimmed = text.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return false
        val head = if (trimmed.length > MAX_PREFIX_SCAN) trimmed.substring(0, MAX_PREFIX_SCAN) else trimmed
        return head.contains("\"tag\"") && head.contains("\"timestamp\"")
    }
}
