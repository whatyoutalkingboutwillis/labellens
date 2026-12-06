# LabelLens

Point your phone at a product barcode; get its ingredients decoded in plain English.

**Core loop:** scan → Open Food Facts lookup → Gemini explains the label. Nothing else in v1.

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
2. `cp app/keys.xml.example app/src/main/res/values/keys.xml` (already done on this machine)
3. Paste the key into `app/src/main/res/values/keys.xml` → rebuild.

`keys.xml` is gitignored — never commit it. Change `gemini_model` there to swap models.

## What v1 does NOT do

- No accounts, no sync, no history
- No diet profiles / personalized allergen flags
- No non-food products (cosmetics/general UPCs), no on-label photo OCR fallback
- No "not found → manual add to database" flow (misses just dead-end politely)

## Known limits

- Open Food Facts is crowd-sourced: common US groceries hit, obscure UPCs may miss.
- Gemini free tier has daily request limits — fine for personal use, plan paid tier before
  public launch.
