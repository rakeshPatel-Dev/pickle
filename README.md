# Pickle 🥒

Private Android messaging + meal-coordination app for a small group of friends (max 5 users). Replaces the "let's go for dinner" WhatsApp clutter with one-tap meal invitations and real-time responses.

- **Spec:** [docs/FEATURES.MD](docs/FEATURES.MD)
- **Setup:** [docs/SETUP.md](docs/SETUP.md)
- **How it works:** [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)

## Stack

Kotlin · Jetpack Compose (Material 3) · MVVM · Hilt · Navigation Compose · Ktor · Supabase (Postgres, Auth, Realtime, RLS) · FCM-ready

## Features (v1)

- Invitation-only signup with static code `PICKLE2026` (max 5 users)
- Username/password login with persisted session
- Direct and group chats with real-time messages, edit/delete your own messages (long-press), pending/read not needed
- Meal invitations (🍳 / 🍛 / 🍽) with Going / Maybe / Not going / Wait for me responses, live counts, sender-closeable and 15-minute expiry enforced server-side
- Background notifications via realtime foreground service, tap-to-open chat
- Playful Material 3 UI, light/dark

## Build

```bash
cp local.properties.example local.properties   # fill SDK path, Supabase keys and release signing keys
./gradlew assembleRelease
```

Signed release APK: `app/build/outputs/apk/release/app-release.apk`. Private sideload distribution only.
