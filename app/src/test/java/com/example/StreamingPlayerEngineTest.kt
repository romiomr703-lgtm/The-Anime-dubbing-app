package com.example

import com.example.backend.BackendResult
import com.example.backend.SavePlaybackProgressRequest
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.data.player.StreamingPlayerEngine
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingPlayerEngineTest {

    @Test
    fun supportedPlaybackSpeeds_containsAllPart10Speeds() {
        assertEquals(
            listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f),
            StreamingPlayerEngine.SUPPORTED_PLAYBACK_SPEEDS
        )
        assertEquals("0.5x", StreamingPlayerEngine.formatSpeedLabel(0.5f))
        assertEquals("0.75x", StreamingPlayerEngine.formatSpeedLabel(0.75f))
        assertEquals("1x", StreamingPlayerEngine.formatSpeedLabel(1.0f))
        assertEquals("1.25x", StreamingPlayerEngine.formatSpeedLabel(1.25f))
        assertEquals("1.5x", StreamingPlayerEngine.formatSpeedLabel(1.5f))
        assertEquals("2x", StreamingPlayerEngine.formatSpeedLabel(2.0f))
    }

    @Test
    fun clampSeekPositionMs_clampsSkipBackAndForwardWithinBounds() {
        assertEquals(
            0L,
            StreamingPlayerEngine.clampSeekPositionMs(
                currentMs = 4_000L,
                deltaMs = -StreamingPlayerEngine.SKIP_INTERVAL_MS,
                durationMs = 120_000L
            )
        )
        assertEquals(
            55_000L,
            StreamingPlayerEngine.clampSeekPositionMs(
                currentMs = 45_000L,
                deltaMs = StreamingPlayerEngine.SKIP_INTERVAL_MS,
                durationMs = 120_000L
            )
        )
        assertEquals(
            120_000L,
            StreamingPlayerEngine.clampSeekPositionMs(
                currentMs = 115_000L,
                deltaMs = StreamingPlayerEngine.SKIP_INTERVAL_MS,
                durationMs = 120_000L
            )
        )
    }

    @Test
    fun computePersistableResumePositionMs_ignoresSubThresholdAndResetsNearCompletion() {
        // Under 3 seconds -> null (do not persist accidental tap)
        assertNull(StreamingPlayerEngine.computePersistableResumePositionMs(1_500L, 60_000L))
        // Mid-playback -> persists exact position
        assertEquals(24_500L, StreamingPlayerEngine.computePersistableResumePositionMs(24_500L, 60_000L))
        // Near completion (>= 96%) -> resets to 0L
        assertEquals(0L, StreamingPlayerEngine.computePersistableResumePositionMs(58_500L, 60_000L))
    }

    @Test
    fun httpByteRangeHeaderAndContentRangeParsing_workCorrectly() {
        assertEquals("bytes=0-0", StreamingPlayerEngine.buildByteRangeHeader(0L, 0L))
        assertEquals("bytes=1024-2047", StreamingPlayerEngine.buildByteRangeHeader(1024L, 2047L))
        assertEquals("bytes=4096-", StreamingPlayerEngine.buildByteRangeHeader(4096L, null))

        assertEquals(104_857_600L, StreamingPlayerEngine.parseContentRangeTotalBytes("bytes 0-0/104857600"))
        assertNull(StreamingPlayerEngine.parseContentRangeTotalBytes("bytes 0-1023/*"))
        assertNull(StreamingPlayerEngine.parseContentRangeTotalBytes(null))
    }

    @Test
    fun isRemoteHttpUrl_distinguishesHttpFromLocalUris() {
        assertTrue(StreamingPlayerEngine.isRemoteHttpUrl("https://cdn.example.com/videos/ep1.mp4"))
        assertTrue(StreamingPlayerEngine.isRemoteHttpUrl("http://10.0.2.2:8080/v1/stream/assets/a1"))
        assertFalse(StreamingPlayerEngine.isRemoteHttpUrl("content://media/external/video/media/42"))
        assertFalse(StreamingPlayerEngine.isRemoteHttpUrl("file:///storage/emulated/0/Movies/ep1.mp4"))
        assertFalse(StreamingPlayerEngine.isRemoteHttpUrl(""))
    }

    @Test
    fun unconfiguredBackend_honestlyReportsNotConnectedAndValidatesInputs() = runBlocking {
        val backend = UnconfiguredDubbingBackend()

        val emptyAsset = backend.getStreamingSession("")
        assertTrue(emptyAsset is BackendResult.ValidationError)

        val validAsset = backend.getStreamingSession("asset_123")
        assertTrue(validAsset is BackendResult.NotConnected)

        val fetchBlank = backend.fetchPlaybackProgress("")
        assertTrue(fetchBlank is BackendResult.ValidationError)

        val fetchValid = backend.fetchPlaybackProgress("episode:1")
        assertTrue(fetchValid is BackendResult.NotConnected)

        val saveNegative = backend.savePlaybackProgress(
            mediaKey = "episode:1",
            request = SavePlaybackProgressRequest(
                assetId = "asset_1",
                positionMs = -5L,
                durationMs = 10_000L,
                audioVersion = "DUBBED",
                playbackSpeed = 1.0f
            )
        )
        assertTrue(saveNegative is BackendResult.ValidationError)

        val saveValid = backend.savePlaybackProgress(
            mediaKey = "episode:1",
            request = SavePlaybackProgressRequest(
                assetId = "asset_1",
                positionMs = 15_000L,
                durationMs = 120_000L,
                audioVersion = "DUBBED",
                playbackSpeed = 1.25f
            )
        )
        assertTrue(saveValid is BackendResult.NotConnected)
    }
}
