package com.example.data.media

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.data.model.AudioTrackInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface AudioExtractionResult {
    data class Success(val audioTrackInfo: AudioTrackInfo) : AudioExtractionResult
    data class NoAudioTrack(val message: String) : AudioExtractionResult
    data class Error(val message: String) : AudioExtractionResult
}

/**
 * Real on-device Stage 1 audio inspection & extraction readiness utility built on Android
 * [MediaExtractor]. Inspects the selected video's embedded audio stream (codec MIME, sample rate,
 * channel count, bitrate, and duration) before forwarding audio to the Speech Recognition stage.
 */
class AudioTrackExtractor(private val context: Context) {

    suspend fun inspectAudioTrack(uriString: String): AudioExtractionResult =
        withContext(Dispatchers.IO) {
            val extractor = MediaExtractor()
            try {
                val uri = Uri.parse(uriString)
                if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
                    extractor.setDataSource(uri.path!!)
                } else {
                    extractor.setDataSource(context, uri, null)
                }

                for (trackIndex in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(trackIndex)
                    val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("audio/", ignoreCase = true)) {
                        val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        } else {
                            48_000
                        }
                        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        } else {
                            2
                        }
                        val bitrate = if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                            format.getInteger(MediaFormat.KEY_BIT_RATE)
                        } else {
                            0
                        }
                        val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                            format.getLong(MediaFormat.KEY_DURATION)
                        } else {
                            0L
                        }

                        return@withContext AudioExtractionResult.Success(
                            AudioTrackInfo(
                                mimeType = mime,
                                sampleRateHz = sampleRate,
                                channelCount = channels,
                                bitrateBps = bitrate,
                                durationSeconds = (durationUs / 1_000_000L).coerceAtLeast(0L)
                            )
                        )
                    }
                }

                AudioExtractionResult.NoAudioTrack(
                    "No audio track was found inside this video. Spoken language detection and dubbing require an audio stream."
                )
            } catch (e: Exception) {
                AudioExtractionResult.Error(
                    "Audio extraction failed: ${e.localizedMessage ?: "Unable to read media audio track."}"
                )
            } finally {
                try {
                    extractor.release()
                } catch (_: Exception) {
                }
            }
        }
}
