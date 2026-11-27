# AI Dub Studio Master Pro

**AI Dub Studio Master Pro** is a native Android (Kotlin + Jetpack Compose + Material 3) cinema-grade AI video dubbing studio designed for long-form videos up to **6 hours (21,600 seconds)**. It combines local media import, hardware-accelerated video playback, multi-season anime/series organization, persistent character voice profiles, previous-episode voice matching, subtitle authoring/export, audio synchronization & mixing metadata, and a complete resumable chunk upload & backend REST integration layer.

> **Honest Architecture Guarantee:** This application never simulates AI dubbing, fake progress bars, mock backend jobs, or fake sample videos. On-device features (gallery/SAF import, metadata & thumbnail extraction, audio track inspection, local playback, Room persistence, SRT/VTT import/export, and Android System TTS previews) work offline immediately; cloud AI stages (Speech Recognition, Translation, Cloud TTS, Speaker Diarization, Lip-Sync Analysis, FFmpeg Rendering, Resumable Chunk Storage, and Authenticated Streaming) connect strictly to a configured backend server via Retrofit/OkHttp.

---

## Features

1. **Native Video Picker & Gallery Import** — Play-policy-compliant Android Photo Picker (`PickVisualMedia`) and Storage Access Framework (`OpenDocument`) with persistable URI grants and zero broad storage permissions.
2. **6-Hour Video Duration Support** — Identical `MAX_VIDEO_DURATION_SECONDS = 21600` validation enforced across frontend import, upload planning, and backend contracts.
3. **Original Video Preview & Audio Playback** — Native Android `MediaPlayer` + `TextureView` player with original audio playback, seeking, volume/mute, speed (`0.5x`–`2.0x`), 10s skip controls, fullscreen landscape mode, embedded audio track discovery, live subtitle overlays, and persistent resume progress.
4. **Source Language Selection & Auto-Detection** — Any-to-any language catalog with manual selection, swap, and backend STT language detection support.
5. **Target Language & Voice Selection** — Dynamically populated from connected providers (on-device Android `TextToSpeech` + connected backend Cloud TTS providers) with gender filter, pitch, speed, style, and voice preview.
6. **Character Voice Profiles** — Persistent per-series and studio-wide character voice cast with avatar, provider, voice ID, pitch/speed/style controls, speaker assignment, preview, edit, and confirmed delete.
7. **Previous Episode Voice Matching** — Reuses character voice profiles from earlier episodes in the same series, supports backend speaker diarization + manual speaker slots, optional reference audio rights confirmation, and mandatory pre-dubbing confirmation.
8. **Subtitle Studio** — Dual-track original & translated subtitle editor with timestamp/text editing, live appearance preview (font size, style, color, background opacity, position, alignment), soft/burned-in render mode selection, and `.srt`/`.vtt` import & export.
9. **Audio Synchronization, Mixing & FFmpeg Preview** — Segment timing auto-fitting, manual timing overrides, per-stem volume sliders (Original Dialogue, Dubbed Voice, Background Music, Sound Effects), per-speaker volumes, optional lip-sync scene sensitivity, and deterministic FFmpeg filter-graph generation.
10. **My Library Permanent Storage** — Room SQLite persistent library with Grid/List toggle, search, status/language filters, sorting, date/language grouping, rename, Scoped Storage MP4 download (`MediaStore.Downloads`), and confirmation-protected deletion.
11. **Anime, Series, Season & Episode Manager** — Hierarchical Series → Season → Episode organization preserving separate Original Video and Dubbed Video references, episode details, voice cast counts, subtitle links, and direct streaming playback.
12. **Resumable Large Video Upload & Processing Queue** — Memory-safe byte-offset chunk streaming (`4`–`64 MB` configurable chunks), per-chunk `X-Chunk-SHA256` verification, server storage quota checks, Wi-Fi-only guard, duplicate upload prevention, pause/resume/retry/abort across app restarts (Room v9), and backend job queue tracking.
13. **Premium Responsive UI** — Dark obsidian/navy + electric violet/cyan Material 3 interface with edge-to-edge insets, 5-tab mobile `NavigationBar` (`Home`, `Dubbing`, `Library`, `Series`, `Settings`), and tablet/wide `NavigationRail`.

---

## Frontend Architecture (Android Native)

