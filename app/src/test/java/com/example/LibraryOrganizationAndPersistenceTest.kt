package com.example

import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.SaveCompletedVideoRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.library.LibraryGroupBy
import com.example.data.library.LibraryOrganizationEngine
import com.example.data.library.LibraryPersistenceValidator
import com.example.data.library.LibrarySortOption
import com.example.data.library.LibraryStatusFilter
import com.example.data.local.LibraryVideoEntity
import com.example.data.model.DubbingStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LibraryOrganizationAndPersistenceTest {

    private fun sampleVideo(
        id: Long,
        title: String,
        durationSeconds: Long = 180L,
        sourceLang: String = "ja",
        targetLang: String = "en",
        status: DubbingStatus = DubbingStatus.COMPLETED,
        isSavedPermanently: Boolean = true,
        remoteStorageUrl: String? = "https://storage.example.com/private/$id.mp4",
        localUri: String = "",
        createdAt: Long = System.currentTimeMillis()
    ): LibraryVideoEntity = LibraryVideoEntity(
        id = id,
        title = title,
        localUri = localUri,
        durationSeconds = durationSeconds,
        sourceLanguageCode = sourceLang,
        autoDetectSource = false,
        targetLanguageCode = targetLang,
        dubbingStatus = status.name,
        remoteAssetId = if (remoteStorageUrl != null) "asset_$id" else null,
        remoteStorageUrl = remoteStorageUrl,
        storageProvider = if (remoteStorageUrl != null) "Cloud Object Storage" else "Local Device",
        isSavedPermanently = isSavedPermanently,
        createdAt = createdAt,
        updatedAt = createdAt
    )

    @Test
    fun completedStatusRequiresVerifiedPermanentStorage() {
        val verifiedCloud = sampleVideo(
            id = 1L,
            title = "Episode 1 Dubbed",
            status = DubbingStatus.COMPLETED,
            isSavedPermanently = true,
            remoteStorageUrl = "https://cdn.example.com/ep1.mp4"
        )
        val unverifiedNotSaved = sampleVideo(
            id = 2L,
            title = "Unsaved Render",
            status = DubbingStatus.COMPLETED,
            isSavedPermanently = false,
            remoteStorageUrl = "https://cdn.example.com/ep2.mp4"
        )
        val missingUrlAndUri = sampleVideo(
            id = 3L,
            title = "Missing Media Pointer",
            status = DubbingStatus.COMPLETED,
            isSavedPermanently = true,
            remoteStorageUrl = null,
            localUri = ""
        )

        assertTrue(LibraryPersistenceValidator.isVerifiedCompleted(verifiedCloud))
        assertFalse(LibraryPersistenceValidator.isVerifiedCompleted(unverifiedNotSaved))
        assertFalse(LibraryPersistenceValidator.isVerifiedCompleted(missingUrlAndUri))
    }

    @Test
    fun renameValidationRejectsBlankAndOversizedTitlesAndSanitizesMp4FileName() {
        assertTrue(LibraryPersistenceValidator.validateRenameTitle("   ").isFailure)
        assertTrue(LibraryPersistenceValidator.validateRenameTitle("a".repeat(121)).isFailure)
        assertEquals(
            "Episode 04 — Spanish Master",
            LibraryPersistenceValidator.validateRenameTitle("  Episode 04   —  Spanish Master  ").getOrNull()
        )
        assertEquals(
            "Anime_Ep_1_ES.mp4",
            LibraryPersistenceValidator.sanitizeMp4FileName("Anime: Ep 1 / ES")
        )
        assertEquals(
            "master_cut.mp4",
            LibraryPersistenceValidator.sanitizeMp4FileName("master_cut.mp4")
        )
        assertEquals(
            "etc_passwd.mp4",
            LibraryPersistenceValidator.sanitizeMp4FileName("../../etc/passwd")
        )
        assertEquals(
            "ai_dub_studio_video.mp4",
            LibraryPersistenceValidator.sanitizeMp4FileName("....")
        )
    }

    @Test
    fun organizeGroupsByDateAndLanguageWithSearchAndSorting() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 22, 15, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val nowMs = nowCal.timeInMillis
        val oneDayMs = 24L * 60L * 60L * 1000L

        val todayEs = sampleVideo(
            id = 1L,
            title = "Samurai Ep 1",
            durationSeconds = 1_440L,
            sourceLang = "ja",
            targetLang = "es",
            createdAt = nowMs - 1_000L
        )
        val yesterdayJa = sampleVideo(
            id = 2L,
            title = "Cyber City Trailer",
            durationSeconds = 180L,
            sourceLang = "en",
            targetLang = "ja",
            createdAt = nowMs - oneDayMs
        )
        val olderEs = sampleVideo(
            id = 3L,
            title = "Archive Documentary",
            durationSeconds = 5_400L,
            sourceLang = "en",
            targetLang = "es",
            createdAt = nowMs - (40L * oneDayMs)
        )
        val localDraft = sampleVideo(
            id = 4L,
            title = "Unfinished Import",
            durationSeconds = 90L,
            sourceLang = "ko",
            targetLang = "en",
            status = DubbingStatus.LOCAL_IMPORTED,
            isSavedPermanently = false,
            remoteStorageUrl = null,
            localUri = "content://media/video/4",
            createdAt = nowMs
        )

        val all = listOf(todayEs, yesterdayJa, olderEs, localDraft)

        // Completed filter must exclude LOCAL_IMPORTED
        val byDate = LibraryOrganizationEngine.organize(
            videos = all,
            searchQuery = "",
            statusFilter = LibraryStatusFilter.COMPLETED,
            languageFilterCode = null,
            sortOption = LibrarySortOption.NEWEST_FIRST,
            groupBy = LibraryGroupBy.DATE,
            nowEpochMs = nowMs
        )
        assertEquals(listOf("Today", "Yesterday", "October 2026"), byDate.map { it.header })
        assertEquals(3, byDate.sumOf { it.videos.size })

        // Group by target language + sort by longest duration
        val byLanguage = LibraryOrganizationEngine.organize(
            videos = all,
            searchQuery = "",
            statusFilter = LibraryStatusFilter.COMPLETED,
            languageFilterCode = null,
            sortOption = LibrarySortOption.LONGEST_DURATION,
            groupBy = LibraryGroupBy.LANGUAGE,
            nowEpochMs = nowMs
        )
        val spanishSection = byLanguage.first { it.key == "lang_es" }
        assertEquals("Spanish (Español)", spanishSection.header)
        assertEquals(listOf(3L, 1L), spanishSection.videos.map { it.id })

        // Search by language name matches Spanish entries
        val searchSpanish = LibraryOrganizationEngine.organize(
            videos = all,
            searchQuery = "spanish",
            statusFilter = LibraryStatusFilter.ALL,
            languageFilterCode = null,
            sortOption = LibrarySortOption.TITLE_AZ,
            groupBy = LibraryGroupBy.NONE,
            nowEpochMs = nowMs
        )
        assertEquals(1, searchSpanish.size)
        assertEquals(listOf(3L, 1L), searchSpanish.first().videos.map { it.id })
    }

    @Test
    fun unconfiguredBackendValidatesInputsAndNeverSimulatesStorageSavesOrDeletes() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        // Blank storageUrl must fail validation before completion
        val missingUrl = backend.saveCompletedVideo(
            SaveCompletedVideoRequest(
                title = "Ep 1",
                durationSeconds = 120L,
                sourceLanguageCode = "ja",
                targetLanguageCode = "en",
                storageUrl = ""
            )
        )
        assertTrue(missingUrl is BackendResult.ValidationError)

        // Duration over 6h (21,600s) rejected
        val overDuration = backend.saveCompletedVideo(
            SaveCompletedVideoRequest(
                title = "Too Long",
                durationSeconds = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS + 1L,
                sourceLanguageCode = "ja",
                targetLanguageCode = "en",
                storageUrl = "https://storage.example.com/long.mp4"
            )
        )
        assertTrue(overDuration is BackendResult.ValidationError)

        // Valid request with no backend returns honest NotConnected (never fakes save)
        val notConnectedSave = backend.saveCompletedVideo(
            SaveCompletedVideoRequest(
                title = "Ep 1 Dubbed",
                durationSeconds = 300L,
                sourceLanguageCode = "ja",
                targetLanguageCode = "en",
                storageUrl = "https://storage.example.com/ep1.mp4"
            )
        )
        assertTrue(notConnectedSave is BackendResult.NotConnected)

        // Blank rename rejected; valid rename reports NotConnected
        assertTrue(backend.renameAsset("asset_1", "   ") is BackendResult.ValidationError)
        assertTrue(backend.renameAsset("asset_1", "New Title") is BackendResult.NotConnected)

        // Listing, download, delete report honest NotConnected
        assertTrue(backend.syncLibrary() is BackendResult.NotConnected)
        assertTrue(backend.getDownloadUrl("asset_1") is BackendResult.NotConnected)
        assertTrue(backend.deleteAsset("asset_1") is BackendResult.NotConnected)
    }
}
