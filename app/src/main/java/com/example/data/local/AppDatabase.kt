package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        LibraryVideoEntity::class,
        SeriesEntity::class,
        SeasonEntity::class,
        EpisodeEntity::class,
        CharacterVoiceProfileEntity::class,
        EpisodeVoiceMatchingEntity::class,
        EpisodeSpeakerAssignmentEntity::class,
        EpisodeSubtitleTrackEntity::class,
        EpisodeSubtitleCueEntity::class,
        SyncSessionEntity::class,
        SyncSegmentEntity::class,
        PlaybackProgressEntity::class,
        UploadSessionEntity::class,
        ProcessingJobEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun libraryVideoDao(): LibraryVideoDao
    abstract fun seriesDao(): SeriesDao
    abstract fun characterVoiceProfileDao(): CharacterVoiceProfileDao
    abstract fun episodeVoiceMatchingDao(): EpisodeVoiceMatchingDao
    abstract fun episodeSubtitleDao(): EpisodeSubtitleDao
    abstract fun audioSyncDao(): AudioSyncDao
    abstract fun playbackProgressDao(): PlaybackProgressDao
    abstract fun uploadQueueDao(): UploadQueueDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Non-destructive migration ensuring existing user library videos and series
         * are never automatically deleted on upgrade.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE library_videos ADD COLUMN thumbnailUrl TEXT")
                db.execSQL("ALTER TABLE library_videos ADD COLUMN storageProvider TEXT NOT NULL DEFAULT 'Local Device'")
                db.execSQL("ALTER TABLE library_videos ADD COLUMN isSavedPermanently INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE library_videos ADD COLUMN ownerScope TEXT NOT NULL DEFAULT 'private_local'")
                db.execSQL("ALTER TABLE library_videos ADD COLUMN lastErrorMessage TEXT")
                db.execSQL("ALTER TABLE library_videos ADD COLUMN localExportedMp4Uri TEXT")
            }
        }

        /**
         * Non-destructive Part 4 migration adding Series/Season/Episode description,
         * language settings, and separate Original Video & Dubbed Video references.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE series ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE seasons ADD COLUMN remoteSeasonId TEXT")
                db.execSQL("ALTER TABLE seasons ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE episodes ADD COLUMN description TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE episodes ADD COLUMN fileSizeBytes INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE episodes ADD COLUMN originalRemoteAssetId TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN originalStorageUrl TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN sourceLanguageCode TEXT NOT NULL DEFAULT 'ja'")
                db.execSQL("ALTER TABLE episodes ADD COLUMN targetLanguageCode TEXT NOT NULL DEFAULT 'en'")
                db.execSQL("ALTER TABLE episodes ADD COLUMN dubbedVideoUri TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN dubbedRemoteAssetId TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN dubbedStorageUrl TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN dubbedThumbnailUrl TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN dubbedSavedPermanently INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE episodes ADD COLUMN remoteEpisodeId TEXT")
                db.execSQL("ALTER TABLE episodes ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Non-destructive Part 5 migration upgrading character_voice_profiles with series links,
         * avatars, TTS provider name, voice name, provider capability flags, and speaker assignment.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN seriesId INTEGER")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN avatarUri TEXT")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN providerName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN voiceName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN supportsPitch INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN supportsSpeed INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN supportsStyle INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN extraSettingsJson TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN assignedSpeakerLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN remoteSeriesId TEXT")
                db.execSQL("ALTER TABLE character_voice_profiles ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_character_voice_profiles_seriesId ON character_voice_profiles(seriesId)")
            }
        }

        /**
         * Non-destructive Part 6 migration adding persistent episode voice matching
         * and per-episode speaker-to-character assignments.
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS episode_voice_matching (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        currentEpisodeId INTEGER NOT NULL,
                        seriesId INTEGER,
                        referenceEpisodeId INTEGER,
                        referenceEpisodeTitle TEXT NOT NULL DEFAULT '',
                        enabled INTEGER NOT NULL DEFAULT 0,
                        targetLanguageCode TEXT NOT NULL DEFAULT 'hi',
                        useReferenceAudio INTEGER NOT NULL DEFAULT 0,
                        referenceAudioSourceUri TEXT,
                        referenceAudioRightsConfirmed INTEGER NOT NULL DEFAULT 0,
                        assignmentsConfirmed INTEGER NOT NULL DEFAULT 0,
                        remoteMatchingId TEXT,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_episode_voice_matching_currentEpisodeId ON episode_voice_matching(currentEpisodeId)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS episode_speaker_assignments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        currentEpisodeId INTEGER NOT NULL,
                        referenceEpisodeId INTEGER,
                        speakerId TEXT NOT NULL,
                        speakerLabel TEXT NOT NULL,
                        isFromDiarization INTEGER NOT NULL DEFAULT 0,
                        segmentCount INTEGER NOT NULL DEFAULT 0,
                        speakingSeconds INTEGER NOT NULL DEFAULT 0,
                        characterProfileId INTEGER,
                        characterName TEXT NOT NULL DEFAULT '',
                        providerName TEXT NOT NULL DEFAULT '',
                        voiceId TEXT NOT NULL DEFAULT '',
                        voiceName TEXT NOT NULL DEFAULT '',
                        targetLanguageCode TEXT NOT NULL DEFAULT 'en',
                        pitch REAL NOT NULL DEFAULT 1.0,
                        speed REAL NOT NULL DEFAULT 1.0,
                        voiceStyle TEXT,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_episode_speaker_assignments_currentEpisodeId ON episode_speaker_assignments(currentEpisodeId)"
                )
            }
        }

        /**
         * Non-destructive Part 7 migration adding persistent per-episode subtitle tracks
         * (original + translated cues, timestamps, language, track type, and appearance).
         */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS episode_subtitle_tracks (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        episodeId INTEGER NOT NULL,
                        seriesId INTEGER,
                        sourceLanguageCode TEXT NOT NULL DEFAULT 'en',
                        targetLanguageCode TEXT NOT NULL DEFAULT 'hi',
                        detectedLanguageCode TEXT,
                        displayMode TEXT NOT NULL DEFAULT 'BOTH_LANGUAGES',
                        renderMode TEXT NOT NULL DEFAULT 'SOFT_SUBTITLES',
                        fontSizeSp REAL NOT NULL DEFAULT 18.0,
                        fontStyle TEXT NOT NULL DEFAULT 'BOLD_CINEMA',
                        textColorArgb INTEGER NOT NULL DEFAULT -1,
                        backgroundOpacity REAL NOT NULL DEFAULT 0.68,
                        position TEXT NOT NULL DEFAULT 'BOTTOM',
                        alignment TEXT NOT NULL DEFAULT 'CENTER',
                        remoteTrackId TEXT,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_episode_subtitle_tracks_episodeId ON episode_subtitle_tracks(episodeId)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS episode_subtitle_cues (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        episodeId INTEGER NOT NULL,
                        trackType TEXT NOT NULL,
                        languageCode TEXT NOT NULL,
                        cueIndex INTEGER NOT NULL,
                        startMs INTEGER NOT NULL,
                        endMs INTEGER NOT NULL,
                        text TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_episode_subtitle_cues_episodeId_trackType ON episode_subtitle_cues(episodeId, trackType)"
                )
            }
        }

        /**
         * Non-destructive Part 9 migration adding persistent audio synchronization sessions,
         * dialogue segment timing metadata, mixing levels, and lip-sync/render job state.
         */
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audio_sync_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectKey TEXT NOT NULL,
                        episodeId INTEGER,
                        libraryVideoId INTEGER,
                        videoTitle TEXT NOT NULL DEFAULT '',
                        originalVideoUri TEXT NOT NULL DEFAULT '',
                        dubbedVideoUri TEXT,
                        videoDurationMs INTEGER NOT NULL DEFAULT 0,
                        originalDialogueVolume REAL NOT NULL DEFAULT 0.0,
                        dubbedVoiceVolume REAL NOT NULL DEFAULT 1.0,
                        backgroundMusicVolume REAL NOT NULL DEFAULT 0.85,
                        soundEffectsVolume REAL NOT NULL DEFAULT 0.9,
                        preserveBackgroundAudio INTEGER NOT NULL DEFAULT 1,
                        suppressOriginalDialogueWhenDubbing INTEGER NOT NULL DEFAULT 1,
                        speakerVolumesJson TEXT NOT NULL DEFAULT '',
                        minSafeSpeed REAL NOT NULL DEFAULT 0.85,
                        maxSafeSpeed REAL NOT NULL DEFAULT 1.28,
                        lipSyncEnabled INTEGER NOT NULL DEFAULT 0,
                        lipSyncSceneSensitivity REAL NOT NULL DEFAULT 0.65,
                        preserveOriginalVideoWhenLipSyncUnavailable INTEGER NOT NULL DEFAULT 1,
                        remoteSyncSessionId TEXT,
                        remoteRenderJobId TEXT,
                        lastSyncStage TEXT NOT NULL DEFAULT 'IDLE',
                        lastErrorMessage TEXT,
                        ffmpegFilterGraph TEXT NOT NULL DEFAULT '',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_audio_sync_sessions_projectKey ON audio_sync_sessions(projectKey)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS audio_sync_segments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        projectKey TEXT NOT NULL,
                        segmentId TEXT NOT NULL,
                        segmentIndex INTEGER NOT NULL,
                        originalStartMs INTEGER NOT NULL,
                        originalEndMs INTEGER NOT NULL,
                        generatedAudioDurationMs INTEGER NOT NULL DEFAULT 0,
                        adjustedStartMs INTEGER NOT NULL,
                        adjustedEndMs INTEGER NOT NULL,
                        appliedSpeedFactor REAL NOT NULL DEFAULT 1.0,
                        speakerId TEXT NOT NULL DEFAULT 'speaker_1',
                        speakerLabel TEXT NOT NULL DEFAULT 'Speaker 1',
                        characterId INTEGER,
                        characterName TEXT NOT NULL DEFAULT '',
                        originalText TEXT NOT NULL DEFAULT '',
                        translatedText TEXT NOT NULL DEFAULT '',
                        syncStatus TEXT NOT NULL DEFAULT 'PENDING_TTS_DURATION',
                        flagReason TEXT,
                        isSplitChild INTEGER NOT NULL DEFAULT 0,
                        sceneBoundaryMs INTEGER,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_audio_sync_segments_projectKey ON audio_sync_segments(projectKey)"
                )
            }
        }

        /**
         * Non-destructive Part 10 migration adding persistent playback progress storage
         * so My Library videos and Series Manager episodes resume from real positions.
         */
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playback_progress (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        mediaKey TEXT NOT NULL,
                        libraryVideoId INTEGER,
                        episodeId INTEGER,
                        remoteAssetId TEXT,
                        positionMs INTEGER NOT NULL DEFAULT 0,
                        durationMs INTEGER NOT NULL DEFAULT 0,
                        audioVersion TEXT NOT NULL DEFAULT 'ORIGINAL',
                        playbackSpeed REAL NOT NULL DEFAULT 1.0,
                        subtitleDisplayMode TEXT NOT NULL DEFAULT 'BOTH_LANGUAGES',
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_playback_progress_mediaKey ON playback_progress(mediaKey)"
                )
            }
        }

        /**
         * Non-destructive Part 11 migration adding persistent resumable chunk upload sessions
         * and processing queue job records so interrupted transfers survive app restarts.
         */
        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS upload_sessions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        sessionId TEXT NOT NULL,
                        remoteSessionId TEXT,
                        contentUri TEXT NOT NULL,
                        fileName TEXT NOT NULL,
                        mimeType TEXT NOT NULL DEFAULT 'video/mp4',
                        thumbnailPath TEXT,
                        fileSizeBytes INTEGER NOT NULL DEFAULT 0,
                        durationSeconds INTEGER NOT NULL DEFAULT 0,
                        chunkSizeBytes INTEGER NOT NULL DEFAULT 8388608,
                        totalChunks INTEGER NOT NULL DEFAULT 0,
                        uploadedChunkIndicesCsv TEXT NOT NULL DEFAULT '',
                        bytesUploaded INTEGER NOT NULL DEFAULT 0,
                        bytesPerSecond INTEGER NOT NULL DEFAULT 0,
                        status TEXT NOT NULL DEFAULT 'QUEUED',
                        remoteAssetId TEXT,
                        remoteJobId TEXT,
                        errorMessage TEXT,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_upload_sessions_sessionId ON upload_sessions(sessionId)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS processing_jobs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        jobId TEXT NOT NULL,
                        uploadSessionId TEXT,
                        libraryVideoId INTEGER,
                        episodeId INTEGER,
                        title TEXT NOT NULL,
                        thumbnailPath TEXT,
                        sourceLanguageCode TEXT NOT NULL DEFAULT 'auto',
                        targetLanguageCode TEXT NOT NULL DEFAULT 'en',
                        durationSeconds INTEGER NOT NULL DEFAULT 0,
                        stage TEXT NOT NULL DEFAULT 'PENDING_BACKEND',
                        progressPercent INTEGER NOT NULL DEFAULT 0,
                        errorMessage TEXT,
                        canRetry INTEGER NOT NULL DEFAULT 0,
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        updatedAt INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_processing_jobs_jobId ON processing_jobs(jobId)"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_dub_studio_master_pro.db"
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
