# Pickle - Agent Instructions

Private Android messaging + meal-coordination app for max 5 users. Product spec: `docs/FEATURES.MD`.

## Stack & Structure
- **Path:** single Android module in `app/` (Kotlin, Jetpack Compose, Hilt, Room, Navigation Compose, Supabase, FCM)
- **Namespace / appId:** `com.pickle.app`
- **Package root:** `app/src/main/java/com/pickle/app/`
- **Backend:** Supabase Postgres + Auth + Realtime + Edge Functions (FCM sender), RLS on every table
- **min/target SDK:** 26 / 37, Java 11, universal APK (no ABI splits)

## Commands
```bash
./gradlew assembleDebug      # Debug APK
./gradlew assembleRelease    # Release APK
./gradlew test               # Unit tests
```
Requires `local.properties` with `sdk.dir`, `SUPABASE_URL`, `SUPABASE_ANON_KEY` (see `local.properties.example`).
`app/google-services.json` is optional until FCM is set up; the google-services plugin is applied only when it exists.

## Rules
- Never commit `local.properties`, service-role keys, FCM private keys, or `google-services.json`.
- Only the Supabase anon key may be embedded in the app; all sensitive operations go through Edge Functions / RLS.
- Server-generated timestamps; invitation expiry enforced in Postgres (`expires_at > now()`), not only client-side.
- v1 is deliberately trimmed: no offline outbox, delivered receipts, typing, presence, edit/delete, replies, notification prefs, profile pictures, calls, or media.
