package com.example.data.model

data class LanguageOption(
    val code: String,
    val name: String,
    val nativeName: String,
    val region: String,
    val supportsStt: Boolean = false,
    val supportsTranslation: Boolean = false,
    val supportsTts: Boolean = false
)

enum class VoiceGender(val label: String) {
    MALE("Male"),
    FEMALE("Female")
}

enum class VoiceStyle(val label: String, val description: String) {
    NEUTRAL("Neutral", "Balanced broadcast delivery"),
    CINEMATIC("Cinematic", "Deep film & trailer resonance"),
    ANIME_EXPRESSIVE("Anime Expressive", "Dynamic emotional range for series"),
    DRAMATIC("Dramatic", "High-intensity scene performance"),
    NARRATOR("Narrator", "Clear documentary storytelling"),
    CALM("Calm", "Soft, measured studio cadence"),
    ENERGETIC("Energetic", "Upbeat high-tempo delivery")
}

enum class SubtitlePreference(val label: String, val description: String) {
    OFF("Off", "No subtitles generated"),
    TARGET_ONLY("Target Language", "Subtitles matching the dubbed target language"),
    DUAL_LANGUAGE("Dual Language", "Source transcript + target translation tracks"),
    BURN_IN("Burn-In Target", "Hardcode target subtitles onto rendered video")
}

enum class DubbingStatus(val label: String) {
    LOCAL_IMPORTED("Local Imported"),
    PENDING_BACKEND("Backend Required"),
    UPLOADING("Uploading Video"),
    EXTRACTING_AUDIO("Extracting Audio"),
    TRANSCRIBING("Transcribing Speech"),
    DETECTING_SPEAKERS("Detecting Speakers"),
    TRANSLATING("Translating Dialogue"),
    SYNTHESIZING("Generating AI Voices"),
    SYNCING("Synchronizing Audio"),
    RENDERING("Rendering Final Video"),
    SAVING_TO_LIBRARY("Saving to My Library"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled")
}

enum class ProviderConnectionStatus(val label: String) {
    CONNECTED_DEVICE("Connected (On-Device)"),
    CONNECTED_CLOUD("Connected (Cloud API)"),
    NOT_CONFIGURED("Not Configured")
}

data class PipelineProviderStatus(
    val audioExtraction: ProviderConnectionStatus = ProviderConnectionStatus.CONNECTED_DEVICE,
    val speechRecognition: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val sttProviderName: String = "Not Connected",
    val translation: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val translationProviderName: String = "Not Connected",
    val textToSpeech: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val ttsProviderName: String = "No TTS Provider Connected",
    val speakerDiarization: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val diarizationProviderName: String = "Not Connected",
    val referenceAudioVoice: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val referenceAudioProviderName: String = "Not Supported",
    val supportsSoftSubtitles: Boolean = false,
    val supportsEmbeddedSubtitles: Boolean = false,
    val lipSync: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val lipSyncProviderName: String = "Not Connected",
    val ffmpegRendering: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val ffmpegProviderName: String = "FFmpeg Backend Not Connected"
) {
    val isFullCloudDubbingReady: Boolean
        get() = speechRecognition == ProviderConnectionStatus.CONNECTED_CLOUD &&
            translation == ProviderConnectionStatus.CONNECTED_CLOUD &&
            textToSpeech == ProviderConnectionStatus.CONNECTED_CLOUD
}

data class TtsVoiceDescriptor(
    val id: String,
    val displayName: String,
    val gender: VoiceGender?,
    val languageCode: String = "en",
    val localeTag: String = "en-US",
    val timbre: String = "System Voice",
    val recommendedFor: String = "General Dubbing",
    val providerName: String = "Cloud TTS",
    val supportsPreview: Boolean = false,
    val supportsPitch: Boolean = true,
    val supportsSpeed: Boolean = true,
    val supportsStyle: Boolean = false,
    val isAvailableNow: Boolean = false
)

data class AudioTrackInfo(
    val mimeType: String,
    val sampleRateHz: Int,
    val channelCount: Int,
    val bitrateBps: Int,
    val durationSeconds: Long
)

sealed interface LanguageDetectionState {
    data object Idle : LanguageDetectionState
    data object AnalyzingAudio : LanguageDetectionState
    data class Detected(
        val languageCode: String,
        val languageName: String,
        val confidencePercent: Int,
        val audioTrackInfo: AudioTrackInfo?
    ) : LanguageDetectionState

    data class ConfigurationRequired(
        val audioTrackInfo: AudioTrackInfo?,
        val message: String
    ) : LanguageDetectionState

    data class Error(val message: String) : LanguageDetectionState
}

enum class SubtitleFormat(val extension: String, val label: String) {
    SRT("srt", "SubRip (.srt)"),
    VTT("vtt", "WebVTT (.vtt)"),
    ASS("ass", "Advanced SubStation (.ass)")
}

data class SubtitleCue(
    val index: Int,
    val startTime: String,
    val endTime: String,
    val text: String
)

object StudioCatalog {
    const val MAX_DURATION_SECONDS_LIMIT: Long = 21_600L // 6 hours

