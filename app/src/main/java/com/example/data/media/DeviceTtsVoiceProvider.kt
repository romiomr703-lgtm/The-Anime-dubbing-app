package com.example.data.media

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.example.data.model.LanguageOption
import com.example.data.model.ProviderConnectionStatus
import com.example.data.model.StudioCatalog
import com.example.data.model.TtsVoiceDescriptor
import com.example.data.model.VoiceGender
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class DeviceTtsState(
    val status: ProviderConnectionStatus = ProviderConnectionStatus.NOT_CONFIGURED,
    val engineLabel: String = "Initializing Android TTS...",
    val availableLanguages: List<LanguageOption> = emptyList(),
    val availableVoices: List<TtsVoiceDescriptor> = emptyList(),
    val isPreviewPlaying: Boolean = false,
    val previewingVoiceId: String? = null,
    val errorMessage: String? = null
)

/**
 * Real Android on-device [TextToSpeech] voice discovery & live voice preview provider.
 * Discovers ONLY languages and voices genuinely installed on the device (never fabricates
 * unsupported languages or fake sample audio).
 */
class DeviceTtsVoiceProvider(context: Context) {

    private val appContext = context.applicationContext
    private var ttsEngine: TextToSpeech? = null
    private val voiceMap = mutableMapOf<String, Voice>()

    private val _state = MutableStateFlow(DeviceTtsState())
    val state: StateFlow<DeviceTtsState> = _state.asStateFlow()

    init {
        initializeEngine()
    }

    private fun initializeEngine() {
        try {
            ttsEngine = TextToSpeech(appContext) { initStatus ->
                if (initStatus == TextToSpeech.SUCCESS) {
                    attachProgressListener()
                    refreshInstalledVoices()
                } else {
                    _state.value = DeviceTtsState(
                        status = ProviderConnectionStatus.NOT_CONFIGURED,
                        engineLabel = "No On-Device TTS Engine Available",
                        errorMessage = "Android Text-to-Speech engine is unavailable on this device. Connect a cloud TTS provider to enable voices."
                    )
                }
            }
        } catch (e: Exception) {
            _state.value = DeviceTtsState(
                status = ProviderConnectionStatus.NOT_CONFIGURED,
                engineLabel = "TTS Initialization Failed",
                errorMessage = e.localizedMessage ?: "Unable to initialize Android TTS."
            )
        }
    }

    private fun attachProgressListener() {
        ttsEngine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.value = _state.value.copy(isPreviewPlaying = true)
            }

