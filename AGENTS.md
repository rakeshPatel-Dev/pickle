# Pickle - Agent Instructions

Private Android messaging + meal-coordination app for max 5 users. Product spec: `docs/FEATURES.MD`. Architecture: `docs/ARCHITECTURE.md`. Setup: `docs/SETUP.md`.

## Stack & Structure
- **Path:** single Android module in `app/` (Kotlin, Jetpack Compose, Hilt, KSP, Room dep, Navigation Compose, Supabase, FCM-ready)
- **Namespace / appId:** `com.pickle.app`
- **Package root:** `app/src/main/java/com/pickle/app/`
- **Backend:** Supabase Postgres + Auth + Realtime + RLS; static invite code in `private.app_config` (`PICKLE2026`); signup enforced by `auth.users` trigger (max 5 users, auto-confirm); group/direct RPCs are `security definer`
- **Migrations:** `supabase/migrations/20261220000000_init.sql` (live project `bvurjoitvqnakixktkhv`; connect via `aws-1-ap-south-1.pooler.supabase.com` with user `postgres.<ref>`)
- **min/target SDK:** 26 / 37, Java 17, universal APK (no ABI splits)
- **Supabase client engine:** must use `OkHttp.create()` (`ktor-client-okhttp`); the Android engine lacks WebSocket support so Realtime fails silently with it. Public tables use `REPLICA IDENTITY FULL` for Realtime UPDATE events under RLS.
- **Background notifications:** `PickleRealtimeService` foreground service (`specialUse`) listening to Supabase Realtime; `PickleFirebaseService` handles FCM data messages if a sender is later deployed (no Edge Functions currently deployed).
- Chat Realtime uses the private topic `conversation:<id>`; typing indicators are Broadcast payloads (`TypingEvent`), never DB rows. RLS on `realtime.messages` is required (`20261221060000_realtime_private_channels.sql`) — without it the channel join fails for a member.

## Commands
```bash
./gradlew assembleRelease    # Signed, minified release APK (use this for the phone)
./gradlew assembleDebug      # Debug APK
./gradlew test               # Unit tests
```
Release signing: `pickle-release-key.jks` (gitignored) + `RELEASE_STORE_FILE` / `RELEASE_STORE_PASSWORD` / `RELEASE_KEY_ALIAS` / `RELEASE_KEY_PASSWORD` in `local.properties`. Install release over debug requires uninstalling debug once (different signing keys).
Requires `local.properties` with `sdk.dir`, `SUPABASE_URL`, `SUPABASE_ANON_KEY` (see `local.properties.example`).
`app/google-services.json` is gitignored and present locally; the google-services plugin is applied only when it exists.

## Rules
- Never commit `local.properties`, service-role keys, FCM private keys, `*adminsdk*.json`, or `google-services.json`.
- Only the Supabase anon key may be embedded in the app; all sensitive operations go through RLS / `security definer` RPCs.
- Server-generated timestamps; invitation expiry enforced in Postgres (`guard_invitation_response` trigger + RLS `expires_at > now()`), not only client-side.
- Messages: sender can edit (within 2 minutes, matching `MESSAGE_EDIT_WINDOW_MS`) or soft-delete own (`edited_at`, `deleted_at`, trigger `guard_message_update`); deleted body is cleared and shows placeholder. Empty groups are auto-deleted by `cleanup_empty_conversation` trigger.
- Chat bubbles group consecutive messages from the same sender within `MESSAGE_GROUP_WINDOW_MS` (2 min, same day): one sender name, joined corners, one clock per group; meal cards always break a group.
- v1 is deliberately trimmed: no offline outbox, delivered receipts, typing, presence, replies, notification prefs, profile pictures, calls, or media.
