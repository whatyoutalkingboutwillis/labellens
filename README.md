<p align="center"><img src="icon-circle.png" width="120" alt="LabelLens icon"></p>

<h1 align="center">LabelLens</h1>

<p align="center"><strong>Point your phone at a product barcode — get its label decoded in plain English.</strong><br>
Scan → Open Food Facts lookup → an AI breakdown of what's actually inside, plus a quality score at a glance.</p>

<p align="center">
<img alt="Platform" src="https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white">
<img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white">
<img alt="minSdk" src="https://img.shields.io/badge/minSdk-26-blue">
<img alt="License" src="https://img.shields.io/badge/license-PolyForm%20Noncommercial-blue">
</p>

| | | | |
|---|---|---|---|
| ![Onboarding](docs/gallery/onboarding.jpg) | ![Scanner](docs/gallery/scanner-v2.jpg) | ![Verdict](docs/gallery/result-verdict.jpg) | ![LensScore](docs/gallery/lensscore.jpg) |
| ![Personal flags](docs/gallery/personal-flags.jpg) | ![Serving model](docs/gallery/serving-pills.jpg) | ![History](docs/gallery/history.jpg) | ![Settings](docs/gallery/v03-settings.jpg) |

## Features

- **Barcode scan** — CameraX live preview with on-device ML Kit decoding (bundled model; the decode itself works without a network)
- **Product lookup** — Open Food Facts API v2 (free, keyless), across food, pet, beauty and general products
- **AI breakdown** — Gemini reads the label and explains the ingredients in plain English: what stands out, what to watch for
- **LensScore** — a single quality read on the product at a glance
- **Personal flags** — mark the ingredients/allergens you care about; they light up on every scan
- **Serving model** — per-serving nutrition where the label provides it
- **Scan history** — everything you've scanned, kept locally on the device
- Material 3 with dynamic color and dark mode

## Stack

- Kotlin + Jetpack Compose (Material 3, dynamic color, dark mode)
- CameraX 1.7 + ML Kit barcode scanning (on-device decode, bundled model)
- Open Food Facts API v2 (free, no key — one call per scan)
- Gemini API (`gemini-3.8-flash`, free tier) for the AI breakdown
- OkHttp 5 + kotlinx-serialization; Coil 3 for product photos
- AGP 9.5.3 / Gradle 9.6.0 / Kotlin 2.4.21 / compileSdk 37.2 / minSdk 26 / targetSdk 36

## Build & run

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Enable the AI breakdown

The app runs without it (raw ingredients + Nutri-Score still show), but the AI text needs a key:

1. Get a free key: https://aistudio.google.com/apikey
2. `cp app/keys.xml.example app/src/main/res/values/keys.xml`
3. Paste the key into `app/src/main/res/values/keys.xml` → rebuild.

`keys.xml` is gitignored — never commit it. Change `gemini_model` there to swap models.

## Project structure

```
app/src/main/java/com/whatyoutalkingboutwillis/labellens/
  MainActivity.kt             entry point + navigation host
  AppViewModel.kt             scan → lookup → AI orchestration, screen state
  scan/BarcodeAnalyzer.kt     CameraX analyzer + ML Kit barcode decode
  scan/LabelTextAnalyzer.kt   CameraX analyzer + ML Kit on-device OCR (label photo path)
  data/
    OpenFoodFacts.kt          OFF API v2 client + product model
    Gemini.kt                 AI breakdown calls (optional relay support)
    Score.kt                  LensScore computation
    ProfileStore.kt           personal ingredient flags
    ScanHistory.kt            local scan history
    SettingsStore.kt          settings + key resolution
  ui/
    App.kt                    root composable + navigation
    ScannerScreen · ResultScreen · HistoryScreen · OnboardingScreen · SettingsScreen
    theme/Theme.kt            Material 3 theme
```

## What v1 does NOT do

- No accounts, no sync, no cloud history (profile and history are device-local)
- No learned allergen inference (diet flags match declared preferences against the
  ingredient text — they don't learn from your behaviour)
- No nutrition parsing out of OCR text (a label photo is decoded by the AI, but its
  numbers don't feed the score or the nutrition pills yet)
- No "not found → manual add to database" flow (misses offer the label-photo path and
  an Open Food Facts contribute link instead)

## Known limits

- Open Food Facts is crowd-sourced: common US groceries hit, obscure UPCs may miss.
- Gemini free tier has daily request limits — fine for personal use, plan paid tier before a public launch.

## License

[PolyForm Noncommercial 1.0.0](LICENSE) — free to read, learn from, and use for **noncommercial** purposes. **Commercial use is not permitted** without a separate license from the author.
