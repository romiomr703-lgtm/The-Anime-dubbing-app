package com.example.data.library

import com.example.data.local.LibraryVideoEntity
import com.example.data.model.DubbingStatus
import com.example.data.model.StudioCatalog
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class LibraryStatusFilter(val label: String) {
    ALL("All"),
    COMPLETED("Completed"),
    IN_PROGRESS("In Progress"),
    LOCAL_IMPORTS("Local Imports")
}

enum class LibrarySortOption(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First"),
    TITLE_AZ("Title (A–Z)"),
    LONGEST_DURATION("Longest Duration"),
    TARGET_LANGUAGE("Target Language")
}

enum class LibraryGroupBy(val label: String) {
    DATE("By Date"),
    LANGUAGE("By Language"),
    NONE("All Videos")
}

data class LibraryVideoSection(
    val key: String,
    val header: String,
    val subtitle: String,
    val videos: List<LibraryVideoEntity>
)

/**
 * Authoritative validation rules for Part 3 persistent video library:
 * - Never marks a video as COMPLETED unless saved permanently in persistent storage.
 * - Validates user rename inputs cleanly.
 */
object LibraryPersistenceValidator {

    const val MAX_TITLE_LENGTH: Int = 120

    fun isVerifiedCompleted(video: LibraryVideoEntity): Boolean {
        val status = runCatching { DubbingStatus.valueOf(video.dubbingStatus) }
            .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
        if (status != DubbingStatus.COMPLETED) return false
        return video.isSavedPermanently && (
            !video.remoteStorageUrl.isNullOrBlank() || video.localUri.isNotBlank()
        )
    }

    fun canMarkAsCompleted(
        remoteStorageUrl: String?,
        localUri: String?,
        isSavedPermanently: Boolean
    ): Boolean {
        if (!isSavedPermanently) return false
        return !remoteStorageUrl.isNullOrBlank() || !localUri.isNullOrBlank()
    }

    fun validateRenameTitle(rawTitle: String): Result<String> {
        val trimmed = rawTitle.trim().replace(Regex("\\s+"), " ")
        return when {
            trimmed.isBlank() -> Result.failure(
                IllegalArgumentException("Video title cannot be empty.")
            )
            trimmed.length > MAX_TITLE_LENGTH -> Result.failure(
                IllegalArgumentException("Video title cannot exceed $MAX_TITLE_LENGTH characters.")
            )
            else -> Result.success(trimmed)
        }
    }

    fun sanitizeMp4FileName(title: String): String {
        val cleaned = title.trim()
            .replace(Regex("\\.\\.+"), "_")
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .replace(Regex("\\s+"), "_")
            .replace(Regex("_+"), "_")
            .trim('_', '.')
            .take(80)
            .ifBlank { "ai_dub_studio_video" }
        return if (cleaned.endsWith(".mp4", ignoreCase = true)) cleaned else "$cleaned.mp4"
    }
}

/**
 * Deterministic search, status/language filtering, sorting, and Date / Language grouping engine
 * for My Library.
 */
object LibraryOrganizationEngine {

    fun availableTargetLanguageCodes(videos: List<LibraryVideoEntity>): List<String> =
        videos.map { it.targetLanguageCode.lowercase(Locale.US) }
            .filter { it.isNotBlank() }
            .distinct()
            .sortedBy { StudioCatalog.findLanguageByCode(it).name }

