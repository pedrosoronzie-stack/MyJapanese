# Nihongo Workbench 🇯🇵

An Android Japanese learning app built with **Kotlin** and **Jetpack Compose**, combining structured Hiragana, Katakana, and Kanji drills with a **popup-free Live AI Voice Tutor** powered by the **Gemini API**.

---

## Features

### Choose Your Language: Japanese, Korean or Chinese
- **Language picker on launch:** Every time the app opens it asks what you want to learn. The language you picked last time is highlighted, and you can switch any time from the "Learning … · Change" chip on the main menu.
- **Japanese 日本語:** Hiragana, Katakana & Kanji (romaji).
- **Korean 한국어:** Hangul vowels (21), consonants (19) and syllable blocks incl. 받침 (Revised Romanization).
- **Chinese 中文:** Mandarin numbers, core Hanzi and everyday Hanzi in simplified characters (tone-marked pinyin).
- **Separate progress per language:** Mastery and quiz logs are stored per language. Japanese keeps the original storage, so existing progress is untouched.
- **Everything follows the language:** mastery exam (Kana / Hangul / Hanzi), conversation course (Greetings unit for each language), AI tutor prompts, pronunciation checks, and text-to-speech voice (ja-JP, ko-KR, zh-CN; install the matching TTS voice data on the device).

### Script Mastery & Progressive Lessons
- **Hiragana, Katakana & Core Kanji:** Organized into bite-sized lesson rows (Vowels, K-Row, S-Row, etc.) with progressive unlocking as you reach *Familiar* status.
- **5-Tier Mastery System (`Unranked` → `Mastered V ★5`):** Tracks per-character accuracy, streaks, response speed, and distinct session completions.
- **Spiral Review Quizzes:** Dynamically blends newly unlocked characters with weighted review items from earlier rows so weak characters return more frequently.
- **Comprehensive Kana Mastery Exam:** 25-question mixed exam across Hiragana and Katakana that unlocks prestige tiers (`★2` to `★5`) and generates a readiness rank & weakest/strongest row analysis.

### Interactive Study & Handwriting Evaluator
- **Flip Flashcards:** Tap-to-flip cards with romaji, pronunciation/meaning hints, and native Japanese Text-to-Speech (`TTS`) audio playback.
- **Handwriting Canvas:** Freehand stroke drawing with toggleable character guides and a custom grid-based evaluation engine (`recall`, `precision`, `IoU`, bounding-box scaling, and expected stroke-count verification).

### Live AI Voice Tutor (Gemini Multimodal)
- **Popup-Free Direct Voice Capture:** Uses `AudioRecord` with adaptive ambient noise calibration (`16 kHz` mono PCM → WAV) and automatic pause detection—bypassing finicky system speech dialogs.
- **Direct Audio Understanding & TTS Replies:** Streams recorded voice audio directly to Gemini (`inlineData`), transcribing what you said and responding out loud in beginner-friendly English with Japanese examples and romaji.
- **Backup Voice & Quick Prompts:** Includes optional Google voice dialog fallback, live captions (`CC`), and one-tap starter prompts tailored to the active character or script.

### Persistent Progress & Quiz Logs
- Saves character mastery statistics and historical quiz/exam logs locally using `SharedPreferences` (`JSON` serialization).

---

## Tech Stack

- **Language:** Kotlin
- **UI Framework:** Jetpack Compose (Material 3)
- **Networking:** OkHttp (`generativelanguage.googleapis.com` REST API)
- **AI Integration:** Google Gemini API (`gemini-3.5-flash-lite` / fallback models with multimodal audio input & structured JSON output)
- **Audio & Speech:** Android `AudioRecord` (16 kHz WAV capture) + Android `TextToSpeech`
- **Graphics & Evaluation:** Compose `Canvas` + Android `Bitmap` grid rasterization

---

## Gemini API Key

The app no longer ships with an API key. Get a free key at <https://aistudio.google.com/apikey>, then in the app open **Settings** (main menu, top right) and paste it into the **Gemini API Key** box at the bottom. Use **Test key** to confirm it works. The key is stored only on your device and is excluded from Android backups. Without a key, lessons, quizzes and drawing practice still work; only the AI tutor features need it.

---

## Project Structure

```text
app/src/main/java/com/example/myjapanese/
├── Data/
│   └── Data.kt                   # Kana/Kanji datasets, lesson rows & SharedPreferences stores
├── Logic/
│   ├── LanguageTutorClient.kt    # Gemini REST client (text + multimodal WAV audio), language-aware prompts
│   ├── Logic.kt                  # Progressive quiz planner, exam analyzer & handwriting grader
│   └── VoiceRecorder.kt          # Direct AudioRecord capture with noise calibration & WAV encoder
├── Model/
│   └── ...                       # Data models (KanaItem, CharacterStats, MasteryTier, WritingEvaluation)
├── Screen/
│   ├── LiveTutorScreen.kt        # Full-screen orb-based AI voice tutor session
│   ├── MenuAndHubScreens.kt      # Main menu, script character hubs & quiz/exam logs
│   ├── StudyScreen.kt            # Flip flashcards & handwriting practice canvas
│   └── TutorCompanionSheet.kt    # Bottom-sheet text/voice tutor companion
├── Theme/
│   └── ...                       # App color palette & typography
└── JapaneseAppRoot.kt            # Top-level navigation & TTS state management
