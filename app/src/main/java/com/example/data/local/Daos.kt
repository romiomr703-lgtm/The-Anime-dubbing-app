package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryVideoDao {
    @Query("SELECT * FROM library_videos ORDER BY updatedAt DESC")
    fun observeAllVideos(): Flow<List<LibraryVideoEntity>>

    @Query("SELECT * FROM library_videos WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: Long): LibraryVideoEntity?

    @Query("SELECT * FROM library_videos WHERE localUri = :uri LIMIT 1")
    suspend fun getVideoByUri(uri: String): LibraryVideoEntity?

    @Query("SELECT * FROM library_videos WHERE remoteAssetId = :remoteAssetId LIMIT 1")
    suspend fun getVideoByRemoteAssetId(remoteAssetId: String): LibraryVideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: LibraryVideoEntity): Long

    @Update
    suspend fun updateVideo(video: LibraryVideoEntity)

    @Query("UPDATE library_videos SET title = :newTitle, updatedAt = :updatedAt, lastErrorMessage = NULL WHERE id = :id")
    suspend fun renameVideo(id: Long, newTitle: String, updatedAt: Long)

    @Query("UPDATE library_videos SET lastErrorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateErrorMessage(id: Long, errorMessage: String?, updatedAt: Long)

    @Query("UPDATE library_videos SET localExportedMp4Uri = :exportedUri, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateExportedMp4Uri(id: Long, exportedUri: String, updatedAt: Long)

    @Query("DELETE FROM library_videos WHERE id = :id")
    suspend fun deleteVideoById(id: Long)
}

@Dao
interface SeriesDao {
    @Transaction
    @Query("SELECT * FROM series ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAllSeriesWithSeasons(): Flow<List<SeriesWithSeasons>>

    @Transaction
    @Query("SELECT * FROM series WHERE id = :seriesId LIMIT 1")
    fun observeSeriesWithSeasons(seriesId: Long): Flow<SeriesWithSeasons?>

    @Query("SELECT * FROM series WHERE id = :seriesId LIMIT 1")
    suspend fun getSeriesById(seriesId: Long): SeriesEntity?

    @Query("SELECT * FROM series WHERE remoteSeriesId = :remoteSeriesId LIMIT 1")
    suspend fun getSeriesByRemoteId(remoteSeriesId: String): SeriesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeries(series: SeriesEntity): Long

    @Update
    suspend fun updateSeries(series: SeriesEntity)

    @Query("UPDATE series SET title = :title, description = :description, updatedAt = :updatedAt WHERE id = :seriesId")
    suspend fun renameSeries(seriesId: Long, title: String, description: String, updatedAt: Long)

    @Query("DELETE FROM series WHERE id = :seriesId")
    suspend fun deleteSeriesById(seriesId: Long)

    @Query("SELECT * FROM seasons WHERE id = :seasonId LIMIT 1")
    suspend fun getSeasonById(seasonId: Long): SeasonEntity?

    @Query("SELECT * FROM seasons WHERE remoteSeasonId = :remoteSeasonId LIMIT 1")
    suspend fun getSeasonByRemoteId(remoteSeasonId: String): SeasonEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSeason(season: SeasonEntity): Long

    @Update
    suspend fun updateSeason(season: SeasonEntity)

    @Query("UPDATE seasons SET title = :title, updatedAt = :updatedAt WHERE id = :seasonId")
    suspend fun renameSeason(seasonId: Long, title: String, updatedAt: Long)

    @Query("DELETE FROM seasons WHERE id = :seasonId")
    suspend fun deleteSeasonById(seasonId: Long)

    @Query("SELECT * FROM episodes WHERE id = :episodeId LIMIT 1")
    suspend fun getEpisodeById(episodeId: Long): EpisodeEntity?

    @Query("SELECT * FROM episodes WHERE remoteEpisodeId = :remoteEpisodeId LIMIT 1")
    suspend fun getEpisodeByRemoteId(remoteEpisodeId: String): EpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEpisode(episode: EpisodeEntity): Long

    @Update
    suspend fun updateEpisode(episode: EpisodeEntity)

    @Query("UPDATE episodes SET dubbedVideoUri = :exportedUri, updatedAt = :updatedAt WHERE id = :episodeId")
    suspend fun updateEpisodeDubbedExportUri(episodeId: Long, exportedUri: String, updatedAt: Long)

    @Query("DELETE FROM episodes WHERE id = :episodeId")
    suspend fun deleteEpisodeById(episodeId: Long)
}

@Dao
interface CharacterVoiceProfileDao {
    @Query("SELECT * FROM character_voice_profiles ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAllProfiles(): Flow<List<CharacterVoiceProfileEntity>>

    @Query("SELECT * FROM character_voice_profiles WHERE seriesId = :seriesId ORDER BY characterName ASC")
    fun observeProfilesForSeries(seriesId: Long): Flow<List<CharacterVoiceProfileEntity>>

    @Query("SELECT * FROM character_voice_profiles WHERE seriesId = :seriesId ORDER BY characterName ASC")
    suspend fun getProfilesForSeries(seriesId: Long): List<CharacterVoiceProfileEntity>

    @Query("SELECT * FROM character_voice_profiles WHERE id = :profileId LIMIT 1")
    suspend fun getProfileById(profileId: Long): CharacterVoiceProfileEntity?

    @Query("SELECT * FROM character_voice_profiles WHERE remoteProfileId = :remoteProfileId LIMIT 1")
    suspend fun getProfileByRemoteId(remoteProfileId: String): CharacterVoiceProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProfile(profile: CharacterVoiceProfileEntity): Long

    @Update
    suspend fun updateProfile(profile: CharacterVoiceProfileEntity)

    @Query("UPDATE character_voice_profiles SET assignedSpeakerLabel = :speakerLabel, updatedAt = :updatedAt WHERE id = :profileId")
    suspend fun updateAssignedSpeaker(profileId: Long, speakerLabel: String, updatedAt: Long)

    @Query("DELETE FROM character_voice_profiles WHERE id = :profileId")
    suspend fun deleteProfileById(profileId: Long)
}

@Dao
interface EpisodeVoiceMatchingDao {
    @Query("SELECT * FROM episode_voice_matching WHERE currentEpisodeId = :currentEpisodeId LIMIT 1")
    suspend fun getMatchingForEpisode(currentEpisodeId: Long): EpisodeVoiceMatchingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMatching(matching: EpisodeVoiceMatchingEntity): Long

    @Query("SELECT * FROM episode_speaker_assignments WHERE currentEpisodeId = :currentEpisodeId ORDER BY id ASC")
    suspend fun getAssignmentsForEpisode(currentEpisodeId: Long): List<EpisodeSpeakerAssignmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignments(assignments: List<EpisodeSpeakerAssignmentEntity>)

    @Query("DELETE FROM episode_speaker_assignments WHERE currentEpisodeId = :currentEpisodeId")
    suspend fun deleteAssignmentsForEpisode(currentEpisodeId: Long)

    @Transaction
    suspend fun replaceAssignmentsForEpisode(
        currentEpisodeId: Long,
        assignments: List<EpisodeSpeakerAssignmentEntity>
    ) {
        deleteAssignmentsForEpisode(currentEpisodeId)
        if (assignments.isNotEmpty()) {
            insertAssignments(assignments)
        }
    }
}

@Dao
interface EpisodeSubtitleDao {
    @Query("SELECT * FROM episode_subtitle_tracks WHERE episodeId = :episodeId LIMIT 1")
    suspend fun getTrackForEpisode(episodeId: Long): EpisodeSubtitleTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: EpisodeSubtitleTrackEntity): Long

    @Query("SELECT * FROM episode_subtitle_cues WHERE episodeId = :episodeId ORDER BY cueIndex ASC, startMs ASC")
    suspend fun getCuesForEpisode(episodeId: Long): List<EpisodeSubtitleCueEntity>

    @Query("SELECT DISTINCT episodeId FROM episode_subtitle_cues")
    fun observeEpisodeIdsWithSubtitles(): Flow<List<Long>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCues(cues: List<EpisodeSubtitleCueEntity>)

    @Query("DELETE FROM episode_subtitle_cues WHERE episodeId = :episodeId")
    suspend fun deleteCuesForEpisode(episodeId: Long)

    @Transaction
    suspend fun replaceCuesForEpisode(
        episodeId: Long,
        cues: List<EpisodeSubtitleCueEntity>
    ) {
        deleteCuesForEpisode(episodeId)
        if (cues.isNotEmpty()) {
            insertCues(cues)
        }
    }
}

@Dao
interface AudioSyncDao {
    @Query("SELECT * FROM audio_sync_sessions WHERE projectKey = :projectKey LIMIT 1")
    suspend fun getSession(projectKey: String): SyncSessionEntity?

    @Query("SELECT * FROM audio_sync_sessions ORDER BY updatedAt DESC")
    fun observeAllSessions(): Flow<List<SyncSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: SyncSessionEntity): Long

    @Query("SELECT * FROM audio_sync_segments WHERE projectKey = :projectKey ORDER BY segmentIndex ASC, adjustedStartMs ASC")
    suspend fun getSegments(projectKey: String): List<SyncSegmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSegments(segments: List<SyncSegmentEntity>)

    @Query("DELETE FROM audio_sync_segments WHERE projectKey = :projectKey")
    suspend fun deleteSegmentsForProject(projectKey: String)

    @Transaction
    suspend fun replaceSegmentsForProject(
        projectKey: String,
        segments: List<SyncSegmentEntity>
    ) {
        deleteSegmentsForProject(projectKey)
        if (segments.isNotEmpty()) {
            insertSegments(segments)
        }
    }
}

@Dao
interface PlaybackProgressDao {
    @Query("SELECT * FROM playback_progress WHERE mediaKey = :mediaKey LIMIT 1")
    suspend fun getProgress(mediaKey: String): PlaybackProgressEntity?

    @Query("SELECT * FROM playback_progress ORDER BY updatedAt DESC")
    fun observeAllProgress(): Flow<List<PlaybackProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: PlaybackProgressEntity): Long

    @Query("DELETE FROM playback_progress WHERE mediaKey = :mediaKey")
    suspend fun deleteProgress(mediaKey: String)
}

@Dao
interface UploadQueueDao {
    @Query("SELECT * FROM upload_sessions ORDER BY updatedAt DESC")
    fun observeAllUploadSessions(): Flow<List<UploadSessionEntity>>

    @Query("SELECT * FROM upload_sessions WHERE sessionId = :sessionId LIMIT 1")
    suspend fun getUploadSession(sessionId: String): UploadSessionEntity?

    @Query("SELECT * FROM upload_sessions WHERE contentUri = :contentUri AND status NOT IN ('COMPLETED', 'CANCELLED') LIMIT 1")
    suspend fun findActiveUploadByUri(contentUri: String): UploadSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUploadSession(session: UploadSessionEntity): Long

    @Query("DELETE FROM upload_sessions WHERE sessionId = :sessionId")
    suspend fun deleteUploadSession(sessionId: String)

    @Query("SELECT * FROM processing_jobs ORDER BY updatedAt DESC")
    fun observeAllProcessingJobs(): Flow<List<ProcessingJobEntity>>

    @Query("SELECT * FROM processing_jobs WHERE jobId = :jobId LIMIT 1")
    suspend fun getProcessingJob(jobId: String): ProcessingJobEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProcessingJob(job: ProcessingJobEntity): Long

    @Query("DELETE FROM processing_jobs WHERE jobId = :jobId")
    suspend fun deleteProcessingJob(jobId: String)
}




