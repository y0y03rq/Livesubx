# AGENTS.md — Live Translate (Livesubx)

ภาพรวม: แอป Android แปลคำบรรยายเรียลไทม์ด้วย Google Gemini Live Translate (WebSocket) รองรับเสียงจากสื่อในเครื่อง ไมโครโฟน หรือทั้งสองอย่าง แสดงผลเป็น overlay ลอยทับแอปอื่น ส่งออกเป็น Markdown/SRT ได้ เขียนด้วย Kotlin + Jetpack Compose (ธีม MIUIX) และใช้ klassischen Android Views สำหรับ overlay window

## โครงสร้างโฟลเดอร์จริง
```
app/src/main/java/com/livetranslate/app/
  ui/           MainActivity, SubtitleScreen, SettingsScreen, theme (MIUIX)
  service/      SubtitleSessionService (foreground session, audio + WS + overlay)
  overlay/      SubtitleOverlayController (ข้อความลอย, ドラ그/ปรับขนาด)
  audio/        SystemAudioCapturer, MicAudioCapturer, PcmMixer, PcmResampler, SpeechChunker, TranslatedAudioPlayer
  live/         LiveTranslateClient (Gemini WS), GroqTranslationClient, GeminiFlashTranslationClient, CustomAiClient, SenseVoiceLocalClient, ProviderCircuitBreaker, MultiProviderCircuitBreaker
  data/         UserSettings, UserSettingsRepository, ApiKeyStore, TranslationProvider, AudioSourceMode, SupportedLanguages
  util/         ExportTranslator, SrtExporter, TranscriptBuffer, DiagnosticsLog, PermissionUtils, ฯลฯ
```

## เทคโนโลยีที่ใช้
- Kotlin, Jetpack Compose, MIUIX Compose theme
- Gradle (Kotlin DSL), compileSdk 37, minSdk 29, targetSdk 35
- CI: GitHub Actions (`ci.yml`: JDK 21 + Android SDK, unit tests, assemble debug APK; `release.yml`: ต้องแท็ก `v*` และกำหนด Secrets signing)
- การลงชื่อ: ต้องมี `local.properties` หรือส่ง `-PKEYSTORE_FILE=...` ฯลฯ มิฉะนั้นจะใช้ debug keystore ของเครื่องและติดตั้งทับ build จาก CI ไม่ได้

## คำสั่งที่ใช้บ่อย (รันใน /workspace/Livesubx)
```
./gradlew :app:assembleDebug          # สร้าง debug APK
./gradlew :app:testDebugUnitTest      # รัน unit test
./gradlew :app:assembleRelease -PVERSION_NAME=x.y.z -PVERSION_CODE=n -PKEYSTORE_FILE=... -PKEYSTORE_PASSWORD=... -PKEY_ALIAS=... -PKEY_PASSWORD=...
```

## 🔴 กฎการทำงานที่ห้ามละเมิด
1. **ห้าม push เข้า branch `main` โดยตรง** ทุกการเปลี่ยนแปลงต้องทำบน branch `ai/dev` (หรือ feature branch แยก) แล้วสร้าง Pull Request เข้า main
2. ก่อนเริ่มงานให้สร้าง/checkout branch `ai/dev` เสมอ: `git checkout -b ai/dev`
3. หลัง push branch แล้วให้เช็กสถานะ CI ด้วย: `gh run watch` (หรือดูที่ Actions tab ของ repo)
4. ห้าม commit `local.properties`, `secrets`, หรือไฟล์ keystore ลง repo
5. ก่อน merge ต้องให้ CI ผ่านทุก job (`Assemble debug`, `Unit tests`) และ APK artifact ต้องดาวน์โหลดได้

## หมายเหตุสำหรับผู้พัฒนา
- `ci.yml` เรียกทุก push/PR และ `workflow_dispatch` มีตัวเลือก `run_tests`
- `release.yml` ทำงานเมื่อ push tag `v*` เท่านั้น ต้องตั้ง Secrets `SIGNING_KEYSTORE`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`
- ระบบมีรีคอนเนกต์ WebSocket และ circuit breaker แยกตาม provider (GEMINI/GROQ/CUSTOM/SENSEVOICE) ควรทดสอบกรณีเครือข่ายขาดและ API key หมดโควตาก่อนปล่อย release