package com.example

import android.app.Application
import com.example.backend.service.DubbingBackendGateway
import com.example.backend.service.RetrofitDubbingBackend
import com.example.backend.service.UnconfiguredDubbingBackend
import com.example.backend.upload.ResumableUploadManager
import com.example.data.local.AppDatabase
import com.example.data.media.AudioTrackExtractor
import com.example.data.media.DeviceTtsVoiceProvider
import com.example.data.media.Mp4DownloadManager
import com.example.data.media.VideoMetadataExtractor
import com.example.data.preferences.AppSettingsDataStore
import com.example.data.repository.AudioSyncRepository
import com.example.data.repository.EpisodeVoiceMatchingRepository
import com.example.data.repository.LibraryRepository
import com.example.data.repository.ProviderCatalogRepository
import com.example.data.repository.SeriesRepository
import com.example.data.repository.SettingsRepository
import com.example.data.repository.StreamingPlaybackRepository
import com.example.data.repository.SubtitleRepository
import com.example.data.repository.UploadQueueRepository
import com.example.data.repository.VoiceProfileRepository

class AppContainer(application: Application) {
    private val database: AppDatabase = AppDatabase.getInstance(application)
    private val settingsDataStore = AppSettingsDataStore(application)
    private val metadataExtractor = VideoMetadataExtractor(application)

    val audioTrackExtractor = AudioTrackExtractor(application)
    val deviceTtsVoiceProvider = DeviceTtsVoiceProvider(application)
    val backendGateway: DubbingBackendGateway =
        if (BuildConfig.DUBBING_BACKEND_BASE_URL.startsWith("http://", ignoreCase = true) ||
            BuildConfig.DUBBING_BACKEND_BASE_URL.startsWith("https://", ignoreCase = true)
        ) {
            RetrofitDubbingBackend(
                baseUrl = BuildConfig.DUBBING_BACKEND_BASE_URL,
                authTokenProvider = { BuildConfig.DUBBING_BACKEND_AUTH_TOKEN.takeIf { it.isNotBlank() } }
            )
        } else {
            UnconfiguredDubbingBackend()
        }

    val providerCatalogRepository = ProviderCatalogRepository(
        deviceTtsVoiceProvider = deviceTtsVoiceProvider,
        backendGateway = backendGateway
    )

    val resumableUploadManager = ResumableUploadManager(
        context = application,
        backendGateway = backendGateway
    )

    val mp4DownloadManager = Mp4DownloadManager(application)

    val libraryRepository = LibraryRepository(
        videoDao = database.libraryVideoDao(),
        metadataExtractor = metadataExtractor,
        backendGateway = backendGateway,
        mp4DownloadManager = mp4DownloadManager
    )

    val seriesRepository = SeriesRepository(
        seriesDao = database.seriesDao(),
        metadataExtractor = metadataExtractor,
        backendGateway = backendGateway,
        mp4DownloadManager = mp4DownloadManager
    )

    val voiceProfileRepository = VoiceProfileRepository(
        dao = database.characterVoiceProfileDao(),
        seriesDao = database.seriesDao(),
        backendGateway = backendGateway
    )

    val episodeVoiceMatchingRepository = EpisodeVoiceMatchingRepository(
        matchingDao = database.episodeVoiceMatchingDao(),
        backendGateway = backendGateway
    )

    val subtitleRepository = SubtitleRepository(
        subtitleDao = database.episodeSubtitleDao(),
        backendGateway = backendGateway
    )

    val audioSyncRepository = AudioSyncRepository(
        audioSyncDao = database.audioSyncDao(),
        backendGateway = backendGateway
    )

    val streamingPlaybackRepository = StreamingPlaybackRepository(
        progressDao = database.playbackProgressDao(),
        backendGateway = backendGateway
    )

    val uploadQueueRepository = UploadQueueRepository(
        context = application,
        dao = database.uploadQueueDao(),
        metadataExtractor = metadataExtractor,
        resumableUploadManager = resumableUploadManager,
        backendGateway = backendGateway
    )

    val settingsRepository = SettingsRepository(
        dataStore = settingsDataStore,
        metadataExtractor = metadataExtractor
    )
}

class DubStudioApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun onTerminate() {
        if (::container.isInitialized) {
            container.deviceTtsVoiceProvider.shutdown()
        }
        super.onTerminate()
    }
}
