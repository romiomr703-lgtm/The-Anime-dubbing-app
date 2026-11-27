package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.backend.BackendValidationLimits
import com.example.data.model.SubtitlePreference
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ai_dub_studio_settings"
)

data class AppSettings(
    val maxVideoDurationSeconds: Long = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS,
    val resumableChunkSizeMb: Int = 16,
    val wifiOnlyUpload: Boolean = false,
    val autoRetryFailedChunks: Boolean = true,
    val defaultSourceLanguage: String = "auto",
    val defaultTargetLanguage: String = "en",
    val originalAudioVolume: Float = 0.25f,
    val dubbedAudioVolume: Float = 1.0f,
    val subtitlePreference: String = SubtitlePreference.TARGET_ONLY.name,
    val selectedVoiceId: String = "",
    val selectedVoiceGender: String = VoiceGender.MALE.name,
    val voicePitch: Float = 1.0f,
    val voiceSpeed: Float = 1.0f,
    val voiceStyle: String = VoiceStyle.NEUTRAL.name,
    val audioSampleRateHz: Int = 48_000,
    val audioBitrateKbps: Int = 192,
    val preserveOriginalBgm: Boolean = true,
    val localCacheLimitGb: Int = 10,
    val keepOriginalVideoCopy: Boolean = true,
    val backendEndpointConfigured: Boolean = false
)

class AppSettingsDataStore(private val context: Context) {

    private object Keys {
        val MAX_VIDEO_DURATION_SECONDS = longPreferencesKey("max_video_duration_seconds")
        val RESUMABLE_CHUNK_SIZE_MB = intPreferencesKey("resumable_chunk_size_mb")
        val WIFI_ONLY_UPLOAD = booleanPreferencesKey("wifi_only_upload")
        val AUTO_RETRY_FAILED_CHUNKS = booleanPreferencesKey("auto_retry_failed_chunks")
        val DEFAULT_SOURCE_LANGUAGE = stringPreferencesKey("default_source_language")
        val DEFAULT_TARGET_LANGUAGE = stringPreferencesKey("default_target_language")
        val ORIGINAL_AUDIO_VOLUME = floatPreferencesKey("original_audio_volume")
        val DUBBED_AUDIO_VOLUME = floatPreferencesKey("dubbed_audio_volume")
        val SUBTITLE_PREFERENCE = stringPreferencesKey("subtitle_preference")
        val SELECTED_VOICE_ID = stringPreferencesKey("selected_voice_id")
        val SELECTED_VOICE_GENDER = stringPreferencesKey("selected_voice_gender")
        val VOICE_PITCH = floatPreferencesKey("voice_pitch")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_STYLE = stringPreferencesKey("voice_style")
        val AUDIO_SAMPLE_RATE_HZ = intPreferencesKey("audio_sample_rate_hz")
        val AUDIO_BITRATE_KBPS = intPreferencesKey("audio_bitrate_kbps")
        val PRESERVE_ORIGINAL_BGM = booleanPreferencesKey("preserve_original_bgm")
        val LOCAL_CACHE_LIMIT_GB = intPreferencesKey("local_cache_limit_gb")
        val KEEP_ORIGINAL_VIDEO_COPY = booleanPreferencesKey("keep_original_video_copy")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            // Authoritative 6-hour (21,600s) limit so videos under 6 hours are never rejected
            maxVideoDurationSeconds = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS,
            resumableChunkSizeMb = prefs[Keys.RESUMABLE_CHUNK_SIZE_MB] ?: 16,
            wifiOnlyUpload = prefs[Keys.WIFI_ONLY_UPLOAD] ?: false,
            autoRetryFailedChunks = prefs[Keys.AUTO_RETRY_FAILED_CHUNKS] ?: true,
            defaultSourceLanguage = prefs[Keys.DEFAULT_SOURCE_LANGUAGE] ?: "auto",
            defaultTargetLanguage = prefs[Keys.DEFAULT_TARGET_LANGUAGE] ?: "en",
            originalAudioVolume = (prefs[Keys.ORIGINAL_AUDIO_VOLUME] ?: 0.25f).coerceIn(0f, 1f),
            dubbedAudioVolume = (prefs[Keys.DUBBED_AUDIO_VOLUME] ?: 1.0f).coerceIn(0f, 1f),
            subtitlePreference = prefs[Keys.SUBTITLE_PREFERENCE] ?: SubtitlePreference.TARGET_ONLY.name,
            selectedVoiceId = prefs[Keys.SELECTED_VOICE_ID] ?: "",
            selectedVoiceGender = prefs[Keys.SELECTED_VOICE_GENDER] ?: VoiceGender.MALE.name,
            voicePitch = (prefs[Keys.VOICE_PITCH] ?: 1.0f).coerceIn(0.5f, 2.0f),
            voiceSpeed = (prefs[Keys.VOICE_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            voiceStyle = prefs[Keys.VOICE_STYLE] ?: VoiceStyle.NEUTRAL.name,
            audioSampleRateHz = prefs[Keys.AUDIO_SAMPLE_RATE_HZ] ?: 48_000,
            audioBitrateKbps = prefs[Keys.AUDIO_BITRATE_KBPS] ?: 192,
            preserveOriginalBgm = prefs[Keys.PRESERVE_ORIGINAL_BGM] ?: true,
            localCacheLimitGb = prefs[Keys.LOCAL_CACHE_LIMIT_GB] ?: 10,
            keepOriginalVideoCopy = prefs[Keys.KEEP_ORIGINAL_VIDEO_COPY] ?: true,
            backendEndpointConfigured = false
        )
    }