- **Language & UI:** Kotlin, Jetpack Compose, Material Design 3, Navigation Compose.
- **State Management:** Single-activity MVVM (`StudioViewModel`) using `StateFlow` and `collectAsStateWithLifecycle`.
- **Local Persistence:**
  - **Room Database (`AppDatabase`, schema v9)** with non-destructive migrations (`MIGRATION_1_2` through `MIGRATION_8_9`) storing `library_videos`, `series`, `seasons`, `episodes`, `character_voice_profiles`, `episode_voice_matching`, `episode_speaker_assignments`, `episode_subtitle_tracks`, `episode_subtitle_cues`, `audio_sync_sessions`, `audio_sync_segments`, `playback_progress`, `upload_sessions`, and `processing_jobs`.
  - **Jetpack DataStore (`AppSettingsDataStore`)** for user preferences (chunk size, Wi-Fi-only uploads, auto-retry, default languages, audio sample rate/bitrate, BGM preservation, cache cap).
- **Media & Storage Layer:**
  - `VideoMetadataExtractor` — `MediaMetadataRetriever` metadata and thumbnail extraction.
  - `AudioTrackExtractor` — `MediaExtractor` on-device audio track inspection.
  - `DeviceTtsVoiceProvider` — Android `TextToSpeech` local voice discovery & preview.
  - `Mp4DownloadManager` — Scoped Storage (`MediaStore.Downloads` on API 29+, canonical-path-confined app Downloads on API 24–28).
  - `StudioVideoPlayer` — Android `MediaPlayer` + `TextureView` supporting local URIs and authenticated HTTP progressive Range streaming.

---

## Backend Architecture (REST Contract & Client Layer)

This repository contains the **Android client application** and its complete production **Retrofit/OkHttp REST client & contract layer** (`com.example.backend.*`). **No server-side backend runtime is bundled inside this Android project**; to execute cloud AI dubbing, FFmpeg rendering, cloud storage, or resumable cloud uploads, deploy a backend service implementing the endpoints in `DubbingPipelineApi.kt` and configure `DUBBING_BACKEND_BASE_URL`.

- When `DUBBING_BACKEND_BASE_URL` is unset, `AppContainer` activates `UnconfiguredDubbingBackend`, which cleanly reports `NotConnected` / `API OFFLINE` without simulating results.
- When `DUBBING_BACKEND_BASE_URL` is set (`https://...`), `AppContainer` activates `RetrofitDubbingBackend`, attaching `X-Private-Scope: user` and (when `DUBBING_BACKEND_AUTH_TOKEN` is set) `Authorization: Bearer <token>` on every request.

---

## Installation & Build Instructions

