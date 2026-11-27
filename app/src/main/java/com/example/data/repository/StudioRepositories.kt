package com.example.data.repository

import android.net.Uri
import com.example.backend.BackendResult
import com.example.backend.BackendValidationLimits
import com.example.backend.CreateDubbingJobRequest
import com.example.backend.CreateEpisodeRequest
import com.example.backend.CreateSeasonRequest
import com.example.backend.CreateSeriesRequest
import com.example.backend.DubbingJobStatusResponse
import com.example.backend.LanguageDetectionRequest
import com.example.backend.LanguageDetectionResponse
import com.example.backend.RemoteEpisodeDto
import com.example.backend.RemoteSeasonDto
import com.example.backend.RemoteSeriesDto
import com.example.backend.RemoteStorageAssetDto
import com.example.backend.SaveCompletedVideoRequest
import com.example.backend.SignedDownloadResponse
import com.example.backend.SpeechToTextRequest
import com.example.backend.SpeechToTextResponse
import com.example.backend.UpdateEpisodeRequest
import com.example.backend.UpdateSeasonRequest
import com.example.backend.UpdateSeriesRequest
import com.example.backend.service.DubbingBackendGateway
import com.example.data.library.LibraryPersistenceValidator
import com.example.data.series.SeriesValidationEngine
import com.example.data.local.CharacterVoiceProfileDao
import com.example.data.local.CharacterVoiceProfileEntity
import com.example.data.local.EpisodeEntity
import com.example.data.local.LibraryVideoDao
import com.example.data.local.LibraryVideoEntity
import com.example.data.local.SeasonEntity
import com.example.data.local.SeriesDao
import com.example.data.local.SeriesEntity
import com.example.data.local.SeriesWithSeasons
import com.example.data.media.ExtractedVideoMetadata
import com.example.data.media.Mp4DownloadManager
import com.example.data.media.Mp4DownloadResult
import com.example.data.media.VideoInspectionResult
import com.example.data.media.VideoMetadataExtractor
import com.example.data.model.AudioTrackInfo
import com.example.data.model.DubbingStatus
import com.example.data.preferences.AppSettings
import com.example.data.preferences.AppSettingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface LibraryOperationResult<out T> {
    data class Success<T>(val data: T) : LibraryOperationResult<T>
    data class StorageUnavailable(val title: String, val detail: String) : LibraryOperationResult<Nothing>
    data class Error(val message: String) : LibraryOperationResult<Nothing>
}

