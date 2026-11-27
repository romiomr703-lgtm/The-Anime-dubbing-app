package com.example

import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.CompleteUploadRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.backend.upload.ResumableUploadPlan
import com.example.backend.upload.UploadTransferEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumableUploadAndQueueTest {

    @Test
    fun maxVideoDuration_enforcesExactSixHourLimit21600Seconds() {
        assertEquals(21_600L, BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS)
        assertEquals(21_600L, UploadTransferEngine.MAX_VIDEO_DURATION_SECONDS)
        assertNull(BackendValidationLimits.validateDurationSeconds(21_600L))
        assertTrue(BackendValidationLimits.validateDurationSeconds(21_601L) != null)
    }

    @Test
    fun sha256Checksum_isDeterministic64HexCharacters() {
        val digestA = UploadTransferEngine.computeSha256Hex("chunk-payload-1".toByteArray())
        val digestB = UploadTransferEngine.computeSha256Hex("chunk-payload-1".toByteArray())
        val digestC = UploadTransferEngine.computeSha256Hex("chunk-payload-2".toByteArray())
        assertEquals(64, digestA.length)
        assertEquals(digestA, digestB)
        assertTrue(digestA != digestC)
    }

    @Test
    fun confirmedChunkCsv_tracksResumeProgressWithoutRestartingFromZero() {
        val plan = ResumableUploadPlan(
            contentUri = "content://media/video/1",
            fileName = "anime_movie_6h.mp4",
            mimeType = "video/mp4",
            fileSizeBytes = 25L * 1024L * 1024L,
            durationSeconds = 21_600L,
            chunkSizeBytes = 8L * 1024L * 1024L,
            totalChunks = 4
        )
        val csv = UploadTransferEngine.encodeChunkIndicesCsv(setOf(0, 1))
        assertEquals("0,1", csv)
        val parsed = UploadTransferEngine.parseChunkIndicesCsv(csv)
        assertEquals(setOf(0, 1), parsed)
        assertEquals(listOf(2, 3), UploadTransferEngine.remainingChunkIndices(plan.totalChunks, parsed))
        assertEquals(16L * 1024L * 1024L, UploadTransferEngine.calculateConfirmedBytes(plan, parsed))
    }

    @Test
    fun telemetryMath_computesRealBytePercentageSpeedAndEta() {
        val telemetry = UploadTransferEngine.calculateTelemetry(
            bytesUploaded = 50L * 1024L * 1024L,
            totalBytes = 200L * 1024L * 1024L,
            recentBytesTransferred = 10L * 1024L * 1024L,
            elapsedMillis = 2_000L
        )
        assertEquals(25, telemetry.percentage)
        assertEquals(5L * 1024L * 1024L, telemetry.bytesPerSecond)
        assertEquals(30L, telemetry.estimatedRemainingSeconds)
        assertEquals("5.0 MB/s", UploadTransferEngine.formatSpeed(telemetry.bytesPerSecond))
        assertEquals("30s left", UploadTransferEngine.formatEta(telemetry.estimatedRemainingSeconds))
    }

    @Test
    fun unconfiguredBackend_honestlyReportsNotConnectedForPart11UploadApis() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        assertTrue(backend.getUploadSessionStatus("") is BackendResult.ValidationError)
        assertTrue(backend.getUploadSessionStatus("sess_1") is BackendResult.NotConnected)

        assertTrue(
            backend.completeResumableUpload(
                sessionId = "sess_1",
                request = CompleteUploadRequest(totalChunks = 0, totalBytes = 0L)
            ) is BackendResult.ValidationError
        )
        assertTrue(
            backend.completeResumableUpload(
                sessionId = "sess_1",
                request = CompleteUploadRequest(totalChunks = 4, totalBytes = 1024L)
            ) is BackendResult.NotConnected
        )

        assertTrue(backend.abortResumableUpload("") is BackendResult.ValidationError)
        assertTrue(backend.abortResumableUpload("sess_1") is BackendResult.NotConnected)
        assertTrue(backend.getStorageQuota() is BackendResult.NotConnected)
        assertTrue(backend.listProcessingJobs() is BackendResult.NotConnected)
    }
}
