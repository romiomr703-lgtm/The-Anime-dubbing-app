package com.example

import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.CreateEpisodeRequest
import com.example.backend.CreateSeasonRequest
import com.example.backend.CreateSeriesRequest
import com.example.backend.UpdateEpisodeRequest
import com.example.backend.UpdateSeasonRequest
import com.example.backend.UpdateSeriesRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.local.EpisodeEntity
import com.example.data.local.SeasonEntity
import com.example.data.local.SeasonWithEpisodes
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.model.DubbingStatus
import com.example.data.series.SeriesOrganizationEngine
import com.example.data.series.SeriesValidationEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesManagerOrganizationTest {

    private fun sampleEpisode(
        id: Long,
        seasonId: Long = 10L,
        episodeNumber: Int = 1,
        title: String = "Pilot",
        description: String = "",
        videoUri: String? = null,
        originalStorageUrl: String? = null,
        dubbingStatus: DubbingStatus = DubbingStatus.LOCAL_IMPORTED,
        dubbedVideoUri: String? = null,
        dubbedStorageUrl: String? = null,
        dubbedSavedPermanently: Boolean = false
    ) = EpisodeEntity(
        id = id,
        seasonId = seasonId,
        episodeNumber = episodeNumber,
        title = title,
        description = description,
        videoUri = videoUri,
        originalStorageUrl = originalStorageUrl,
        sourceLanguageCode = "ja",
        targetLanguageCode = "en",
        dubbingStatus = dubbingStatus.name,
        dubbedVideoUri = dubbedVideoUri,
        dubbedStorageUrl = dubbedStorageUrl,
        dubbedSavedPermanently = dubbedSavedPermanently
    )

    @Test
    fun `series season and episode validation enforces rules and trims cleanly`() {
        assertTrue(SeriesValidationEngine.validateSeriesTitle("   ").isFailure)
        assertEquals(
            "Cyber Blade Chronicles",
            SeriesValidationEngine.validateSeriesTitle("  Cyber   Blade  Chronicles  ").getOrNull()
        )
        assertEquals(
            "Season 3",
            SeriesValidationEngine.validateSeasonTitle("   ", 3).getOrNull()
        )
        assertTrue(SeriesValidationEngine.validateEpisode(0, "Pilot", "").isFailure)
        val validEp = SeriesValidationEngine.validateEpisode(2, "   ", "  Opening arc  ").getOrThrow()
        assertEquals(2, validEp.episodeNumber)
        assertEquals("Episode 2", validEp.title)
        assertEquals("Opening arc", validEp.description)
    }

    @Test
    fun `episode dubbed playback guard requires verified permanent dubbed record`() {
        val originalOnly = sampleEpisode(
            id = 1L,
            videoUri = "content://media/video/101",
            dubbingStatus = DubbingStatus.LOCAL_IMPORTED
        )
        assertTrue(SeriesValidationEngine.hasPlayableOriginalVideo(originalOnly))
        assertEquals("content://media/video/101", SeriesValidationEngine.resolvePlayableOriginalSource(originalOnly))
        assertFalse(SeriesValidationEngine.hasPlayableDubbedVideo(originalOnly))
        assertNull(SeriesValidationEngine.resolvePlayableDubbedSource(originalOnly))

        val unverifiedCompleted = sampleEpisode(
            id = 2L,
            dubbingStatus = DubbingStatus.COMPLETED,
            dubbedStorageUrl = "https://cdn.example.com/ep2_dubbed.mp4",
            dubbedSavedPermanently = false
        )
        assertFalse(SeriesValidationEngine.hasPlayableDubbedVideo(unverifiedCompleted))

        val verifiedDubbed = sampleEpisode(
            id = 3L,
            videoUri = "content://media/video/103",
            dubbingStatus = DubbingStatus.COMPLETED,
            dubbedStorageUrl = "https://cdn.example.com/ep3_dubbed.mp4",
            dubbedSavedPermanently = true
        )
        assertTrue(SeriesValidationEngine.hasPlayableDubbedVideo(verifiedDubbed))
        assertEquals(
            "https://cdn.example.com/ep3_dubbed.mp4",
            SeriesValidationEngine.resolvePlayableDubbedSource(verifiedDubbed)
        )
    }

    @Test
    fun `organization engine sorts seasons and episodes and filters across hierarchy`() {
        val series1 = SeriesWithSeasons(
            series = SeriesEntity(
                id = 1L,
                title = "Neon Ronin",
                description = "Tokyo cyberpunk anime",
                defaultSourceLanguage = "ja",
                defaultTargetLanguage = "en"
            ),
            seasons = listOf(
                SeasonWithEpisodes(
                    season = SeasonEntity(id = 20L, seriesId = 1L, seasonNumber = 2, title = "Kyoto Arc"),
                    episodes = listOf(
                        sampleEpisode(id = 202L, seasonId = 20L, episodeNumber = 3, title = "Shrine Duel"),
                        sampleEpisode(id = 201L, seasonId = 20L, episodeNumber = 1, title = "Arrival", videoUri = "content://ep1")
                    )
                ),
                SeasonWithEpisodes(
                    season = SeasonEntity(id = 10L, seriesId = 1L, seasonNumber = 1, title = "Season 1"),
                    episodes = listOf(
                        sampleEpisode(
                            id = 101L,
                            seasonId = 10L,
                            episodeNumber = 1,
                            title = "Awakening",
                            videoUri = "content://s1e1",
                            dubbingStatus = DubbingStatus.COMPLETED,
                            dubbedStorageUrl = "https://cdn.example.com/s1e1_en.mp4",
                            dubbedSavedPermanently = true
                        )
                    )
                )
            )
        )

        val series2 = SeriesWithSeasons(
            series = SeriesEntity(
                id = 2L,
                title = "Alpine Documentary",
                description = "Mountain rescue stories",
                defaultSourceLanguage = "de",
                defaultTargetLanguage = "fr"
            ),
            seasons = emptyList()
        )

        val sorted = SeriesOrganizationEngine.sortedSeasons(series1)
        assertEquals(listOf(1, 2), sorted.map { it.season.seasonNumber })
        assertEquals(listOf(1, 3), sorted[1].episodes.map { it.episodeNumber })

        val stats = SeriesOrganizationEngine.seriesStats(series1)
        assertEquals(2, stats.seasonCount)
        assertEquals(3, stats.episodeCount)
        assertEquals(2, stats.attachedVideoCount)
        assertEquals(1, stats.completedDubbedCount)

        assertEquals(listOf(1L), SeriesOrganizationEngine.filterSeries(listOf(series1, series2), "Shrine Duel").map { it.series.id })
        assertEquals(listOf(1L), SeriesOrganizationEngine.filterSeries(listOf(series1, series2), "Kyoto").map { it.series.id })
        assertEquals(listOf(2L), SeriesOrganizationEngine.filterSeries(listOf(series1, series2), "French").map { it.series.id })
    }

    @Test
    fun `unconfigured backend validates series inputs and honestly reports NotConnected`() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        val blankSeries = backend.createRemoteSeries(CreateSeriesRequest(title = "   "))
        assertTrue(blankSeries is BackendResult.ValidationError)

        val tooLongEpisode = backend.createRemoteEpisode(
            seasonId = "s1",
            request = CreateEpisodeRequest(
                episodeNumber = 1,
                title = "Movie Special",
                durationSeconds = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS + 1L
            )
        )
        assertTrue(tooLongEpisode is BackendResult.ValidationError)

        assertTrue(backend.syncSeriesCatalog() is BackendResult.NotConnected)
        assertTrue(backend.createRemoteSeries(CreateSeriesRequest(title = "Valid Show")) is BackendResult.NotConnected)
        assertTrue(backend.updateRemoteSeries("ser_1", UpdateSeriesRequest(title = "Renamed")) is BackendResult.NotConnected)
        assertTrue(backend.deleteRemoteSeries("ser_1") is BackendResult.NotConnected)
        assertTrue(backend.createRemoteSeason("ser_1", CreateSeasonRequest(1, "Season 1")) is BackendResult.NotConnected)
        assertTrue(backend.updateRemoteSeason("sea_1", UpdateSeasonRequest("Arc 1")) is BackendResult.NotConnected)
        assertTrue(backend.deleteRemoteSeason("sea_1") is BackendResult.NotConnected)
        assertTrue(backend.createRemoteEpisode("sea_1", CreateEpisodeRequest(1, "Ep 1")) is BackendResult.NotConnected)
        assertTrue(backend.updateRemoteEpisode("ep_1", UpdateEpisodeRequest(episodeNumber = 1, title = "Ep 1 Revised")) is BackendResult.NotConnected)
        assertTrue(backend.deleteRemoteEpisode("ep_1") is BackendResult.NotConnected)
    }
}