    fun organize(
        videos: List<LibraryVideoEntity>,
        searchQuery: String,
        statusFilter: LibraryStatusFilter,
        languageFilterCode: String?,
        sortOption: LibrarySortOption,
        groupBy: LibraryGroupBy,
        nowEpochMs: Long = System.currentTimeMillis()
    ): List<LibraryVideoSection> {
        val query = searchQuery.trim().lowercase(Locale.US)

        val filtered = videos.filter { video ->
            val status = runCatching { DubbingStatus.valueOf(video.dubbingStatus) }
                .getOrDefault(DubbingStatus.LOCAL_IMPORTED)

            val matchesStatus = when (statusFilter) {
                LibraryStatusFilter.ALL -> true
                LibraryStatusFilter.COMPLETED -> LibraryPersistenceValidator.isVerifiedCompleted(video)
                LibraryStatusFilter.IN_PROGRESS -> status in setOf(
                    DubbingStatus.PENDING_BACKEND,
                    DubbingStatus.UPLOADING,
                    DubbingStatus.EXTRACTING_AUDIO,
                    DubbingStatus.TRANSCRIBING,
                    DubbingStatus.TRANSLATING,
                    DubbingStatus.SYNTHESIZING,
                    DubbingStatus.SYNCING,
                    DubbingStatus.RENDERING,
                    DubbingStatus.FAILED
                )
                LibraryStatusFilter.LOCAL_IMPORTS -> status == DubbingStatus.LOCAL_IMPORTED
            }

            val matchesLang = if (languageFilterCode.isNullOrBlank()) {
                true
            } else {
                video.targetLanguageCode.equals(languageFilterCode, ignoreCase = true) ||
                    video.sourceLanguageCode.equals(languageFilterCode, ignoreCase = true)
            }

            val matchesSearch = if (query.isEmpty()) {
                true
            } else {
                val srcName = if (video.autoDetectSource) {
                    "auto detect"
                } else {
                    StudioCatalog.findLanguageByCode(video.sourceLanguageCode).name
                }
                val tgtName = StudioCatalog.findLanguageByCode(video.targetLanguageCode).name
                video.title.lowercase(Locale.US).contains(query) ||
                    srcName.lowercase(Locale.US).contains(query) ||
                    tgtName.lowercase(Locale.US).contains(query) ||
                    video.sourceLanguageCode.lowercase(Locale.US).contains(query) ||
                    video.targetLanguageCode.lowercase(Locale.US).contains(query) ||
                    status.label.lowercase(Locale.US).contains(query) ||
                    video.storageProvider.lowercase(Locale.US).contains(query)
            }

            matchesStatus && matchesLang && matchesSearch
        }

        if (filtered.isEmpty()) return emptyList()

        val sorted = when (sortOption) {
            LibrarySortOption.NEWEST_FIRST -> filtered.sortedByDescending { it.createdAt }
            LibrarySortOption.OLDEST_FIRST -> filtered.sortedBy { it.createdAt }
            LibrarySortOption.TITLE_AZ -> filtered.sortedBy { it.title.lowercase(Locale.US) }
            LibrarySortOption.LONGEST_DURATION -> filtered.sortedByDescending { it.durationSeconds }
            LibrarySortOption.TARGET_LANGUAGE -> filtered.sortedWith(
                compareBy<LibraryVideoEntity> {
                    StudioCatalog.findLanguageByCode(it.targetLanguageCode).name.lowercase(Locale.US)
                }.thenByDescending { it.createdAt }
            )
        }

        return when (groupBy) {
            LibraryGroupBy.NONE -> listOf(
                LibraryVideoSection(
                    key = "all",
                    header = "All Videos",
                    subtitle = "${sorted.size} video${if (sorted.size == 1) "" else "s"}",
                    videos = sorted
                )
            )

            LibraryGroupBy.DATE -> groupByDate(sorted, nowEpochMs)
            LibraryGroupBy.LANGUAGE -> groupByTargetLanguage(sorted)
        }
    }

    private fun groupByDate(
        sortedVideos: List<LibraryVideoEntity>,
        nowEpochMs: Long
    ): List<LibraryVideoSection> {
        val todayStart = startOfDayEpochMs(nowEpochMs)
        val yesterdayStart = todayStart - MILLIS_PER_DAY
        val weekStart = todayStart - (6L * MILLIS_PER_DAY)
        val monthFormat = SimpleDateFormat("MMMM yyyy", Locale.US)

        val buckets = linkedMapOf<String, Pair<String, MutableList<LibraryVideoEntity>>>()

        for (video in sortedVideos) {
            val ts = video.createdAt
            val (bucketKey, bucketLabel) = when {
                ts >= todayStart -> "today" to "Today"
                ts >= yesterdayStart -> "yesterday" to "Yesterday"
                ts >= weekStart -> "last_7_days" to "Last 7 Days"
                else -> {
                    val label = monthFormat.format(Date(ts))
                    "month_$label" to label
                }
            }
            val entry = buckets.getOrPut(bucketKey) { bucketLabel to mutableListOf() }
            entry.second.add(video)
        }

        return buckets.entries.map { (key, value) ->
            val (label, list) = value
            val completedCount = list.count { LibraryPersistenceValidator.isVerifiedCompleted(it) }
            val sub = if (completedCount > 0) {
                "${list.size} video${if (list.size == 1) "" else "s"} • $completedCount completed"
            } else {
                "${list.size} video${if (list.size == 1) "" else "s"}"
            }
            LibraryVideoSection(
                key = key,
                header = label,
                subtitle = sub,
                videos = list
            )
        }
    }

    private fun groupByTargetLanguage(
        sortedVideos: List<LibraryVideoEntity>
    ): List<LibraryVideoSection> {
        val buckets = linkedMapOf<String, MutableList<LibraryVideoEntity>>()
        for (video in sortedVideos) {
            val code = video.targetLanguageCode.lowercase(Locale.US).ifBlank { "unknown" }
            buckets.getOrPut(code) { mutableListOf() }.add(video)
        }
        return buckets.entries.map { (code, list) ->
            val lang = StudioCatalog.findLanguageByCode(code)
            val label = if (lang.nativeName.isNotBlank() && lang.nativeName != lang.name) {
                "${lang.name} (${lang.nativeName})"
            } else {
                lang.name
            }
            val completedCount = list.count { LibraryPersistenceValidator.isVerifiedCompleted(it) }
            val sub = if (completedCount > 0) {
                "${list.size} video${if (list.size == 1) "" else "s"} • $completedCount completed"
            } else {
                "${list.size} video${if (list.size == 1) "" else "s"}"
            }
            LibraryVideoSection(
                key = "lang_$code",
                header = label,
                subtitle = sub,
                videos = list
            )
        }
    }

    private fun startOfDayEpochMs(epochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
}