class LibraryRepository(
    private val videoDao: LibraryVideoDao,
    private val metadataExtractor: VideoMetadataExtractor,
    private val backendGateway: DubbingBackendGateway,
    private val mp4DownloadManager: Mp4DownloadManager
) {
    val allVideos: Flow<List<LibraryVideoEntity>> = videoDao.observeAllVideos()

    suspend fun inspectVideo(uri: Uri): ExtractedVideoMetadata = metadataExtractor.extract(uri)

    suspend fun inspectVideoDetailed(uri: Uri): VideoInspectionResult = metadataExtractor.inspect(uri)

    suspend fun saveOrUpdateImportedVideo(
        metadata: ExtractedVideoMetadata,
        sourceLanguageCode: String,
        autoDetectSource: Boolean,
        targetLanguageCode: String,
        voiceGender: String,
        selectedVoiceId: String,
        status: DubbingStatus = DubbingStatus.LOCAL_IMPORTED
    ): LibraryVideoEntity {
        // Guardrail: never allow LOCAL_IMPORTED flow to mark a video as COMPLETED without verified permanent save
        val safeStatus = if (status == DubbingStatus.COMPLETED) DubbingStatus.PENDING_BACKEND else status
        val existing = videoDao.getVideoByUri(metadata.uri)
        val now = System.currentTimeMillis()
        return if (existing != null) {
            val updated = existing.copy(
                title = metadata.title,
                thumbnailPath = metadata.thumbnailPath ?: existing.thumbnailPath,
                durationSeconds = metadata.durationSeconds,
                width = metadata.width,
                height = metadata.height,
                fileSizeBytes = metadata.fileSizeBytes,
                sourceLanguageCode = sourceLanguageCode,
                autoDetectSource = autoDetectSource,
                targetLanguageCode = targetLanguageCode,
                voiceGender = voiceGender,
                selectedVoiceId = selectedVoiceId,
                dubbingStatus = safeStatus.name,
                lastErrorMessage = null,
                updatedAt = now
            )
            videoDao.updateVideo(updated)
            updated
        } else {
            val entity = LibraryVideoEntity(
                title = metadata.title,
                localUri = metadata.uri,
                thumbnailPath = metadata.thumbnailPath,
                durationSeconds = metadata.durationSeconds,
                width = metadata.width,
                height = metadata.height,
                fileSizeBytes = metadata.fileSizeBytes,
                sourceLanguageCode = sourceLanguageCode,
                autoDetectSource = autoDetectSource,
                targetLanguageCode = targetLanguageCode,
                voiceGender = voiceGender,
                selectedVoiceId = selectedVoiceId,
                dubbingStatus = safeStatus.name,
                storageProvider = "Local Device",
                isSavedPermanently = false,
                ownerScope = "private_local",
                createdAt = now,
                updatedAt = now
            )
            val newId = videoDao.insertVideo(entity)
            entity.copy(id = newId)
        }
    }

    /**
     * Fetches the user's private permanently stored dubbed videos from the backend listing API
     * (GET v1/storage/assets) and upserts them into the persistent local Room database.
     * NEVER automatically deletes existing saved videos.
     */
    suspend fun syncCompletedVideosFromBackend(): LibraryOperationResult<Int> {
        return when (val result = backendGateway.syncLibrary()) {
            is BackendResult.Success -> {
                var syncedCount = 0
                for (asset in result.data) {
                    upsertRemoteAsset(asset)
                    syncedCount++
                }
                LibraryOperationResult.Success(syncedCount)
            }

            is BackendResult.NotConnected -> LibraryOperationResult.StorageUnavailable(
                title = result.title,
                detail = result.detail
            )

            is BackendResult.ValidationError -> LibraryOperationResult.Error(result.message)
            is BackendResult.Failure -> LibraryOperationResult.Error(result.message)
        }
    }

    /**
     * Commits a rendered dubbed video to permanent backend storage and marks it COMPLETED
     * ONLY after persistent storage confirms the save. Surfaces errors honestly if saving fails.
     */
    suspend fun saveCompletedDubbedVideo(
        localVideoId: Long?,
        request: SaveCompletedVideoRequest
    ): LibraryOperationResult<LibraryVideoEntity> {
        return when (val result = backendGateway.saveCompletedVideo(request)) {
            is BackendResult.Success -> {
                val asset = result.data
                if (!LibraryPersistenceValidator.canMarkAsCompleted(
                        remoteStorageUrl = asset.storageUrl,
                        localUri = null,
                        isSavedPermanently = asset.isSavedPermanently
                    )
                ) {
                    val err = "Backend did not confirm permanent storage for \"${request.title}\". Video was not marked as completed."
                    localVideoId?.let { videoDao.updateErrorMessage(it, err, System.currentTimeMillis()) }
                    return LibraryOperationResult.Error(err)
                }
                val saved = upsertRemoteAsset(asset, existingLocalId = localVideoId)
                LibraryOperationResult.Success(saved)
            }

            is BackendResult.NotConnected -> {
                val err = "${result.title}: ${result.detail}"
                localVideoId?.let { videoDao.updateErrorMessage(it, err, System.currentTimeMillis()) }
                LibraryOperationResult.StorageUnavailable(result.title, result.detail)
            }

            is BackendResult.ValidationError -> {
                localVideoId?.let { videoDao.updateErrorMessage(it, result.message, System.currentTimeMillis()) }
                LibraryOperationResult.Error(result.message)
            }

            is BackendResult.Failure -> {
                localVideoId?.let { videoDao.updateErrorMessage(it, result.message, System.currentTimeMillis()) }
                LibraryOperationResult.Error(result.message)
            }
        }
    }

    private suspend fun upsertRemoteAsset(
        asset: RemoteStorageAssetDto,
        existingLocalId: Long? = null
    ): LibraryVideoEntity {
        val existing = videoDao.getVideoByRemoteAssetId(asset.assetId)
            ?: existingLocalId?.let { videoDao.getVideoById(it) }

        val parsedStatus = runCatching { DubbingStatus.valueOf(asset.status.uppercase()) }
            .getOrDefault(DubbingStatus.COMPLETED)
        val verifiedStatus = if (parsedStatus == DubbingStatus.COMPLETED &&
            !LibraryPersistenceValidator.canMarkAsCompleted(asset.storageUrl, existing?.localUri, asset.isSavedPermanently)
        ) {
            DubbingStatus.FAILED
        } else {
            parsedStatus
        }

        return if (existing != null) {
            val updated = existing.copy(
                title = asset.title,
                durationSeconds = asset.durationSeconds,
                fileSizeBytes = if (asset.fileSizeBytes > 0L) asset.fileSizeBytes else existing.fileSizeBytes,
                sourceLanguageCode = asset.sourceLanguageCode,
                autoDetectSource = asset.sourceLanguageCode.equals("auto", ignoreCase = true),
                targetLanguageCode = asset.targetLanguageCode,
                dubbingStatus = verifiedStatus.name,
                remoteAssetId = asset.assetId,
                remoteStorageUrl = asset.storageUrl,
                thumbnailUrl = asset.thumbnailUrl ?: existing.thumbnailUrl,
                storageProvider = asset.storageProvider,
                isSavedPermanently = asset.isSavedPermanently && asset.storageUrl.isNotBlank(),
                ownerScope = asset.ownerUserId?.takeIf { it.isNotBlank() } ?: "private_user",
                lastErrorMessage = null,
                createdAt = if (asset.createdAtEpochMs > 0L) asset.createdAtEpochMs else existing.createdAt,
                updatedAt = asset.updatedAtEpochMs.coerceAtLeast(System.currentTimeMillis())
            )
            videoDao.updateVideo(updated)
            updated
        } else {
            val entity = LibraryVideoEntity(
                title = asset.title,
                localUri = "",
                thumbnailPath = null,
                thumbnailUrl = asset.thumbnailUrl,
                durationSeconds = asset.durationSeconds,
                fileSizeBytes = asset.fileSizeBytes,
                sourceLanguageCode = asset.sourceLanguageCode,
                autoDetectSource = asset.sourceLanguageCode.equals("auto", ignoreCase = true),
                targetLanguageCode = asset.targetLanguageCode,
                dubbingStatus = verifiedStatus.name,
                remoteAssetId = asset.assetId,
                remoteStorageUrl = asset.storageUrl,
                storageProvider = asset.storageProvider,
                isSavedPermanently = asset.isSavedPermanently && asset.storageUrl.isNotBlank(),
                ownerScope = asset.ownerUserId?.takeIf { it.isNotBlank() } ?: "private_user",
                createdAt = asset.createdAtEpochMs,
                updatedAt = asset.updatedAtEpochMs
            )
            val newId = videoDao.insertVideo(entity)
            entity.copy(id = newId)
        }
    }

    /**
     * Renames a video in persistent storage. For cloud-stored assets, calls PATCH v1/storage/assets/{assetId}
     * before updating the local persistent database so state stays strictly truthful.
     */
    suspend fun renameVideo(
        video: LibraryVideoEntity,
        rawNewTitle: String
    ): LibraryOperationResult<String> {
        val cleanTitle = LibraryPersistenceValidator.validateRenameTitle(rawNewTitle).getOrElse { ex ->
            return LibraryOperationResult.Error(ex.message ?: "Invalid video title.")
        }

        val remoteId = video.remoteAssetId
        if (!remoteId.isNullOrBlank()) {
            when (val remoteResult = backendGateway.renameAsset(remoteId, cleanTitle)) {
                is BackendResult.Success -> {
                    val confirmedTitle = remoteResult.data.title.ifBlank { cleanTitle }
                    videoDao.renameVideo(video.id, confirmedTitle, System.currentTimeMillis())
                    return LibraryOperationResult.Success(confirmedTitle)
                }

                is BackendResult.NotConnected -> {
                    return LibraryOperationResult.StorageUnavailable(
                        title = remoteResult.title,
                        detail = "Cannot rename cloud video \"${video.title}\" while backend storage is disconnected. ${remoteResult.detail}"
                    )
                }

                is BackendResult.ValidationError -> return LibraryOperationResult.Error(remoteResult.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(remoteResult.message)
            }
        }

        videoDao.renameVideo(video.id, cleanTitle, System.currentTimeMillis())
        return LibraryOperationResult.Success(cleanTitle)
    }

    /**
     * Manual user-confirmed deletion only. Never invoked automatically.
     * Deletes from remote permanent storage API first when a remoteAssetId exists.
     */
    suspend fun deleteVideo(video: LibraryVideoEntity): LibraryOperationResult<Unit> {
        val remoteId = video.remoteAssetId
        if (!remoteId.isNullOrBlank()) {
            when (val remoteResult = backendGateway.deleteAsset(remoteId)) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> {
                    return LibraryOperationResult.StorageUnavailable(
                        title = remoteResult.title,
                        detail = "Cannot delete cloud video \"${video.title}\" because permanent storage backend is unavailable. Your saved video was preserved."
                    )
                }

                is BackendResult.ValidationError -> return LibraryOperationResult.Error(remoteResult.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(remoteResult.message)
            }
        }
        videoDao.deleteVideoById(video.id)
        metadataExtractor.deleteThumbnailFile(video.thumbnailPath)
        return LibraryOperationResult.Success(Unit)
    }

    suspend fun submitDubbingJob(
        request: CreateDubbingJobRequest
    ): BackendResult<DubbingJobStatusResponse> = backendGateway.createDubbingJob(request)

    /**
     * Real MP4 download flow:
     * - Cloud asset -> requests private signed URL from GET v1/storage/assets/{assetId}/download
     *   and streams the actual MP4 to Downloads/AI Dub Studio/ via MediaStore.
     * - Local completed master -> copies verified MP4 to Downloads/AI Dub Studio/.
     * - Undubbed local import -> queries backend download API and honestly reports storage/dubbing
     *   not connected (never generates fake download links or dummy files).
     */
    suspend fun downloadVideoMp4(
        video: LibraryVideoEntity,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): LibraryOperationResult<Mp4DownloadResult.Success> {
        val remoteId = video.remoteAssetId
        if (!remoteId.isNullOrBlank()) {
            return when (val signedResult = backendGateway.getDownloadUrl(remoteId)) {
                is BackendResult.Success -> {
                    val downloadInfo = signedResult.data
                    val targetName = downloadInfo.fileName?.takeIf { it.isNotBlank() } ?: video.title
                    when (val dl = mp4DownloadManager.downloadRemoteMp4(
                        signedUrl = downloadInfo.downloadUrl,
                        desiredTitle = targetName,
                        onProgress = onProgress
                    )) {
                        is Mp4DownloadResult.Success -> {
                            videoDao.updateExportedMp4Uri(video.id, dl.savedUri, System.currentTimeMillis())
                            LibraryOperationResult.Success(dl)
                        }

                        is Mp4DownloadResult.Error -> LibraryOperationResult.Error(dl.message)
                    }
                }

                is BackendResult.NotConnected -> LibraryOperationResult.StorageUnavailable(
                    title = signedResult.title,
                    detail = signedResult.detail
                )

                is BackendResult.ValidationError -> LibraryOperationResult.Error(signedResult.message)
                is BackendResult.Failure -> LibraryOperationResult.Error(signedResult.message)
            }
        }

        if (LibraryPersistenceValidator.isVerifiedCompleted(video) && video.localUri.isNotBlank()) {
            return when (val export = mp4DownloadManager.exportLocalVideoToMp4Downloads(
                sourceUriString = video.localUri,
                desiredTitle = video.title,
                onProgress = onProgress
            )) {
                is Mp4DownloadResult.Success -> {
                    videoDao.updateExportedMp4Uri(video.id, export.savedUri, System.currentTimeMillis())
                    LibraryOperationResult.Success(export)
                }

                is Mp4DownloadResult.Error -> LibraryOperationResult.Error(export.message)
            }
        }

        // Not a completed permanently stored dubbed video yet — query backend honestly
        return when (val probe = backendGateway.getDownloadUrl("local_${video.id}")) {
            is BackendResult.NotConnected -> LibraryOperationResult.StorageUnavailable(
                title = "Completed Dubbed MP4 Unavailable",
                detail = "\"${video.title}\" has not been rendered and saved to permanent cloud storage yet. Connect your dubbing & permanent storage backend (GET v1/storage/assets/{id}/download) to generate and download dubbed MP4 masters. No fake download links are provided."
            )

            is BackendResult.Success -> {
                when (val dl = mp4DownloadManager.downloadRemoteMp4(
                    signedUrl = probe.data.downloadUrl,
                    desiredTitle = probe.data.fileName ?: video.title,
                    onProgress = onProgress
                )) {
                    is Mp4DownloadResult.Success -> {
                        videoDao.updateExportedMp4Uri(video.id, dl.savedUri, System.currentTimeMillis())
                        LibraryOperationResult.Success(dl)
                    }

                    is Mp4DownloadResult.Error -> LibraryOperationResult.Error(dl.message)
                }
            }

            is BackendResult.ValidationError -> LibraryOperationResult.Error(probe.message)
            is BackendResult.Failure -> LibraryOperationResult.Error(probe.message)
        }
    }

    suspend fun requestDownload(video: LibraryVideoEntity): BackendResult<SignedDownloadResponse> {
        return backendGateway.getDownloadUrl(video.remoteAssetId ?: "local_${video.id}")
    }

    suspend fun detectSpokenLanguage(
        assetId: String,
        audioTrackInfo: AudioTrackInfo
    ): BackendResult<LanguageDetectionResponse> {
        return backendGateway.detectLanguage(
            LanguageDetectionRequest(
                assetId = assetId,
                audioMimeType = audioTrackInfo.mimeType,
                sampleRateHz = audioTrackInfo.sampleRateHz,
                channelCount = audioTrackInfo.channelCount,
                durationSeconds = audioTrackInfo.durationSeconds
            )
        )
    }

    suspend fun requestSubtitlesTranscription(
        assetId: String,
        sourceLanguageCode: String,
        autoDetect: Boolean
    ): BackendResult<SpeechToTextResponse> {
        return backendGateway.transcribe(
            SpeechToTextRequest(
                assetId = assetId,
                sourceLanguageCode = sourceLanguageCode,
                autoDetect = autoDetect
            )
        )
    }
}

class SeriesRepository(
    private val seriesDao: SeriesDao,
    private val metadataExtractor: VideoMetadataExtractor,
    private val backendGateway: DubbingBackendGateway,
    private val mp4DownloadManager: Mp4DownloadManager
) {
    val allSeries: Flow<List<SeriesWithSeasons>> = seriesDao.observeAllSeriesWithSeasons()

    fun observeSeries(seriesId: Long): Flow<SeriesWithSeasons?> =
        seriesDao.observeSeriesWithSeasons(seriesId)

    /**
     * Syncs persistent Series -> Season -> Episode hierarchy from GET v1/series.
     * Never automatically deletes locally saved series or episodes.
     */
    suspend fun syncSeriesFromBackend(): LibraryOperationResult<Int> {
        return when (val result = backendGateway.syncSeriesCatalog()) {
            is BackendResult.Success -> {
                var count = 0
                for (remoteSeries in result.data) {
                    upsertRemoteSeriesHierarchy(remoteSeries)
                    count++
                }
                LibraryOperationResult.Success(count)
            }

            is BackendResult.NotConnected -> LibraryOperationResult.StorageUnavailable(
                title = result.title,
                detail = result.detail
            )

            is BackendResult.ValidationError -> LibraryOperationResult.Error(result.message)
            is BackendResult.Failure -> LibraryOperationResult.Error(result.message)
        }
    }

    private suspend fun upsertRemoteSeriesHierarchy(remote: RemoteSeriesDto) {
        val existingSeries = seriesDao.getSeriesByRemoteId(remote.seriesId)
        val localSeriesId = if (existingSeries != null) {
            seriesDao.updateSeries(
                existingSeries.copy(
                    title = remote.title,
                    description = remote.description,
                    posterUri = remote.posterUrl ?: existingSeries.posterUri,
                    defaultSourceLanguage = remote.defaultSourceLanguage,
                    defaultTargetLanguage = remote.defaultTargetLanguage,
                    updatedAt = remote.updatedAtEpochMs.coerceAtLeast(System.currentTimeMillis())
                )
            )
            existingSeries.id
        } else {
            seriesDao.insertSeries(
                SeriesEntity(
                    title = remote.title,
                    description = remote.description,
                    posterUri = remote.posterUrl,
                    defaultSourceLanguage = remote.defaultSourceLanguage,
                    defaultTargetLanguage = remote.defaultTargetLanguage,
                    remoteSeriesId = remote.seriesId,
                    createdAt = if (remote.createdAtEpochMs > 0L) remote.createdAtEpochMs else System.currentTimeMillis(),
                    updatedAt = if (remote.updatedAtEpochMs > 0L) remote.updatedAtEpochMs else System.currentTimeMillis()
                )
            )
        }

        for (remoteSeason in remote.seasons) {
            val existingSeason = seriesDao.getSeasonByRemoteId(remoteSeason.seasonId)
            val localSeasonId = if (existingSeason != null) {
                seriesDao.updateSeason(
                    existingSeason.copy(
                        seasonNumber = remoteSeason.seasonNumber,
                        title = remoteSeason.title,
                        updatedAt = remoteSeason.updatedAtEpochMs.coerceAtLeast(System.currentTimeMillis())
                    )
                )
                existingSeason.id
            } else {
                seriesDao.insertSeason(
                    SeasonEntity(
                        seriesId = localSeriesId,
                        seasonNumber = remoteSeason.seasonNumber,
                        title = remoteSeason.title,
                        remoteSeasonId = remoteSeason.seasonId,
                        createdAt = if (remoteSeason.createdAtEpochMs > 0L) remoteSeason.createdAtEpochMs else System.currentTimeMillis(),
                        updatedAt = if (remoteSeason.updatedAtEpochMs > 0L) remoteSeason.updatedAtEpochMs else System.currentTimeMillis()
                    )
                )
            }

            for (remoteEp in remoteSeason.episodes) {
                upsertRemoteEpisode(localSeasonId, remoteEp)
            }
        }
    }

    private suspend fun upsertRemoteEpisode(localSeasonId: Long, remoteEp: RemoteEpisodeDto) {
        val existingEp = seriesDao.getEpisodeByRemoteId(remoteEp.episodeId)
        val parsedStatus = runCatching { DubbingStatus.valueOf(remoteEp.dubbingStatus.uppercase()) }
            .getOrDefault(DubbingStatus.LOCAL_IMPORTED)
        val safeStatus = if (parsedStatus == DubbingStatus.COMPLETED &&
            (!remoteEp.dubbedSavedPermanently || remoteEp.dubbedStorageUrl.isNullOrBlank())
        ) {
            DubbingStatus.FAILED
        } else {
            parsedStatus
        }

        if (existingEp != null) {
            seriesDao.updateEpisode(
                existingEp.copy(
                    seasonId = localSeasonId,
                    episodeNumber = remoteEp.episodeNumber,
                    title = remoteEp.title,
                    description = remoteEp.description,
                    durationSeconds = if (remoteEp.durationSeconds > 0L) remoteEp.durationSeconds else existingEp.durationSeconds,
                    fileSizeBytes = if (remoteEp.fileSizeBytes > 0L) remoteEp.fileSizeBytes else existingEp.fileSizeBytes,
                    originalRemoteAssetId = remoteEp.originalAssetId ?: existingEp.originalRemoteAssetId,
                    originalStorageUrl = remoteEp.originalStorageUrl ?: existingEp.originalStorageUrl,
                    sourceLanguageCode = remoteEp.sourceLanguageCode,
                    targetLanguageCode = remoteEp.targetLanguageCode,
                    dubbingStatus = safeStatus.name,
                    remoteJobId = remoteEp.jobId ?: existingEp.remoteJobId,
                    dubbedRemoteAssetId = remoteEp.dubbedAssetId ?: existingEp.dubbedRemoteAssetId,
                    dubbedStorageUrl = remoteEp.dubbedStorageUrl ?: existingEp.dubbedStorageUrl,
                    dubbedThumbnailUrl = remoteEp.dubbedThumbnailUrl ?: existingEp.dubbedThumbnailUrl,
                    dubbedSavedPermanently = remoteEp.dubbedSavedPermanently && !remoteEp.dubbedStorageUrl.isNullOrBlank(),
                    updatedAt = remoteEp.updatedAtEpochMs.coerceAtLeast(System.currentTimeMillis())
                )
            )
        } else {
            seriesDao.insertEpisode(
                EpisodeEntity(
                    seasonId = localSeasonId,
                    episodeNumber = remoteEp.episodeNumber,
                    title = remoteEp.title,
                    description = remoteEp.description,
                    durationSeconds = remoteEp.durationSeconds,
                    fileSizeBytes = remoteEp.fileSizeBytes,
                    originalRemoteAssetId = remoteEp.originalAssetId,
                    originalStorageUrl = remoteEp.originalStorageUrl,
                    sourceLanguageCode = remoteEp.sourceLanguageCode,
                    targetLanguageCode = remoteEp.targetLanguageCode,
                    dubbingStatus = safeStatus.name,
                    remoteJobId = remoteEp.jobId,
                    dubbedRemoteAssetId = remoteEp.dubbedAssetId,
                    dubbedStorageUrl = remoteEp.dubbedStorageUrl,
                    dubbedThumbnailUrl = remoteEp.dubbedThumbnailUrl,
                    dubbedSavedPermanently = remoteEp.dubbedSavedPermanently && !remoteEp.dubbedStorageUrl.isNullOrBlank(),
                    remoteEpisodeId = remoteEp.episodeId,
                    createdAt = if (remoteEp.createdAtEpochMs > 0L) remoteEp.createdAtEpochMs else System.currentTimeMillis(),
                    updatedAt = if (remoteEp.updatedAtEpochMs > 0L) remoteEp.updatedAtEpochMs else System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun createSeries(
        title: String,
        description: String,
        posterUri: String?,
        defaultSourceLanguage: String,
        defaultTargetLanguage: String
    ): Result<Long> {
        val cleanTitle = SeriesValidationEngine.validateSeriesTitle(title).getOrElse {
            return Result.failure(it)
        }
        val cleanDesc = description.trim().take(SeriesValidationEngine.MAX_DESCRIPTION_LENGTH)
        val now = System.currentTimeMillis()

        // Attempt remote creation when backend is connected (falls back cleanly to Room SQLite when unconfigured)
        val remoteId = when (val res = backendGateway.createRemoteSeries(
            CreateSeriesRequest(
                title = cleanTitle,
                description = cleanDesc,
                posterUrl = posterUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                defaultSourceLanguage = defaultSourceLanguage,
                defaultTargetLanguage = defaultTargetLanguage
            )
        )) {
            is BackendResult.Success -> res.data.seriesId
            else -> null
        }

        val seriesId = seriesDao.insertSeries(
            SeriesEntity(
                title = cleanTitle,
                description = cleanDesc,
                posterUri = posterUri,
                defaultSourceLanguage = defaultSourceLanguage,
                defaultTargetLanguage = defaultTargetLanguage,
                remoteSeriesId = remoteId,
                createdAt = now,
                updatedAt = now
            )
        )
        // Automatically create Season 1 for immediate usability
        val remoteSeasonId = if (remoteId != null) {
            when (val sRes = backendGateway.createRemoteSeason(remoteId, CreateSeasonRequest(1, "Season 1"))) {
                is BackendResult.Success -> sRes.data.seasonId
                else -> null
            }
        } else {
            null
        }
        seriesDao.insertSeason(
            SeasonEntity(
                seriesId = seriesId,
                seasonNumber = 1,
                title = "Season 1",
                remoteSeasonId = remoteSeasonId,
                createdAt = now,
                updatedAt = now
            )
        )
        return Result.success(seriesId)
    }

    suspend fun renameSeries(
        series: SeriesEntity,
        newTitle: String,
        newDescription: String,
        newPosterUri: String? = series.posterUri
    ): LibraryOperationResult<String> {
        val cleanTitle = SeriesValidationEngine.validateSeriesTitle(newTitle).getOrElse {
            return LibraryOperationResult.Error(it.message ?: "Invalid series title.")
        }
        val cleanDesc = newDescription.trim().take(SeriesValidationEngine.MAX_DESCRIPTION_LENGTH)

        val remoteId = series.remoteSeriesId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.updateRemoteSeries(
                remoteId,
                UpdateSeriesRequest(
                    title = cleanTitle,
                    description = cleanDesc,
                    posterUrl = newPosterUri?.takeIf { it.startsWith("http", ignoreCase = true) }
                )
            )) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(res.title, res.detail)
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }

        seriesDao.updateSeries(
            series.copy(
                title = cleanTitle,
                description = cleanDesc,
                posterUri = newPosterUri,
                updatedAt = System.currentTimeMillis()
            )
        )
        return LibraryOperationResult.Success(cleanTitle)
    }

    suspend fun deleteSeries(series: SeriesEntity): LibraryOperationResult<Unit> {
        val remoteId = series.remoteSeriesId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.deleteRemoteSeries(remoteId)) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(
                    title = res.title,
                    detail = "Cannot delete cloud series \"${series.title}\" while backend is disconnected. Your series data was preserved."
                )
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }
        seriesDao.deleteSeriesById(series.id)
        return LibraryOperationResult.Success(Unit)
    }

    suspend fun addSeason(series: SeriesEntity, seasonNumber: Int, title: String): Result<Long> {
        val safeNumber = seasonNumber.coerceAtLeast(1)
        val safeTitle = SeriesValidationEngine.validateSeasonTitle(title, safeNumber).getOrElse {
            return Result.failure(it)
        }
        val now = System.currentTimeMillis()
        val remoteSeasonId = series.remoteSeriesId?.let { remoteSeriesId ->
            when (val res = backendGateway.createRemoteSeason(
                remoteSeriesId,
                CreateSeasonRequest(seasonNumber = safeNumber, title = safeTitle)
            )) {
                is BackendResult.Success -> res.data.seasonId
                else -> null
            }
        }
        val id = seriesDao.insertSeason(
            SeasonEntity(
                seriesId = series.id,
                seasonNumber = safeNumber,
                title = safeTitle,
                remoteSeasonId = remoteSeasonId,
                createdAt = now,
                updatedAt = now
            )
        )
        return Result.success(id)
    }

    suspend fun renameSeason(season: SeasonEntity, newTitle: String): LibraryOperationResult<String> {
        val cleanTitle = SeriesValidationEngine.validateSeasonTitle(newTitle, season.seasonNumber).getOrElse {
            return LibraryOperationResult.Error(it.message ?: "Invalid season title.")
        }
        val remoteId = season.remoteSeasonId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.updateRemoteSeason(remoteId, UpdateSeasonRequest(cleanTitle))) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(res.title, res.detail)
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }
        seriesDao.renameSeason(season.id, cleanTitle, System.currentTimeMillis())
        return LibraryOperationResult.Success(cleanTitle)
    }

    suspend fun deleteSeason(season: SeasonEntity): LibraryOperationResult<Unit> {
        val remoteId = season.remoteSeasonId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.deleteRemoteSeason(remoteId)) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(res.title, res.detail)
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }
        seriesDao.deleteSeasonById(season.id)
        return LibraryOperationResult.Success(Unit)
    }

    suspend fun addEpisode(
        season: SeasonEntity,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLanguageCode: String,
        targetLanguageCode: String,
        videoUri: Uri?
    ): Result<Long> {
        val validated = SeriesValidationEngine.validateEpisode(episodeNumber, title, description)
            .getOrElse { return Result.failure(it) }

        val extracted = if (videoUri != null) {
            when (val inspected = metadataExtractor.inspect(videoUri)) {
                is VideoInspectionResult.Error -> return Result.failure(IllegalArgumentException(inspected.message))
                is VideoInspectionResult.Success -> {
                    BackendValidationLimits.validateDurationSeconds(inspected.metadata.durationSeconds)
                        ?.let { err -> return Result.failure(IllegalArgumentException(err)) }
                    inspected.metadata
                }
            }
        } else {
            null
        }

        val now = System.currentTimeMillis()
        val remoteEpisodeId = season.remoteSeasonId?.let { remoteSeasonId ->
            when (val res = backendGateway.createRemoteEpisode(
                remoteSeasonId,
                CreateEpisodeRequest(
                    episodeNumber = validated.episodeNumber,
                    title = validated.title,
                    description = validated.description,
                    sourceLanguageCode = sourceLanguageCode,
                    targetLanguageCode = targetLanguageCode,
                    durationSeconds = extracted?.durationSeconds ?: 0L,
                    fileSizeBytes = extracted?.fileSizeBytes ?: 0L
                )
            )) {
                is BackendResult.Success -> res.data.episodeId
                else -> null
            }
        }

        val id = seriesDao.insertEpisode(
            EpisodeEntity(
                seasonId = season.id,
                episodeNumber = validated.episodeNumber,
                title = validated.title,
                description = validated.description,
                videoUri = extracted?.uri,
                thumbnailPath = extracted?.thumbnailPath,
                durationSeconds = extracted?.durationSeconds ?: 0L,
                fileSizeBytes = extracted?.fileSizeBytes ?: 0L,
                sourceLanguageCode = sourceLanguageCode,
                targetLanguageCode = targetLanguageCode,
                dubbingStatus = DubbingStatus.LOCAL_IMPORTED.name,
                remoteEpisodeId = remoteEpisodeId,
                createdAt = now,
                updatedAt = now
            )
        )
        return Result.success(id)
    }

    suspend fun updateEpisodeDetails(
        episode: EpisodeEntity,
        newSeasonId: Long,
        episodeNumber: Int,
        title: String,
        description: String,
        sourceLanguageCode: String,
        targetLanguageCode: String
    ): LibraryOperationResult<EpisodeEntity> {
        val validated = SeriesValidationEngine.validateEpisode(episodeNumber, title, description)
            .getOrElse { return LibraryOperationResult.Error(it.message ?: "Invalid episode details.") }

        val remoteId = episode.remoteEpisodeId
        if (!remoteId.isNullOrBlank()) {
            val targetSeasonRemoteId = seriesDao.getSeasonById(newSeasonId)?.remoteSeasonId
            when (val res = backendGateway.updateRemoteEpisode(
                remoteId,
                UpdateEpisodeRequest(
                    seasonId = targetSeasonRemoteId,
                    episodeNumber = validated.episodeNumber,
                    title = validated.title,
                    description = validated.description,
                    sourceLanguageCode = sourceLanguageCode,
                    targetLanguageCode = targetLanguageCode
                )
            )) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(res.title, res.detail)
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }

        val updated = episode.copy(
            seasonId = newSeasonId,
            episodeNumber = validated.episodeNumber,
            title = validated.title,
            description = validated.description,
            sourceLanguageCode = sourceLanguageCode,
            targetLanguageCode = targetLanguageCode,
            updatedAt = System.currentTimeMillis()
        )
        seriesDao.updateEpisode(updated)
        return LibraryOperationResult.Success(updated)
    }

    /**
     * Attaches a real device video file as the episode's Original Video record, enforcing
     * the exact 21,600-second (6-hour) duration limit and extracting thumbnail, duration, and size.
     */
    suspend fun attachOriginalVideoToEpisode(
        episode: EpisodeEntity,
        videoUri: Uri
    ): Result<EpisodeEntity> {
        val inspected = when (val res = metadataExtractor.inspect(videoUri)) {
            is VideoInspectionResult.Error -> return Result.failure(IllegalArgumentException(res.message))
            is VideoInspectionResult.Success -> res.metadata
        }
        BackendValidationLimits.validateDurationSeconds(inspected.durationSeconds)?.let { err ->
            return Result.failure(IllegalArgumentException(err))
        }
        val oldThumb = episode.thumbnailPath
        val updated = episode.copy(
            videoUri = inspected.uri,
            thumbnailPath = inspected.thumbnailPath ?: episode.thumbnailPath,
            durationSeconds = inspected.durationSeconds,
            fileSizeBytes = inspected.fileSizeBytes,
            dubbingStatus = if (SeriesValidationEngine.hasPlayableDubbedVideo(episode)) {
                episode.dubbingStatus
            } else {
                DubbingStatus.LOCAL_IMPORTED.name
            },
            updatedAt = System.currentTimeMillis()
        )
        seriesDao.updateEpisode(updated)
        if (oldThumb != null && oldThumb != updated.thumbnailPath) {
            metadataExtractor.deleteThumbnailFile(oldThumb)
        }
        return Result.success(updated)
    }

    /**
     * Real MP4 download for an episode's Dubbed Video record. Never fabricates a dubbed download
     * when the episode has not been dubbed and saved to permanent storage yet.
     */
    suspend fun downloadDubbedEpisode(
        episode: EpisodeEntity,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): LibraryOperationResult<Mp4DownloadResult.Success> {
        val dubbedRemoteId = episode.dubbedRemoteAssetId
        if (!dubbedRemoteId.isNullOrBlank()) {
            return when (val signedResult = backendGateway.getDownloadUrl(dubbedRemoteId)) {
                is BackendResult.Success -> {
                    val fileName = signedResult.data.fileName?.takeIf { it.isNotBlank() }
                        ?: "EP${episode.episodeNumber}_${episode.title}_dubbed"
                    when (val dl = mp4DownloadManager.downloadRemoteMp4(
                        signedUrl = signedResult.data.downloadUrl,
                        desiredTitle = fileName,
                        onProgress = onProgress
                    )) {
                        is Mp4DownloadResult.Success -> {
                            seriesDao.updateEpisodeDubbedExportUri(episode.id, dl.savedUri, System.currentTimeMillis())
                            LibraryOperationResult.Success(dl)
                        }

                        is Mp4DownloadResult.Error -> LibraryOperationResult.Error(dl.message)
                    }
                }

                is BackendResult.NotConnected -> LibraryOperationResult.StorageUnavailable(
                    title = signedResult.title,
                    detail = signedResult.detail
                )

                is BackendResult.ValidationError -> LibraryOperationResult.Error(signedResult.message)
                is BackendResult.Failure -> LibraryOperationResult.Error(signedResult.message)
            }
        }

        if (SeriesValidationEngine.hasPlayableDubbedVideo(episode) && !episode.dubbedVideoUri.isNullOrBlank()) {
            return when (val export = mp4DownloadManager.exportLocalVideoToMp4Downloads(
                sourceUriString = episode.dubbedVideoUri,
                desiredTitle = "EP${episode.episodeNumber}_${episode.title}_dubbed",
                onProgress = onProgress
            )) {
                is Mp4DownloadResult.Success -> {
                    seriesDao.updateEpisodeDubbedExportUri(episode.id, export.savedUri, System.currentTimeMillis())
                    LibraryOperationResult.Success(export)
                }

                is Mp4DownloadResult.Error -> LibraryOperationResult.Error(export.message)
            }
        }

        return LibraryOperationResult.StorageUnavailable(
            title = "Dubbed Episode Video Not Available Yet",
            detail = "EP ${episode.episodeNumber} — \"${episode.title}\" does not have a completed dubbed video saved in permanent storage yet. Run Start Dubbing with a connected backend pipeline first. No fake download link was created."
        )
    }

    suspend fun deleteEpisode(episode: EpisodeEntity): LibraryOperationResult<Unit> {
        val remoteId = episode.remoteEpisodeId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.deleteRemoteEpisode(remoteId)) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(
                    title = res.title,
                    detail = "Cannot delete cloud episode \"${episode.title}\" while backend storage is disconnected."
                )
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }
        seriesDao.deleteEpisodeById(episode.id)
        metadataExtractor.deleteThumbnailFile(episode.thumbnailPath)
        return LibraryOperationResult.Success(Unit)
    }
}

