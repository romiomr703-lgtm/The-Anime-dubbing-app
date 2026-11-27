package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.example.data.model.DubbingStatus
import com.example.data.model.VoiceGender
import com.example.data.model.VoiceStyle

@Entity(tableName = "library_videos")
data class LibraryVideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val localUri: String,
    val thumbnailPath: String? = null,
    val durationSeconds: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val sourceLanguageCode: String = "auto",
    val autoDetectSource: Boolean = true,
    val targetLanguageCode: String = "en",
    val voiceGender: String = VoiceGender.MALE.name,
    val selectedVoiceId: String = "tts_male_protagonist_v1",
    val dubbingStatus: String = DubbingStatus.LOCAL_IMPORTED.name,
    // Permanent cloud backend storage & privacy metadata fields (Part 3)
    val remoteAssetId: String? = null,
    val remoteStorageUrl: String? = null,
    val remoteJobId: String? = null,
    val thumbnailUrl: String? = null,
    val storageProvider: String = "Local Device",
    val isSavedPermanently: Boolean = false,
    val ownerScope: String = "private_local",
    val lastErrorMessage: String? = null,
    val localExportedMp4Uri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "series")
data class SeriesEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String = "",
    val posterUri: String? = null,
    val defaultSourceLanguage: String = "ja",
    val defaultTargetLanguage: String = "en",
    val remoteSeriesId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "seasons",
    foreignKeys = [
        ForeignKey(
            entity = SeriesEntity::class,
            parentColumns = ["id"],
            childColumns = ["seriesId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["seriesId"])]
)
data class SeasonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val seriesId: Long,
    val seasonNumber: Int,
    val title: String = "",
    val remoteSeasonId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "episodes",
    foreignKeys = [
        ForeignKey(
            entity = SeasonEntity::class,
            parentColumns = ["id"],
            childColumns = ["seasonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["seasonId"])]
)
data class EpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val seasonId: Long,
    val episodeNumber: Int,
    val title: String,
    val description: String = "",
    // Original video record
    val videoUri: String? = null,
    val thumbnailPath: String? = null,
    val durationSeconds: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val originalRemoteAssetId: String? = null,
    val originalStorageUrl: String? = null,
    // Language settings & dubbing status
    val sourceLanguageCode: String = "ja",
    val targetLanguageCode: String = "en",
    val dubbingStatus: String = DubbingStatus.LOCAL_IMPORTED.name,
    val remoteJobId: String? = null,
    // Separate dubbed video record
    val dubbedVideoUri: String? = null,
    val dubbedRemoteAssetId: String? = null,
    val dubbedStorageUrl: String? = null,
    val dubbedThumbnailUrl: String? = null,
    val dubbedSavedPermanently: Boolean = false,
    // Backend record ID & timestamps
    val remoteEpisodeId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "character_voice_profiles",
    indices = [Index(value = ["seriesId"])]
)
data class CharacterVoiceProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val characterName: String,
    val seriesId: Long? = null,
    val seriesTag: String = "",
    val avatarUri: String? = null,
    val providerName: String = "",
    val ttsVoiceId: String,
    val voiceName: String = "",
    val gender: String = "",
    val languageCode: String = "en",
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: String = VoiceStyle.NEUTRAL.name,
    val supportsPitch: Boolean = true,
    val supportsSpeed: Boolean = true,
    val supportsStyle: Boolean = false,
    val extraSettingsJson: String = "",
    val assignedSpeakerLabel: String = "",
    val notes: String = "",
    val remoteProfileId: String? = null,
    val remoteSeriesId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class SeasonWithEpisodes(
    @Embedded val season: SeasonEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "seasonId"
    )
    val episodes: List<EpisodeEntity>
)

data class SeriesWithSeasons(
    @Embedded val series: SeriesEntity,
    @Relation(
        entity = SeasonEntity::class,
        parentColumn = "id",
        entityColumn = "seriesId"
    )
    val seasons: List<SeasonWithEpisodes>
)

@Entity(
    tableName = "episode_voice_matching",
    indices = [Index(value = ["currentEpisodeId"], unique = true)]
)
data class EpisodeVoiceMatchingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val currentEpisodeId: Long,
    val seriesId: Long? = null,
    val referenceEpisodeId: Long? = null,
    val referenceEpisodeTitle: String = "",
    val enabled: Boolean = false,
    val targetLanguageCode: String = "hi",
    val useReferenceAudio: Boolean = false,
    val referenceAudioSourceUri: String? = null,
    val referenceAudioRightsConfirmed: Boolean = false,
    val assignmentsConfirmed: Boolean = false,
    val remoteMatchingId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "episode_speaker_assignments",
    indices = [Index(value = ["currentEpisodeId"])]
)
data class EpisodeSpeakerAssignmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val currentEpisodeId: Long,
    val referenceEpisodeId: Long? = null,
    val speakerId: String,
    val speakerLabel: String,
    val isFromDiarization: Boolean = false,
    val segmentCount: Int = 0,
    val speakingSeconds: Long = 0L,
    val characterProfileId: Long? = null,
    val characterName: String = "",
    val providerName: String = "",
    val voiceId: String = "",
    val voiceName: String = "",
    val targetLanguageCode: String = "en",
    val pitch: Float = 1.0f,
    val speed: Float = 1.0f,
    val voiceStyle: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "episode_subtitle_tracks",
    indices = [Index(value = ["episodeId"], unique = true)]
)
data class EpisodeSubtitleTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val episodeId: Long,
    val seriesId: Long? = null,
    val sourceLanguageCode: String = "en",
    val targetLanguageCode: String = "hi",
    val detectedLanguageCode: String? = null,
    val displayMode: String = "BOTH_LANGUAGES",
    val renderMode: String = "SOFT_SUBTITLES",
    val fontSizeSp: Float = 18f,
    val fontStyle: String = "BOLD_CINEMA",
    val textColorArgb: Long = 0xFFFFFFFFL,
    val backgroundOpacity: Float = 0.68f,
    val position: String = "BOTTOM",
    val alignment: String = "CENTER",
    val remoteTrackId: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "episode_subtitle_cues",
    indices = [Index(value = ["episodeId", "trackType"])]
)
data class EpisodeSubtitleCueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val episodeId: Long,
    val trackType: String, // ORIGINAL or TRANSLATED
    val languageCode: String,
    val cueIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audio_sync_sessions",
    indices = [Index(value = ["projectKey"], unique = true)]
)
data class SyncSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectKey: String,
    val episodeId: Long? = null,
    val libraryVideoId: Long? = null,
    val videoTitle: String = "",
    val originalVideoUri: String = "",
    val dubbedVideoUri: String? = null,
    val videoDurationMs: Long = 0L,
    // Audio mixing controls (Part 9)
    val originalDialogueVolume: Float = 0.0f,
    val dubbedVoiceVolume: Float = 1.0f,
    val backgroundMusicVolume: Float = 0.85f,
    val soundEffectsVolume: Float = 0.90f,
    val preserveBackgroundAudio: Boolean = true,
    val suppressOriginalDialogueWhenDubbing: Boolean = true,
    val speakerVolumesJson: String = "",
    // Safe fitting limits
    val minSafeSpeed: Float = 0.85f,
    val maxSafeSpeed: Float = 1.28f,
    // Optional Lip-Sync settings
    val lipSyncEnabled: Boolean = false,
    val lipSyncSceneSensitivity: Float = 0.65f,
    val preserveOriginalVideoWhenLipSyncUnavailable: Boolean = true,
    // Backend job & render tracking
    val remoteSyncSessionId: String? = null,
    val remoteRenderJobId: String? = null,
    val lastSyncStage: String = "IDLE",
    val lastErrorMessage: String? = null,
    val ffmpegFilterGraph: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audio_sync_segments",
    indices = [Index(value = ["projectKey"])]
)
data class SyncSegmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectKey: String,
    val segmentId: String,
    val segmentIndex: Int,
    val originalStartMs: Long,
    val originalEndMs: Long,
    val generatedAudioDurationMs: Long = 0L,
    val adjustedStartMs: Long,
    val adjustedEndMs: Long,
    val appliedSpeedFactor: Float = 1.0f,
    val speakerId: String = "speaker_1",
    val speakerLabel: String = "Speaker 1",
    val characterId: Long? = null,
    val characterName: String = "",
    val originalText: String = "",
    val translatedText: String = "",
    val syncStatus: String = "PENDING_TTS_DURATION",
    val flagReason: String? = null,
    val isSplitChild: Boolean = false,
    val sceneBoundaryMs: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playback_progress",
    indices = [Index(value = ["mediaKey"], unique = true)]
)
data class PlaybackProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaKey: String,
    val libraryVideoId: Long? = null,
    val episodeId: Long? = null,
    val remoteAssetId: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val audioVersion: String = "ORIGINAL",
    val playbackSpeed: Float = 1.0f,
    val subtitleDisplayMode: String = "BOTH_LANGUAGES",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "upload_sessions",
    indices = [Index(value = ["sessionId"], unique = true)]
)
data class UploadSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val sessionId: String,
    val remoteSessionId: String? = null,
    val contentUri: String,
    val fileName: String,
    val mimeType: String = "video/mp4",
    val thumbnailPath: String? = null,
    val fileSizeBytes: Long = 0L,
    val durationSeconds: Long = 0L,
    val chunkSizeBytes: Long = 8L * 1024L * 1024L,
    val totalChunks: Int = 0,
    val uploadedChunkIndicesCsv: String = "",
    val bytesUploaded: Long = 0L,
    val bytesPerSecond: Long = 0L,
    val status: String = "QUEUED",
    val remoteAssetId: String? = null,
    val remoteJobId: String? = null,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "processing_jobs",
    indices = [Index(value = ["jobId"], unique = true)]
)
data class ProcessingJobEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val jobId: String,
    val uploadSessionId: String? = null,
    val libraryVideoId: Long? = null,
    val episodeId: Long? = null,
    val title: String,
    val thumbnailPath: String? = null,
    val sourceLanguageCode: String = "auto",
    val targetLanguageCode: String = "en",
    val durationSeconds: Long = 0L,
    val stage: String = "PENDING_BACKEND",
    val progressPercent: Int = 0,
    val errorMessage: String? = null,
    val canRetry: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)




