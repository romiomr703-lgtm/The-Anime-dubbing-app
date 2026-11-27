package com.example

import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.InitResumableUploadRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.backend.upload.ResumableUploadPlan
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoDurationAndUploadPlanTest {

    @Test
    fun `accepts videos up to and including exactly 21600 seconds (6 hours)`() {
        assertNull(BackendValidationLimits.validateDurationSeconds(1L))
        assertNull(BackendValidationLimits.validateDurationSeconds(10_800L)) // 3 hours must pass
        assertNull(BackendValidationLimits.validateDurationSeconds(14_400L)) // 4 hours must pass
        assertNull(BackendValidationLimits.validateDurationSeconds(21_599L))
        assertNull(BackendValidationLimits.validateDurationSeconds(21_600L)) // Exact 6-hour boundary
    }

    @Test
    fun `rejects videos exceeding 21600 seconds`() {
        val error = BackendValidationLimits.validateDurationSeconds(21_601L)
        assertNotNull(error)
        assertTrue(error!!.contains("21600"))
    }

    @Test
    fun `backend upload validation rejects over 6 hours and reports NotConnected for valid videos`() = runTest {
        val backend = UnconfiguredDubbingBackend()

        val tooLong = backend.initResumableUpload(
            InitResumableUploadRequest(
                fileName = "long_film.mp4",
                fileSizeBytes = 500_000_000L,
                durationSeconds = 21_601L,
                chunkSizeBytes = 16L * 1024L * 1024L,
                mimeType = "video/mp4"
            )
        )
        assertTrue(tooLong is BackendResult.ValidationError)

        val validFourHour = backend.initResumableUpload(
            InitResumableUploadRequest(
                fileName = "anime_marathon.mp4",
                fileSizeBytes = 2_000_000_000L,
                durationSeconds = 14_400L,
                chunkSizeBytes = 16L * 1024L * 1024L,
                mimeType = "video/mp4"
            )
        )
        assertTrue(validFourHour is BackendResult.NotConnected)
    }

    @Test
    fun `computes accurate RFC Content-Range headers for resumable chunks`() {
        val chunkSize = 16L * 1024L * 1024L
        val totalSize = (chunkSize * 2) + 5_000L
        val plan = ResumableUploadPlan(
            contentUri = "content://media/external/video/media/42",
            fileName = "episode_01.mp4",
            mimeType = "video/mp4",
            fileSizeBytes = totalSize,
            durationSeconds = 1_440L,
            chunkSizeBytes = chunkSize,
            totalChunks = 3
        )

        val first = plan.buildChunkRange(0)
        assertEquals("bytes 0-${chunkSize - 1}/$totalSize", first.contentRangeHeader)

        val last = plan.buildChunkRange(2)
        assertEquals("bytes ${chunkSize * 2}-${totalSize - 1}/$totalSize", last.contentRangeHeader)
        assertEquals(5_000L, last.sizeBytes)
    }
}
