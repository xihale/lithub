package com.lithub.android.core.model

import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class SavedInboxFilter(
    val id: Long = 0L,
    val name: String,
    val baseFilterKey: String = DEFAULT_BASE_FILTER_KEY,
    val repoFullName: String? = null,
    val reason: NotificationReason? = null,
    val searchQuery: String = "",
    val sortOrder: Int = 0,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L,
) {
    companion object {
        const val MAX_NAME_LENGTH = 40
        const val DEFAULT_BASE_FILTER_KEY = "ALL"

        fun normalizeName(raw: String): String = raw.trim()

        fun normalizeBaseFilterKey(raw: String): String =
            raw.trim().uppercase(Locale.ROOT).ifEmpty { DEFAULT_BASE_FILTER_KEY }

        fun normalizeRepoFullName(raw: String?): String? = raw?.trim()?.takeIf(String::isNotBlank)

        fun normalizeSearchQuery(raw: String): String = raw.trim()

        fun hasActiveCriteria(
            baseFilterKey: String,
            repoFullName: String?,
            reason: NotificationReason?,
            searchQuery: String,
        ): Boolean =
            normalizeBaseFilterKey(baseFilterKey) != DEFAULT_BASE_FILTER_KEY ||
                normalizeRepoFullName(repoFullName) != null ||
                reason != null ||
                normalizeSearchQuery(searchQuery).isNotEmpty()
    }
}

sealed interface InboxFilterSelection {
    data class BuiltIn(
        val filterKey: String,
    ) : InboxFilterSelection

    data class Preset(
        val presetId: Long,
    ) : InboxFilterSelection

    fun toStorageValue(): String =
        when (this) {
            is BuiltIn -> "$BUILTIN_PREFIX${SavedInboxFilter.normalizeBaseFilterKey(filterKey)}"
            is Preset -> "$PRESET_PREFIX$presetId"
        }

    companion object {
        private const val BUILTIN_PREFIX = "BUILTIN:"
        private const val PRESET_PREFIX = "PRESET:"

        fun fromStorageValue(raw: String?): InboxFilterSelection? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            return when {
                trimmed.startsWith(PRESET_PREFIX) -> {
                    trimmed
                        .removePrefix(PRESET_PREFIX)
                        .toLongOrNull()
                        ?.takeIf { it > 0L }
                        ?.let(::Preset)
                }
                trimmed.startsWith(BUILTIN_PREFIX) -> {
                    trimmed
                        .removePrefix(BUILTIN_PREFIX)
                        .trim()
                        .takeIf(String::isNotBlank)
                        ?.uppercase(Locale.ROOT)
                        ?.let(::BuiltIn)
                }
                else -> BuiltIn(trimmed.uppercase(Locale.ROOT))
            }
        }
    }
}