            override fun onDone(utteranceId: String?) {
                _state.value = _state.value.copy(isPreviewPlaying = false, previewingVoiceId = null)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _state.value = _state.value.copy(
                    isPreviewPlaying = false,
                    previewingVoiceId = null,
                    errorMessage = "Voice preview playback failed on the TTS engine."
                )
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _state.value = _state.value.copy(
                    isPreviewPlaying = false,
                    previewingVoiceId = null,
                    errorMessage = "Voice preview failed (TTS error code $errorCode)."
                )
            }
        })
    }

    fun refreshInstalledVoices() {
        val engine = ttsEngine ?: return
        val rawVoices = try {
            engine.voices?.filterNotNull().orEmpty()
        } catch (_: Exception) {
            emptyList()
        }

        if (rawVoices.isEmpty()) {
            // Fallback: check if default engine supports any installed locale directly
            val fallbackLocale = Locale.getDefault()
            val availability = try {
                engine.isLanguageAvailable(fallbackLocale)
            } catch (_: Exception) {
                TextToSpeech.LANG_NOT_SUPPORTED
            }
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                val baseLang = StudioCatalog.findLanguageByCode(fallbackLocale.language).copy(
                    supportsTts = true
                )
                val defaultVoice = TtsVoiceDescriptor(
                    id = "android_tts_default_${fallbackLocale.toLanguageTag()}",
                    displayName = "${baseLang.name} System Default",
                    gender = null,
                    languageCode = baseLang.code,
                    localeTag = fallbackLocale.toLanguageTag(),
                    timbre = "Device TTS Default",
                    recommendedFor = "Live On-Device Preview",
                    providerName = "Android System TTS",
                    supportsPreview = true,
                    supportsPitch = true,
                    supportsSpeed = true,
                    supportsStyle = false,
                    isAvailableNow = true
                )
                _state.value = DeviceTtsState(
                    status = ProviderConnectionStatus.CONNECTED_DEVICE,
                    engineLabel = "Android System TTS (1 voice)",
                    availableLanguages = listOf(baseLang),
                    availableVoices = listOf(defaultVoice)
                )
            } else {
                _state.value = DeviceTtsState(
                    status = ProviderConnectionStatus.NOT_CONFIGURED,
                    engineLabel = "No TTS Voices Installed",
                    availableLanguages = emptyList(),
                    availableVoices = emptyList(),
                    errorMessage = "No installed TTS voices were found. Install Android Speech Services or connect a Cloud TTS provider."
                )
            }
            return
        }

        voiceMap.clear()
        val usableVoices = rawVoices
            .filter { voice ->
                val features = voice.features ?: emptySet()
                !features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) &&
                    voice.locale != null &&
                    voice.locale.language.isNotBlank()
            }
            // Prefer local offline-capable & high-quality voices first, keep compact per locale
            .sortedWith(
                compareBy<Voice> { it.isNetworkConnectionRequired }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )

        val descriptors = mutableListOf<TtsVoiceDescriptor>()
        val perLanguageCounter = mutableMapOf<String, Int>()

        for (voice in usableVoices) {
            val locale = voice.locale ?: continue
            val langCode = locale.language.lowercase(Locale.US)
            val count = perLanguageCounter[langCode] ?: 0
            if (count >= 8) continue // Avoid overwhelming UI with dozens of duplicate dialect variants

            voiceMap[voice.name] = voice
            perLanguageCounter[langCode] = count + 1

            val inferredGender = inferGender(voice)
            val langInfo = StudioCatalog.findLanguageByCode(langCode)
            val regionLabel = locale.displayCountry.ifBlank { locale.country }
            val qualityLabel = when {
                voice.quality >= Voice.QUALITY_VERY_HIGH -> "Studio HQ"
                voice.quality >= Voice.QUALITY_HIGH -> "High Quality"
                else -> "Standard"
            }
            val friendlyName = buildString {
                append(langInfo.name)
                if (regionLabel.isNotBlank()) append(" ($regionLabel)")
                append(" • #${count + 1}")
                if (inferredGender != null) append(" ${inferredGender.label}")
            }

            descriptors.add(
                TtsVoiceDescriptor(
                    id = voice.name,
                    displayName = friendlyName,
                    gender = inferredGender,
                    languageCode = langCode,
                    localeTag = locale.toLanguageTag(),
                    timbre = "$qualityLabel • ${if (voice.isNetworkConnectionRequired) "Network" else "On-Device"}",
                    recommendedFor = voice.name,
                    providerName = "Android System TTS",
                    supportsPreview = true,
                    supportsPitch = true,
                    supportsSpeed = true,
                    supportsStyle = false,
                    isAvailableNow = true
                )
            )
        }

        val discoveredLanguages = descriptors
            .map { it.languageCode }
            .distinct()
            .map { code ->
                val known = StudioCatalog.findLanguageByCode(code)
                val locale = Locale.forLanguageTag(code)
                val displayName = if (known.name == code.uppercase()) {
                    locale.getDisplayLanguage(Locale.ENGLISH).replaceFirstChar { it.uppercase() }
                } else {
                    known.name
                }
                val nativeName = if (known.nativeName == code.uppercase()) {
                    locale.getDisplayLanguage(locale).replaceFirstChar { it.uppercase() }
                } else {
                    known.nativeName
                }
                known.copy(
                    name = displayName.ifBlank { code.uppercase() },
                    nativeName = nativeName.ifBlank { displayName },
                    supportsTts = true
                )
            }
            .sortedBy { it.name }

        _state.value = DeviceTtsState(
            status = if (descriptors.isNotEmpty()) {
                ProviderConnectionStatus.CONNECTED_DEVICE
            } else {
                ProviderConnectionStatus.NOT_CONFIGURED
            },
            engineLabel = "Android System TTS (${discoveredLanguages.size} languages, ${descriptors.size} voices)",
            availableLanguages = discoveredLanguages,
            availableVoices = descriptors
        )
    }

    fun previewVoice(
        voiceId: String,
        languageCode: String,
        pitch: Float,
        speed: Float
    ): Result<Unit> {
        val engine = ttsEngine ?: return Result.failure(
            IllegalStateException("Text-to-Speech engine is not initialized.")
        )

        val matchedVoice = voiceMap[voiceId]
        val descriptor = _state.value.availableVoices.firstOrNull { it.id == voiceId }
            ?: return Result.failure(
                IllegalArgumentException("Voice \"$voiceId\" is not available in the connected TTS provider.")
            )

        try {
            engine.stop()
            if (matchedVoice != null) {
                engine.voice = matchedVoice
            } else {
                val res = engine.setLanguage(Locale.forLanguageTag(descriptor.localeTag))
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    return Result.failure(
                        IllegalStateException("Language data for ${descriptor.localeTag} is not installed on this device.")
                    )
                }
            }

            engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
            engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))

            val samplePhrase = previewPhraseForLanguage(languageCode)
            val utteranceId = "preview_${UUID.randomUUID()}"
            _state.value = _state.value.copy(
                isPreviewPlaying = true,
                previewingVoiceId = voiceId,
                errorMessage = null
            )
            val speakResult = engine.speak(
                samplePhrase,
                TextToSpeech.QUEUE_FLUSH,
                null,
                utteranceId
            )
            return if (speakResult == TextToSpeech.SUCCESS) {
                Result.success(Unit)
            } else {
                _state.value = _state.value.copy(isPreviewPlaying = false, previewingVoiceId = null)
                Result.failure(IllegalStateException("TTS engine rejected voice preview request."))
            }
        } catch (e: Exception) {
            _state.value = _state.value.copy(isPreviewPlaying = false, previewingVoiceId = null)
            return Result.failure(e)
        }
    }

    fun stopPreview() {
        try {
            ttsEngine?.stop()
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(isPreviewPlaying = false, previewingVoiceId = null)
    }

    fun shutdown() {
        try {
            ttsEngine?.stop()
            ttsEngine?.shutdown()
        } catch (_: Exception) {
        }
        ttsEngine = null
    }

    private fun inferGender(voice: Voice): VoiceGender? {
        val lowerName = voice.name.lowercase(Locale.US)
        val featuresJoined = (voice.features ?: emptySet()).joinToString(" ").lowercase(Locale.US)
        val combined = "$lowerName $featuresJoined"
        return when {
            combined.contains("female") || combined.contains("_f_") || combined.contains("-f-") ->
                VoiceGender.FEMALE
            combined.contains("male") || combined.contains("_m_") || combined.contains("-m-") ->
                VoiceGender.MALE
            else -> null
        }
    }

    private fun previewPhraseForLanguage(code: String): String = when (code.lowercase(Locale.US)) {
        "es" -> "Hola, esta es una vista previa de voz en AI Dub Studio."
        "fr" -> "Bonjour, ceci est un aperçu vocal dans AI Dub Studio."
        "de" -> "Hallo, dies ist eine Sprachvorschau in AI Dub Studio."
        "ja" -> "こんにちは。AIダブスタジオの音声プレビューです。"
        "ko" -> "안녕하세요. AI 더빙 스튜디오 음성 미리듣기입니다."
        "hi" -> "नमस्ते, यह एआई डब स्टूडियो का वॉइस प्रीव्यू है।"
        "zh" -> "你好，这是 AI 配音工作室的语音预览。"
        "pt" -> "Olá, esta é uma prévia de voz no AI Dub Studio."
        "it" -> "Ciao, questa è un'anteprima vocale in AI Dub Studio."
        "ar" -> "مرحباً، هذه معاينة صوتية في استوديو الدبلجة بالذكاء الاصطناعي."
        "ru" -> "Привет, это предпросмотр голоса в AI Dub Studio."
        else -> "Hello, this is a live voice preview in AI Dub Studio Master Pro."
    }
}
