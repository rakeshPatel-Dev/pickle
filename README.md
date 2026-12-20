# Pickle

Private Android messaging and meal-coordination app for a small group of friends.

- **Spec:** [docs/FEATURES.MD](docs/FEATURES.MD)
- **Setup (Supabase + FCM):** [docs/SETUP.md](docs/SETUP.md)

## Stack

Kotlin · Jetpack Compose (Material 3) · MVVM · Hilt · Room · Supabase (Auth, Postgres, Realtime, Edge Functions, RLS) · Firebase Cloud Messaging

## Build

```bash
cp local.properties.example local.properties   # fill in SDK path + Supabase keys
./gradlew assembleDebug
./gradlew test
```

Release build (`assembleRelease`) produces a minified APK for private distribution; no Play Store publishing.

## Status

Project skeleton. See development priorities in `docs/FEATURES.MD` (trimmed v1 scope).