### Prerequisites
- **Android Studio** (Ladybug or newer) or JDK 11+ with Android SDK **API 36** (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`).
- Gradle 8.x (in AI Studio cloud environments, run `gradle`; locally you can use Gradle or Android Studio's bundled Gradle).

### Development Startup
1. Open the project root in Android Studio or your terminal.
2. Optionally set environment variables before building (see [Required Environment Variables](#required-environment-variables)).
3. Compile debug build:
   ```bash
   gradle :app:assembleDebug
   ```
4. Install on an Android device/emulator (API 24+) from Android Studio (`Run 'app'`) or via `adb install app/build/outputs/apk/debug/app-debug.apk`.

### Running Unit Tests
Run all 12 pure JVM JUnit4 test suites:
```bash
gradle :app:testDebugUnitTest \
  --tests "com.example.ExampleUnitTest" \
  --tests "com.example.VideoDurationAndUploadPlanTest" \
  --tests "com.example.DubbingValidationEngineTest" \
  --tests "com.example.UniversalProviderCatalogTest" \
  --tests "com.example.LibraryOrganizationAndPersistenceTest" \
  --tests "com.example.SeriesManagerOrganizationTest" \
  --tests "com.example.CharacterVoiceProfileEngineTest" \
  --tests "com.example.EpisodeVoiceMatchingEngineTest" \
  --tests "com.example.SubtitleEngineTest" \
  --tests "com.example.AudioSynchronizationEngineTest" \
  --tests "com.example.StreamingPlayerEngineTest" \
  --tests "com.example.ResumableUploadAndQueueTest"
```
*(Note: `ExampleRobolectricTest` requires internet access to Maven Central to download Robolectric Android SDK shadow jars.)*

### Production Build
Set signing keystore environment variables (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) and run:
```bash
gradle :app:bundleRelease   # Play Store AAB
gradle :app:assembleRelease # Signed Release APK
```

---

## API Documentation (`DubbingPipelineApi.kt`)

All routes are relative to `DUBBING_BACKEND_BASE_URL` and expect JSON (except binary chunk uploads):

| Category | Method & Path | Purpose |
|---|---|---|
| **Providers** | `GET v1/providers/capabilities` | Discover connected STT, Translation, and TTS languages & voices |
| **Uploads** | `POST v1/uploads/sessions` | Create resumable upload session (validates duration ≤ `21600s`) |
| **Uploads** | `GET v1/uploads/sessions/{sessionId}` | Inspect confirmed chunks for resume after interruption |
| **Uploads** | `PUT v1/uploads/sessions/{sessionId}/chunks/{chunkIndex}` | Upload binary chunk with `Content-Range` and `X-Chunk-SHA256` |
| **Uploads** | `POST v1/uploads/sessions/{sessionId}/complete` | Assemble & verify final uploaded video asset |
| **Uploads** | `DELETE v1/uploads/sessions/{sessionId}` | Abort upload and clean temporary chunks |
| **Storage Quota** | `GET v1/storage/quota` | Check server available storage and max file/session limits |
| **Pipeline** | `POST v1/pipeline/audio-extract` | Server-side audio track extraction |
| **Pipeline** | `POST v1/pipeline/detect-language` | Spoken language auto-detection |
| **Pipeline** | `POST v1/pipeline/stt` | Speech-to-Text transcription |
| **Pipeline** | `POST v1/pipeline/translate` | Neural translation of transcript/subtitles |
| **Pipeline** | `POST v1/pipeline/tts` | AI voice synthesis |
| **Pipeline** | `POST v1/pipeline/diarize` | Speaker diarization for multi-character episodes |
| **Pipeline** | `POST v1/pipeline/audio-sync` | Segment duration fitting & audio mixing |
| **Pipeline** | `POST v1/pipeline/lipsync/analyze` | Optional lip-sync scene boundary analysis |
| **Pipeline** | `POST v1/pipeline/render` | Final FFmpeg MP4 rendering |
| **Job Queue** | `POST v1/jobs/dubbing` | Queue end-to-end dubbing job |
| **Job Queue** | `GET v1/jobs` | List persistent processing jobs |
| **Job Queue** | `GET v1/jobs/{jobId}` | Fetch real job status and progress |
| **Job Queue** | `POST v1/jobs/{jobId}/retry` | Retry supported failed job from last completed stage |
| **Job Queue** | `POST v1/jobs/{jobId}/cancel` | Cancel running/queued job |
| **Library Storage** | `GET/POST v1/storage/assets`, `PATCH/DELETE v1/storage/assets/{assetId}`, `GET v1/storage/assets/{assetId}/download` | Permanent library metadata, rename, delete, and signed MP4 download URLs |
| **Series Catalog** | `GET/POST/PATCH/DELETE v1/series`, `v1/seasons`, `v1/episodes` | Series, Season, and Episode persistence |
| **Voice Profiles** | `GET/POST/PATCH/DELETE v1/voice-profiles` | Character voice profiles persistence |
| **Voice Matching** | `GET/PUT v1/episodes/{episodeId}/voice-matching` | Episode speaker-to-character assignments |
| **Subtitles** | `GET/PUT v1/episodes/{episodeId}/subtitles` | Original & translated subtitle track sync |
| **Audio Sync** | `GET/PUT v1/sync/{projectKey}` | Audio synchronization & mix metadata sync |
| **Streaming** | `GET v1/stream/assets/{assetId}` | Authenticated HTTP 206 Byte-Range streaming session |
| **Playback** | `GET/PUT v1/playback/progress/{mediaKey}` | Cross-device real playback progress sync |

---

## Required Environment Variables

Configure via **AI Studio Secrets** or CI/shell environment variables (never commit real secrets):

### Android Client Build Variables
- `DUBBING_BACKEND_BASE_URL` — HTTPS base URL of your backend API server (e.g., `https://api.example.com/`).
- `DUBBING_BACKEND_AUTH_TOKEN` — Optional Bearer authentication token sent in `Authorization: Bearer <token>` on backend requests.

### Backend Server Variables (Must Remain Strictly Server-Side)
- **Speech Recognition (STT):** `OPENAI_API_KEY` (Whisper), `DEEPGRAM_API_KEY`, or `GOOGLE_CLOUD_SPEECH_CREDENTIALS`
- **Translation:** `DEEPL_API_KEY`, `GOOGLE_TRANSLATE_API_KEY`, or `OPENAI_API_KEY` / `GEMINI_API_KEY`
- **AI Voice Generation (TTS):** `ELEVENLABS_API_KEY`, `AZURE_SPEECH_KEY` + `AZURE_SPEECH_REGION`, `GOOGLE_CLOUD_TTS_CREDENTIALS`, or `OPENAI_API_KEY`
- **Speaker Diarization:** `PYANNOTE_API_KEY` / `HF_TOKEN` or `DEEPGRAM_API_KEY`
- **Object Storage:** `S3_BUCKET`, `S3_REGION`, `S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY` (or Cloudflare R2 / GCS equivalents)
- **Worker Queue & Media:** `REDIS_URL` (BullMQ/Celery), `DATABASE_URL` (PostgreSQL), and server-installed `ffmpeg`/`ffprobe`

---

## Storage Configuration

- **On-Device Local Storage:** Room database (`ai_dub_studio_master_pro.db`) stores metadata, upload sessions, jobs, series, voice profiles, subtitles, sync timelines, and playback progress. Video thumbnails are cached in `context.filesDir/video_thumbnails` (clearable from Settings). Exported MP4s save to `Downloads/AI Dub Studio` via Scoped Storage.
- **Backend Server Storage:** Separate buckets/directories recommended for: (1) temporary resumable upload chunks (auto-cleaned on abort/TTL expiry), (2) original uploaded master videos, (3) temporary audio/STT/TTS processing intermediates, and (4) permanent Library dubbed MP4 assets (never auto-deleted without explicit user confirmation).

---

## Android Integration Requirements

- **Native Android App:** Already a native Kotlin + Jetpack Compose Android project (`minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`). No Capacitor/React Native wrapper is required.
- **Permissions (`AndroidManifest.xml`):** Only `INTERNET` and `ACCESS_NETWORK_STATE` (install-time normal permissions). No `READ_EXTERNAL_STORAGE` or `READ_MEDIA_VIDEO` permissions are requested because media selection uses the native Android Photo Picker and SAF.
- **Large Video Handling:** Resumable chunk streaming reads fixed-size chunks directly from `ContentResolver` byte offsets without loading multi-GB files into RAM.
- **APK/AAB Export:** Build directly via `gradle :app:assembleDebug`, `gradle :app:assembleRelease`, or export from the AI Studio Settings menu.

---

## Known Limitations

1. **External Backend Server Required for Cloud AI:** Speech-to-Text, Translation, Cloud TTS, Speaker Diarization, Lip-Sync Analysis, FFmpeg Final MP4 Rendering, Cloud Storage, and Remote Resumable Chunk Uploads require deploying a backend server implementing `DubbingPipelineApi.kt` and setting `DUBBING_BACKEND_BASE_URL`.
2. **Offline Mode Behavior:** Without a configured backend URL, the app remains functional for local video import/preview, library & series management, character voice profiles with Android System TTS previews, manual/imported subtitle editing & SRT/VTT export, audio sync planning, and local playback — while honestly displaying `API OFFLINE` for cloud pipeline actions.
3. **Background OS Upload Continuity:** Active uploads run in coroutine scopes bound to `StudioViewModel` and persist confirmed chunk indices in Room v9 across app restarts; if Android kills the app process mid-transfer, resuming from Upload Manager continues from the last confirmed chunk (WorkManager foreground upload service can be added if unattended background uploading while app is closed is required).

---

## Troubleshooting

- **"Backend Not Connected" / `API OFFLINE`:** Set `DUBBING_BACKEND_BASE_URL` (and `DUBBING_BACKEND_AUTH_TOKEN` if your server requires auth) in AI Studio Secrets or your build environment, then rebuild.
- **"Video exceeds 6-hour limit":** Both frontend and backend enforce `21,600` seconds maximum duration; trim videos longer than 6 hours before import.
- **"No target languages available":** Install at least one Android System TTS voice pack on the device, or connect a backend server with Cloud TTS providers configured.
- **Upload paused with Wi-Fi warning:** Disable "Upload on Wi-Fi Only" in **Settings → Upload Settings** or connect to Wi-Fi, then tap **Resume** in Upload Manager.
- **Robolectric unit test fails offline:** Run the 12 pure JUnit4 suites listed above; `ExampleRobolectricTest` requires network access to Maven Central.