class VoiceProfileRepository(
    private val dao: CharacterVoiceProfileDao,
    private val seriesDao: SeriesDao,
    private val backendGateway: DubbingBackendGateway
) {
    val allProfiles: Flow<List<CharacterVoiceProfileEntity>> = dao.observeAllProfiles()

    fun observeProfilesForSeries(seriesId: Long): Flow<List<CharacterVoiceProfileEntity>> =
        dao.observeProfilesForSeries(seriesId)

    suspend fun getProfilesForSeries(seriesId: Long): List<CharacterVoiceProfileEntity> =
        dao.getProfilesForSeries(seriesId)

    suspend fun syncProfilesFromBackend(remoteSeriesId: String? = null): LibraryOperationResult<Int> {
        return when (val result = backendGateway.syncCharacterVoiceProfiles(remoteSeriesId)) {
            is BackendResult.Success -> {
                var syncedCount = 0
                for (remote in result.data) {
                    val linkedLocalSeries = remote.seriesId?.let { seriesDao.getSeriesByRemoteId(it) }
                    val existing = dao.getProfileByRemoteId(remote.characterId)
                    val now = System.currentTimeMillis()
                    if (existing != null) {
                        dao.updateProfile(
                            existing.copy(
                                characterName = remote.characterName,
                                seriesId = linkedLocalSeries?.id ?: existing.seriesId,
                                seriesTag = linkedLocalSeries?.title ?: remote.seriesTitle.ifBlank { existing.seriesTag },
                                avatarUri = remote.avatarUrl ?: existing.avatarUri,
                                providerName = remote.providerName,
                                ttsVoiceId = remote.voiceId,
                                voiceName = remote.voiceName.ifBlank { remote.voiceId },
                                gender = remote.gender,
                                languageCode = remote.targetLanguageCode,
                                pitch = remote.pitch,
                                speed = remote.speed,
                                voiceStyle = remote.voiceStyle ?: existing.voiceStyle,
                                supportsPitch = remote.supportsPitch,
                                supportsSpeed = remote.supportsSpeed,
                                supportsStyle = remote.supportsStyle,
                                extraSettingsJson = remote.extraSettingsJson,
                                assignedSpeakerLabel = remote.assignedSpeakerLabel,
                                notes = remote.notes,
                                remoteSeriesId = remote.seriesId ?: existing.remoteSeriesId,
                                updatedAt = remote.updatedAtEpochMs.coerceAtLeast(now)
                            )
                        )
                    } else {
                        dao.insertProfile(
                            CharacterVoiceProfileEntity(
                                characterName = remote.characterName,
                                seriesId = linkedLocalSeries?.id,
                                seriesTag = linkedLocalSeries?.title ?: remote.seriesTitle,
                                avatarUri = remote.avatarUrl,
                                providerName = remote.providerName,
                                ttsVoiceId = remote.voiceId,
                                voiceName = remote.voiceName.ifBlank { remote.voiceId },
                                gender = remote.gender,
                                languageCode = remote.targetLanguageCode,
                                pitch = remote.pitch,
                                speed = remote.speed,
                                voiceStyle = remote.voiceStyle ?: com.example.data.model.VoiceStyle.NEUTRAL.name,
                                supportsPitch = remote.supportsPitch,
                                supportsSpeed = remote.supportsSpeed,
                                supportsStyle = remote.supportsStyle,
                                extraSettingsJson = remote.extraSettingsJson,
                                assignedSpeakerLabel = remote.assignedSpeakerLabel,
                                notes = remote.notes,
                                remoteProfileId = remote.characterId,
                                remoteSeriesId = remote.seriesId,
                                createdAt = if (remote.createdAtEpochMs > 0L) remote.createdAtEpochMs else now,
                                updatedAt = if (remote.updatedAtEpochMs > 0L) remote.updatedAtEpochMs else now
                            )
                        )
                    }
                    syncedCount++
                }
                LibraryOperationResult.Success(syncedCount)
            }

            is BackendResult.NotConnected -> LibraryOperationResult.StorageUnavailable(
                title = result.title,
                detail = result.detail
            )

            is BackendResult.ValidationError -> LibraryOperationResult.Error(result.message)
            is BackendResult.Failure -> LibraryOperationResult.Error(result.message)
        }
    }

    suspend fun saveOrUpdateProfile(
        existingId: Long = 0L,
        existingRemoteProfileId: String? = null,
        characterName: String,
        seriesId: Long?,
        seriesTag: String,
        avatarUri: String?,
        providerName: String,
        ttsVoiceId: String,
        voiceName: String,
        gender: String,
        languageCode: String,
        pitch: Float,
        speed: Float,
        voiceStyle: String,
        supportsPitch: Boolean,
        supportsSpeed: Boolean,
        supportsStyle: Boolean,
        assignedSpeakerLabel: String,
        notes: String
    ): LibraryOperationResult<CharacterVoiceProfileEntity> {
        val validated = com.example.data.voices.CharacterVoiceValidationEngine.validateInput(
            characterName = characterName,
            providerName = providerName,
            ttsVoiceId = ttsVoiceId,
            voiceName = voiceName,
            languageCode = languageCode,
            pitch = pitch,
            speed = speed,
            assignedSpeakerLabel = assignedSpeakerLabel,
            notes = notes
        ).getOrElse { ex ->
            return LibraryOperationResult.Error(ex.message ?: "Invalid character profile.")
        }

        val linkedSeries = seriesId?.let { seriesDao.getSeriesById(it) }
        val resolvedSeriesTag = linkedSeries?.title ?: seriesTag.trim()
        val resolvedRemoteSeriesId = linkedSeries?.remoteSeriesId
        val remoteAvatar = avatarUri?.takeIf { it.startsWith("http", ignoreCase = true) }
        val now = System.currentTimeMillis()

        val resolvedRemoteProfileId: String? = if (!existingRemoteProfileId.isNullOrBlank()) {
            when (val res = backendGateway.updateRemoteCharacterVoiceProfile(
                profileId = existingRemoteProfileId,
                request = com.example.backend.UpdateCharacterVoiceProfileRequest(
                    seriesId = resolvedRemoteSeriesId,
                    seriesTitle = resolvedSeriesTag,
                    characterName = validated.characterName,
                    avatarUrl = remoteAvatar,
                    providerName = validated.providerName,
                    voiceId = validated.ttsVoiceId,
                    voiceName = validated.voiceName,
                    gender = gender,
                    targetLanguageCode = validated.languageCode,
                    pitch = validated.pitch,
                    speed = validated.speed,
                    voiceStyle = if (supportsStyle) voiceStyle else null,
                    supportsPitch = supportsPitch,
                    supportsSpeed = supportsSpeed,
                    supportsStyle = supportsStyle,
                    assignedSpeakerLabel = validated.assignedSpeakerLabel,
                    notes = validated.notes
                )
            )) {
                is BackendResult.Success -> res.data.characterId
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(res.title, res.detail)
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        } else {
            when (val res = backendGateway.createRemoteCharacterVoiceProfile(
                com.example.backend.CreateCharacterVoiceProfileRequest(
                    seriesId = resolvedRemoteSeriesId,
                    seriesTitle = resolvedSeriesTag,
                    characterName = validated.characterName,
                    avatarUrl = remoteAvatar,
                    providerName = validated.providerName,
                    voiceId = validated.ttsVoiceId,
                    voiceName = validated.voiceName,
                    gender = gender,
                    targetLanguageCode = validated.languageCode,
                    pitch = validated.pitch,
                    speed = validated.speed,
                    voiceStyle = if (supportsStyle) voiceStyle else null,
                    supportsPitch = supportsPitch,
                    supportsSpeed = supportsSpeed,
                    supportsStyle = supportsStyle,
                    assignedSpeakerLabel = validated.assignedSpeakerLabel,
                    notes = validated.notes
                )
            )) {
                is BackendResult.Success -> res.data.characterId
                else -> null
            }
        }

        val existingEntity = if (existingId != 0L) dao.getProfileById(existingId) else null
        val entity = CharacterVoiceProfileEntity(
            id = existingId,
            characterName = validated.characterName,
            seriesId = linkedSeries?.id ?: seriesId,
            seriesTag = resolvedSeriesTag,
            avatarUri = avatarUri,
            providerName = validated.providerName,
            ttsVoiceId = validated.ttsVoiceId,
            voiceName = validated.voiceName,
            gender = gender,
            languageCode = validated.languageCode,
            pitch = validated.pitch,
            speed = validated.speed,
            voiceStyle = voiceStyle,
            supportsPitch = supportsPitch,
            supportsSpeed = supportsSpeed,
            supportsStyle = supportsStyle,
            assignedSpeakerLabel = validated.assignedSpeakerLabel,
            notes = validated.notes,
            remoteProfileId = resolvedRemoteProfileId,
            remoteSeriesId = resolvedRemoteSeriesId,
            createdAt = existingEntity?.createdAt ?: now,
            updatedAt = now
        )

        val savedId = if (existingId == 0L) {
            dao.insertProfile(entity)
        } else {
            dao.updateProfile(entity)
            existingId
        }
        return LibraryOperationResult.Success(entity.copy(id = savedId))
    }

    suspend fun assignSpeakerToProfile(
        profile: CharacterVoiceProfileEntity,
        speakerLabel: String
    ): LibraryOperationResult<CharacterVoiceProfileEntity> {
        val cleanSpeaker = speakerLabel.trim()
            .replace(Regex("\\s+"), " ")
            .take(com.example.data.voices.CharacterVoiceValidationEngine.MAX_SPEAKER_LABEL_LENGTH)
        val remoteId = profile.remoteProfileId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.updateRemoteCharacterVoiceProfile(
                profileId = remoteId,
                request = com.example.backend.UpdateCharacterVoiceProfileRequest(
                    seriesId = profile.remoteSeriesId,
                    seriesTitle = profile.seriesTag,
                    characterName = profile.characterName,
                    avatarUrl = profile.avatarUri?.takeIf { it.startsWith("http", ignoreCase = true) },
                    providerName = profile.providerName,
                    voiceId = profile.ttsVoiceId,
                    voiceName = profile.voiceName,
                    gender = profile.gender,
                    targetLanguageCode = profile.languageCode,
                    pitch = profile.pitch,
                    speed = profile.speed,
                    voiceStyle = if (profile.supportsStyle) profile.voiceStyle else null,
                    supportsPitch = profile.supportsPitch,
                    supportsSpeed = profile.supportsSpeed,
                    supportsStyle = profile.supportsStyle,
                    assignedSpeakerLabel = cleanSpeaker,
                    notes = profile.notes
                )
            )) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(res.title, res.detail)
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }
        val now = System.currentTimeMillis()
        dao.updateAssignedSpeaker(profile.id, cleanSpeaker, now)
        return LibraryOperationResult.Success(profile.copy(assignedSpeakerLabel = cleanSpeaker, updatedAt = now))
    }

    suspend fun deleteProfile(profile: CharacterVoiceProfileEntity): LibraryOperationResult<Unit> {
        val remoteId = profile.remoteProfileId
        if (!remoteId.isNullOrBlank()) {
            when (val res = backendGateway.deleteRemoteCharacterVoiceProfile(remoteId)) {
                is BackendResult.Success -> Unit
                is BackendResult.NotConnected -> return LibraryOperationResult.StorageUnavailable(
                    title = res.title,
                    detail = "Cannot delete cloud character profile \"${profile.characterName}\" while backend is disconnected. Your character profile was preserved."
                )
                is BackendResult.ValidationError -> return LibraryOperationResult.Error(res.message)
                is BackendResult.Failure -> return LibraryOperationResult.Error(res.message)
            }
        }
        dao.deleteProfileById(profile.id)
        return LibraryOperationResult.Success(Unit)
    }

    suspend fun previewVoice(voiceId: String, languageCode: String): BackendResult<String> =
        backendGateway.previewVoiceSample(voiceId, languageCode)
}