    val autoDetectLanguage = LanguageOption(
        code = "auto",
        name = "Auto Detect",
        nativeName = "Automatic",
        region = "Universal",
        supportsStt = true,
        supportsTranslation = true,
        supportsTts = false
    )

    /** Base metadata dictionary used to enrich locale codes returned by connected providers. */
    val knownLanguages: List<LanguageOption> = listOf(
        LanguageOption("en", "English", "English", "Global"),
        LanguageOption("ja", "Japanese", "日本語", "East Asia"),
        LanguageOption("ko", "Korean", "한국어", "East Asia"),
        LanguageOption("hi", "Hindi", "हिन्दी", "South Asia"),
        LanguageOption("es", "Spanish", "Español", "Global"),
        LanguageOption("fr", "French", "Français", "Europe"),
        LanguageOption("de", "German", "Deutsch", "Europe"),
        LanguageOption("zh", "Mandarin Chinese", "中文", "East Asia"),
        LanguageOption("ar", "Arabic", "العربية", "MENA"),
        LanguageOption("pt", "Portuguese", "Português", "Global"),
        LanguageOption("it", "Italian", "Italiano", "Europe"),
        LanguageOption("ru", "Russian", "Русский", "Eurasia"),
        LanguageOption("tr", "Turkish", "Türkçe", "Eurasia"),
        LanguageOption("id", "Indonesian", "Bahasa Indonesia", "SE Asia"),
        LanguageOption("th", "Thai", "ไทย", "SE Asia"),
        LanguageOption("vi", "Vietnamese", "Tiếng Việt", "SE Asia"),
        LanguageOption("ta", "Tamil", "தமிழ்", "South Asia"),
        LanguageOption("te", "Telugu", "తెలుగు", "South Asia"),
        LanguageOption("bn", "Bengali", "বাংলা", "South Asia"),
        LanguageOption("ur", "Urdu", "اردو", "South Asia"),
        LanguageOption("pl", "Polish", "Polski", "Europe"),
        LanguageOption("nl", "Dutch", "Nederlands", "Europe"),
        LanguageOption("sv", "Swedish", "Svenska", "Europe"),
        LanguageOption("tl", "Filipino", "Tagalog", "SE Asia")
    )

    /** Backward-compatible reference for pickers when selecting general metadata (e.g. Series / Profiles). */
    val supportedLanguages: List<LanguageOption> = knownLanguages

    /** Reference catalog for Character Voice Profiles schema when cloud voices are not yet loaded. */
    val voicePresets: List<TtsVoiceDescriptor> = listOf(
        TtsVoiceDescriptor(
            id = "tts_male_protagonist_v1",
            displayName = "Atlas Neural (Male)",
            gender = VoiceGender.MALE,
            timbre = "Warm Baritone",
            recommendedFor = "Lead Characters & Cinema",
            supportsStyle = true,
            isAvailableNow = false
        ),
        TtsVoiceDescriptor(
            id = "tts_male_anime_hero_v1",
            displayName = "Kaito Studio (Male)",
            gender = VoiceGender.MALE,
            timbre = "Crisp Tenor",
            recommendedFor = "Anime & Action Series",
            supportsStyle = true,
            isAvailableNow = false
        ),
        TtsVoiceDescriptor(
            id = "tts_male_narrator_v1",
            displayName = "Orion Deep (Male)",
            gender = VoiceGender.MALE,
            timbre = "Resonant Bass",
            recommendedFor = "Narration & Trailers",
            supportsStyle = true,
            isAvailableNow = false
        ),
        TtsVoiceDescriptor(
            id = "tts_female_protagonist_v1",
            displayName = "Nova Neural (Female)",
            gender = VoiceGender.FEMALE,
            timbre = "Expressive Alto",
            recommendedFor = "Lead Characters & Drama",
            supportsStyle = true,
            isAvailableNow = false
        ),
        TtsVoiceDescriptor(
            id = "tts_female_anime_lead_v1",
            displayName = "Sora Studio (Female)",
            gender = VoiceGender.FEMALE,
            timbre = "Bright Soprano",
            recommendedFor = "Anime & Youth Roles",
            supportsStyle = true,
            isAvailableNow = false
        ),
        TtsVoiceDescriptor(
            id = "tts_female_narrator_v1",
            displayName = "Lyra Velour (Female)",
            gender = VoiceGender.FEMALE,
            timbre = "Warm Mezzo",
            recommendedFor = "Storytelling & Guides",
            supportsStyle = true,
            isAvailableNow = false
        )
    )

    fun findLanguageByCode(code: String): LanguageOption {
        val normalized = code.lowercase().substringBefore('-').substringBefore('_')
        if (normalized == autoDetectLanguage.code) return autoDetectLanguage
        return knownLanguages.firstOrNull { it.code == normalized }
            ?: LanguageOption(normalized, normalized.uppercase(), normalized.uppercase(), "Locale")
    }

    fun voicesForGender(gender: VoiceGender): List<TtsVoiceDescriptor> =
        voicePresets.filter { it.gender == gender }
}