    suspend fun saveDubbingPreferences(
        sourceLanguageCode: String,
        targetLanguageCode: String,
        selectedVoiceId: String,
        selectedVoiceGender: String,
        voicePitch: Float,
        voiceSpeed: Float,
        voiceStyle: String,
        originalAudioVolume: Float,
        dubbedAudioVolume: Float,
        subtitlePreference: String
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SOURCE_LANGUAGE] = sourceLanguageCode
            prefs[Keys.DEFAULT_TARGET_LANGUAGE] = targetLanguageCode
            prefs[Keys.SELECTED_VOICE_ID] = selectedVoiceId
            prefs[Keys.SELECTED_VOICE_GENDER] = selectedVoiceGender
            prefs[Keys.VOICE_PITCH] = voicePitch.coerceIn(0.5f, 2.0f)
            prefs[Keys.VOICE_SPEED] = voiceSpeed.coerceIn(0.5f, 2.0f)
            prefs[Keys.VOICE_STYLE] = voiceStyle
            prefs[Keys.ORIGINAL_AUDIO_VOLUME] = originalAudioVolume.coerceIn(0f, 1f)
            prefs[Keys.DUBBED_AUDIO_VOLUME] = dubbedAudioVolume.coerceIn(0f, 1f)
            prefs[Keys.SUBTITLE_PREFERENCE] = subtitlePreference
        }
    }

    suspend fun updateMaxDurationSeconds(seconds: Long) {
        // Persist exact 21,600-second ceiling
        context.settingsDataStore.edit {
            it[Keys.MAX_VIDEO_DURATION_SECONDS] = BackendValidationLimits.MAX_VIDEO_DURATION_SECONDS
        }
    }

    suspend fun updateChunkSizeMb(chunkMb: Int) {
        context.settingsDataStore.edit { it[Keys.RESUMABLE_CHUNK_SIZE_MB] = chunkMb }
    }

    suspend fun updateWifiOnlyUpload(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WIFI_ONLY_UPLOAD] = enabled }
    }

    suspend fun updateAutoRetryFailedChunks(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_RETRY_FAILED_CHUNKS] = enabled }
    }

    suspend fun updateDefaultSourceLanguage(code: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_SOURCE_LANGUAGE] = code }
    }

    suspend fun updateDefaultTargetLanguage(code: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_TARGET_LANGUAGE] = code }
    }

    suspend fun updateAudioSampleRate(rateHz: Int) {
        context.settingsDataStore.edit { it[Keys.AUDIO_SAMPLE_RATE_HZ] = rateHz }
    }

    suspend fun updateAudioBitrate(bitrateKbps: Int) {
        context.settingsDataStore.edit { it[Keys.AUDIO_BITRATE_KBPS] = bitrateKbps }
    }

    suspend fun updatePreserveOriginalBgm(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.PRESERVE_ORIGINAL_BGM] = enabled }
    }

    suspend fun updateLocalCacheLimitGb(limitGb: Int) {
        context.settingsDataStore.edit { it[Keys.LOCAL_CACHE_LIMIT_GB] = limitGb }
    }

    suspend fun updateKeepOriginalVideoCopy(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.KEEP_ORIGINAL_VIDEO_COPY] = enabled }
    }
}