class EpisodeVoiceMatchingRepository(
    private val matchingDao: com.example.data.local.EpisodeVoiceMatchingDao,
    private val backendGateway: DubbingBackendGateway
) {
    suspend fun loadForEpisode(
        currentEpisodeId: Long
    ): Pair<com.example.data.local.EpisodeVoiceMatchingEntity?, List<com.example.data.local.EpisodeSpeakerAssignmentEntity>> {
        val matching = matchingDao.getMatchingForEpisode(currentEpisodeId)
        val assignments = matchingDao.getAssignmentsForEpisode(currentEpisodeId)
        return matching to assignments
    }

    suspend fun detectSpeakers(
        request: com.example.backend.SpeakerDiarizationRequest
    ): BackendResult<com.example.backend.SpeakerDiarizationResponse> =
        backendGateway.detectEpisodeSpeakers(request)

    suspend fun persistMatchingAndAssignments(
        matching: com.example.data.local.EpisodeVoiceMatchingEntity,
        assignments: List<com.example.data.local.EpisodeSpeakerAssignmentEntity>,
        remoteEpisodeId: String? = null,
        remoteReferenceEpisodeId: String? = null,
        confirmedDtos: List<com.example.backend.SpeakerVoiceAssignmentDto> = emptyList()
    ): BackendResult<com.example.backend.RemoteEpisodeVoiceMatchingDto?> {
        val existing = matchingDao.getMatchingForEpisode(matching.currentEpisodeId)
        val mergedMatching = matching.copy(
            id = existing?.id ?: matching.id,
            remoteMatchingId = matching.remoteMatchingId ?: existing?.remoteMatchingId,
            updatedAt = System.currentTimeMillis()
        )
        matchingDao.upsertMatching(mergedMatching)
        matchingDao.replaceAssignmentsForEpisode(matching.currentEpisodeId, assignments)

        if (matching.assignmentsConfirmed && confirmedDtos.isNotEmpty() && !remoteEpisodeId.isNullOrBlank()) {
            val remoteResult = backendGateway.saveEpisodeVoiceMatching(
                episodeId = remoteEpisodeId,
                request = com.example.backend.SaveEpisodeVoiceMatchingRequest(
                    currentEpisodeId = remoteEpisodeId,
                    referenceEpisodeId = remoteReferenceEpisodeId ?: "local_ep_${matching.referenceEpisodeId}",
                    targetLanguageCode = matching.targetLanguageCode,
                    useReferenceAudio = matching.useReferenceAudio,
                    referenceAudioAssetId = matching.referenceAudioSourceUri,
                    assignments = confirmedDtos
                )
            )
            if (remoteResult is BackendResult.Success) {
                matchingDao.upsertMatching(
                    mergedMatching.copy(
                        remoteMatchingId = remoteResult.data.matchingId,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            return remoteResult
        }

        return BackendResult.Success(null)
    }
}

class SubtitleRepository(
    private val subtitleDao: com.example.data.local.EpisodeSubtitleDao,
    private val backendGateway: DubbingBackendGateway
) {
    val episodeIdsWithSubtitles: Flow<Set<Long>> =
        subtitleDao.observeEpisodeIdsWithSubtitles().map { it.toSet() }

    suspend fun loadEpisodeSubtitles(
        episodeId: Long
    ): Pair<com.example.data.local.EpisodeSubtitleTrackEntity?, List<com.example.data.subtitles.EditableSubtitleCue>> {
        val track = subtitleDao.getTrackForEpisode(episodeId)
        val rawCues = subtitleDao.getCuesForEpisode(episodeId)
        if (rawCues.isEmpty()) return track to emptyList()

        // Pair ORIGINAL and TRANSLATED cues by cueIndex + timing into EditableSubtitleCue rows
        val grouped = linkedMapOf<Int, MutableList<com.example.data.local.EpisodeSubtitleCueEntity>>()
        rawCues.forEach { entity ->
            grouped.getOrPut(entity.cueIndex) { mutableListOf() }.add(entity)
        }
        val editable = grouped.entries.sortedBy { it.key }.map { (idx, group) ->
            val orig = group.firstOrNull { it.trackType == com.example.data.subtitles.SubtitleTrackType.ORIGINAL.name }
            val trans = group.firstOrNull { it.trackType == com.example.data.subtitles.SubtitleTrackType.TRANSLATED.name }
            val timingSource = orig ?: trans ?: group.first()
            com.example.data.subtitles.EditableSubtitleCue(
                index = idx,
                startMs = timingSource.startMs,
                endMs = timingSource.endMs,
                originalText = orig?.text.orEmpty(),
                translatedText = trans?.text.orEmpty()
            )
        }
        return track to com.example.data.subtitles.SubtitleEngine.sortAndReindex(editable)
    }

    suspend fun saveEpisodeSubtitles(
        track: com.example.data.local.EpisodeSubtitleTrackEntity,
        cues: List<com.example.data.subtitles.EditableSubtitleCue>,
        remoteEpisodeId: String? = null
    ): BackendResult<com.example.backend.RemoteEpisodeSubtitlesDto?> {
        val validation = com.example.data.subtitles.SubtitleEngine.validateTrack(cues)
        if (validation is com.example.data.subtitles.SubtitleValidationResult.Invalid) {
            return BackendResult.ValidationError(validation.message)
        }
        val ordered = com.example.data.subtitles.SubtitleEngine.sortAndReindex(cues)
        val now = System.currentTimeMillis()
        val existingTrack = subtitleDao.getTrackForEpisode(track.episodeId)
        val mergedTrack = track.copy(
            id = existingTrack?.id ?: track.id,
            remoteTrackId = track.remoteTrackId ?: existingTrack?.remoteTrackId,
            updatedAt = now
        )

        val entities = mutableListOf<com.example.data.local.EpisodeSubtitleCueEntity>()
        val remoteDtos = mutableListOf<com.example.backend.PersistedSubtitleCueDto>()
        ordered.forEach { cue ->
            if (cue.originalText.isNotBlank()) {
                entities.add(
                    com.example.data.local.EpisodeSubtitleCueEntity(
                        episodeId = track.episodeId,
                        trackType = com.example.data.subtitles.SubtitleTrackType.ORIGINAL.name,
                        languageCode = track.sourceLanguageCode,
                        cueIndex = cue.index,
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        text = cue.originalText.trim(),
                        updatedAt = now
                    )
                )
                remoteDtos.add(
                    com.example.backend.PersistedSubtitleCueDto(
                        trackType = com.example.data.subtitles.SubtitleTrackType.ORIGINAL.name,
                        languageCode = track.sourceLanguageCode,
                        index = cue.index,
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        text = cue.originalText.trim()
                    )
                )
            }
            if (cue.translatedText.isNotBlank()) {
                entities.add(
                    com.example.data.local.EpisodeSubtitleCueEntity(
                        episodeId = track.episodeId,
                        trackType = com.example.data.subtitles.SubtitleTrackType.TRANSLATED.name,
                        languageCode = track.targetLanguageCode,
                        cueIndex = cue.index,
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        text = cue.translatedText.trim(),
                        updatedAt = now
                    )
                )
                remoteDtos.add(
                    com.example.backend.PersistedSubtitleCueDto(
                        trackType = com.example.data.subtitles.SubtitleTrackType.TRANSLATED.name,
                        languageCode = track.targetLanguageCode,
                        index = cue.index,
                        startMs = cue.startMs,
                        endMs = cue.endMs,
                        text = cue.translatedText.trim()
                    )
                )
            }
        }

        subtitleDao.upsertTrack(mergedTrack)
        subtitleDao.replaceCuesForEpisode(track.episodeId, entities)

        if (!remoteEpisodeId.isNullOrBlank()) {
            val remoteResult = backendGateway.saveEpisodeSubtitles(
                episodeId = remoteEpisodeId,
                request = com.example.backend.SaveEpisodeSubtitlesRequest(
                    episodeId = remoteEpisodeId,
                    sourceLanguageCode = track.sourceLanguageCode,
                    targetLanguageCode = track.targetLanguageCode,
                    displayMode = track.displayMode,
                    renderMode = track.renderMode,
                    cues = remoteDtos
                )
            )
            if (remoteResult is BackendResult.Success) {
                subtitleDao.upsertTrack(
                    mergedTrack.copy(
                        remoteTrackId = remoteResult.data.trackId,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            return remoteResult
        }

        return BackendResult.Success(null)
    }

    suspend fun requestSpeechToTextSubtitles(
        assetId: String,
        sourceLanguageCode: String,
        autoDetect: Boolean
    ): BackendResult<com.example.backend.SpeechToTextResponse> =
        backendGateway.transcribe(
            SpeechToTextRequest(
                assetId = assetId,
                sourceLanguageCode = sourceLanguageCode,
                autoDetect = autoDetect
            )
        )

    suspend fun requestTranslateSubtitles(
        transcriptId: String,
        sourceLanguageCode: String,
        targetLanguageCode: String,
        cues: List<com.example.data.subtitles.EditableSubtitleCue>
    ): BackendResult<com.example.backend.TranslationResponse> {
        val segments = cues.mapNotNull { cue ->
            if (cue.originalText.isBlank()) null
            else com.example.backend.SubtitleSegmentDto(
                index = cue.index,
                startMs = cue.startMs,
                endMs = cue.endMs,
                text = cue.originalText.trim()
            )
        }
        if (segments.isEmpty()) {
            return BackendResult.ValidationError("Add or generate original-language subtitles before translating.")
        }
        return backendGateway.translate(
            com.example.backend.TranslationRequest(
                transcriptId = transcriptId,
                sourceLanguageCode = sourceLanguageCode,
                targetLanguageCode = targetLanguageCode,
                segments = segments
            )
        )
    }
}

class SettingsRepository(
    private val dataStore: AppSettingsDataStore,
    private val metadataExtractor: VideoMetadataExtractor
) {
    val settings: Flow<AppSettings> = dataStore.settingsFlow

    suspend fun setMaxVideoDurationSeconds(seconds: Long) =
        dataStore.updateMaxDurationSeconds(seconds)

    suspend fun setChunkSizeMb(mb: Int) = dataStore.updateChunkSizeMb(mb)
    suspend fun setWifiOnlyUpload(enabled: Boolean) = dataStore.updateWifiOnlyUpload(enabled)
    suspend fun setAutoRetryChunks(enabled: Boolean) = dataStore.updateAutoRetryFailedChunks(enabled)
    suspend fun setDefaultSourceLanguage(code: String) = dataStore.updateDefaultSourceLanguage(code)
    suspend fun setDefaultTargetLanguage(code: String) = dataStore.updateDefaultTargetLanguage(code)
    suspend fun setAudioSampleRate(rateHz: Int) = dataStore.updateAudioSampleRate(rateHz)
    suspend fun setAudioBitrate(kbps: Int) = dataStore.updateAudioBitrate(kbps)
    suspend fun setPreserveOriginalBgm(enabled: Boolean) = dataStore.updatePreserveOriginalBgm(enabled)
    suspend fun setLocalCacheLimitGb(gb: Int) = dataStore.updateLocalCacheLimitGb(gb)
    suspend fun setKeepOriginalVideoCopy(enabled: Boolean) =
        dataStore.updateKeepOriginalVideoCopy(enabled)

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
    ) = dataStore.saveDubbingPreferences(
        sourceLanguageCode = sourceLanguageCode,
        targetLanguageCode = targetLanguageCode,
        selectedVoiceId = selectedVoiceId,
        selectedVoiceGender = selectedVoiceGender,
        voicePitch = voicePitch,
        voiceSpeed = voiceSpeed,
        voiceStyle = voiceStyle,
        originalAudioVolume = originalAudioVolume,
        dubbedAudioVolume = dubbedAudioVolume,
        subtitlePreference = subtitlePreference
    )

    suspend fun getCacheSizeBytes(): Long = metadataExtractor.getThumbnailCacheBytes()
    suspend fun clearCache(): Long = metadataExtractor.clearThumbnailCache()
}
