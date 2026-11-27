package com.example.data.series

import com.example.data.local.EpisodeEntity
import com.example.data.local.SeasonWithEpisodes
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.DubbingStatus
import com.example.data.model.StudioCatalog
import java.util.Locale

data class ValidatedEpisodeFields(
    val episodeNumber: Int,
    val title: String,
    val description: String
)

data class SeriesStats(
    val seasonCount: Int,
    val episodeCount: Int,
    val attachedVideoCount: Int,
    val completedDubbedCount: Int
)

/**
 * Pure validation & media-record guards for Series -> Season -> Episode -> Original Video -> Dubbed Video.
 */
object SeriesValidationEngine {

    const val MAX_SERIES_TITLE_LENGTH: Int = 100
    const val MAX_SEASON_TITLE_LENGTH: Int = 80
    const val MAX_EPISODE_TITLE_LENGTH: Int = 120
    const val MAX_DESCRIPTION_LENGTH: Int = 500

    fun validateSeriesTitle(rawTitle: String): Result<String> {
        val clean = rawTitle.trim().replace(Regex("\\s+"), " ")
        return when {
            clean.isBlank() -> Result.failure(IllegalArgumentException("Series title cannot be empty."))
            clean.length > MAX_SERIES_TITLE_LENGTH -> Result.failure(
                IllegalArgumentException("Series title cannot exceed $MAX_SERIES_TITLE_LENGTH characters.")
            )
            else -> Result.success(clean)
        }
    }

    fun validateSeasonTitle(rawTitle: String, seasonNumber: Int): Result<String> {
        val clean = rawTitle.trim().replace(Regex("\\s+"), " ")
        val fallback = if (clean.isBlank()) "Season ${seasonNumber.coerceAtLeast(1)}" else clean
        return if (fallback.length > MAX_SEASON_TITLE_LENGTH) {
            Result.failure(
                IllegalArgumentException("Season title cannot exceed $MAX_SEASON_TITLE_LENGTH characters.")
            )
        } else {
            Result.success(fallback)
        }
    }

    fun validateEpisode(
        episodeNumber: Int,
        rawTitle: String,
        rawDescription: String
    ): Result<ValidatedEpisodeFields> {
        if (episodeNumber <= 0) {
            return Result.failure(IllegalArgumentException("Episode number must be 1 or greater."))
        }
        val cleanTitle = rawTitle.trim().replace(Regex("\\s+"), " ")
            .ifBlank { "Episode $episodeNumber" }
        if (cleanTitle.length > MAX_EPISODE_TITLE_LENGTH) {
            return Result.failure(
                IllegalArgumentException("Episode title cannot exceed $MAX_EPISODE_TITLE_LENGTH characters.")
            )
        }
        val cleanDesc = rawDescription.trim().take(MAX_DESCRIPTION_LENGTH)
        return Result.success(
            ValidatedEpisodeFields(
                episodeNumber = episodeNumber,
                title = cleanTitle,
                description = cleanDesc
            )
        )
    }

    fun hasPlayableOriginalVideo(episode: EpisodeEntity): Boolean =
        !episode.videoUri.isNullOrBlank() || !episode.originalStorageUrl.isNullOrBlank()

    fun resolvePlayableOriginalSource(episode: EpisodeEntity): String? =
        episode.videoUri?.takeIf { it.isNotBlank() }
            ?: episode.originalStorageUrl?.takeIf { it.isNotBlank() }

    /**
     * An episode's dubbed video is ONLY considered ready/playable when marked COMPLETED
     * AND confirmed saved permanently with an actual dubbed storage URL or local dubbed file.
     */
    fun hasPlayableDubbedVideo(episode: EpisodeEntity): Boolean {
        val status = runCatching { DubbingStatus.valueOf(episode.dubbingStatus) }
            .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
        if (status != DubbingStatus.COMPLETED || !episode.dubbedSavedPermanently) return false
        return !episode.dubbedStorageUrl.isNullOrBlank() || !episode.dubbedVideoUri.isNullOrBlank()
    }

    fun resolvePlayableDubbedSource(episode: EpisodeEntity): String? {
        if (!hasPlayableDubbedVideo(episode)) return null
        return episode.dubbedVideoUri?.takeIf { it.isNotBlank() }
            ?: episode.dubbedStorageUrl?.takeIf { it.isNotBlank() }
    }
}

/**
 * Deterministic search, ordering, and statistics engine for Series -> Season -> Episode.
 */
object SeriesOrganizationEngine {

    fun filterSeries(
        seriesList: List<SeriesWithSeasons>,
        searchQuery: String
    ): List<SeriesWithSeasons> {
        val query = searchQuery.trim().lowercase(Locale.US)
        if (query.isEmpty()) return seriesList

        return seriesList.filter { item ->
            val srcName = StudioCatalog.findLanguageByCode(item.series.defaultSourceLanguage).name
            val tgtName = StudioCatalog.findLanguageByCode(item.series.defaultTargetLanguage).name

            val matchesSeries = item.series.title.lowercase(Locale.US).contains(query) ||
                item.series.description.lowercase(Locale.US).contains(query) ||
                srcName.lowercase(Locale.US).contains(query) ||
                tgtName.lowercase(Locale.US).contains(query)

            val matchesSeasonOrEpisode = item.seasons.any { seasonBlock ->
                seasonBlock.season.title.lowercase(Locale.US).contains(query) ||
                    seasonBlock.episodes.any { ep ->
                        ep.title.lowercase(Locale.US).contains(query) ||
                            ep.description.lowercase(Locale.US).contains(query)
                    }
            }

            matchesSeries || matchesSeasonOrEpisode
        }
    }

    fun sortedSeasons(series: SeriesWithSeasons): List<SeasonWithEpisodes> =
        series.seasons
            .sortedBy { it.season.seasonNumber }
            .map { seasonBlock ->
                seasonBlock.copy(
                    episodes = seasonBlock.episodes.sortedBy { it.episodeNumber }
                )
            }

    fun seriesStats(series: SeriesWithSeasons): SeriesStats {
        val allEpisodes = series.seasons.flatMap { it.episodes }
        return SeriesStats(
            seasonCount = series.seasons.size,
            episodeCount = allEpisodes.size,
            attachedVideoCount = allEpisodes.count { SeriesValidationEngine.hasPlayableOriginalVideo(it) },
            completedDubbedCount = allEpisodes.count { SeriesValidationEngine.hasPlayableDubbedVideo(it) }
        )
    }
}
