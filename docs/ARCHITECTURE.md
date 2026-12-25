# Pickle — Architecture & How It Works

Pickle is a private Android app for up to 5 friends to coordinate meals (breakfast / lunch / dinner) without cluttering WhatsApp.

**Stack:** Kotlin · Jetpack Compose (Material 3) · MVVM · Hilt · KSP · Ktor · supabase-kt · Supabase (Postgres, Auth, Realtime, RLS) · Firebase Cloud Messaging (optional push path).

---

## 1. What works in the app

| Area | Behaviour |
|---|---|
| Registration | Username + display name + password + **static invite code** (`PICKLE2026`). Limited to 5 users. No email needed. |
| Login | Username + password, session persisted on device. |
| Home | Four tabs: **Chats** (greeting, "Your crew" row to open DMs, conversation list with preview/time/unread badge/mute icon, "New chat" dialog with groups, long-press a chat to mute or delete), **Meals** (active invitations), **People** (friends + groups), **Settings** (profile, notifications, password, logout). |
| Direct chats | One per pair (enforced by `direct_key`), created atomically via `get_or_create_direct` RPC. |
| Group chats | Create with name + selected friends, rename, add/remove members, leave group. Any member can manage (no owner — trimmed v1). A group with zero members left is deleted automatically (cascades messages/invitations). |
| Text messaging | Real-time send/receive, multiline, sender names in groups, timestamps, optimistic append. Consecutive messages from one person within 2 minutes collapse into one group (name, joined bubble corners and clock shown once per group). Swipe received messages right / your own messages left to reply (reply arrow + haptic at the 56dp threshold), or long-press for the menu. A short bundled ogg (`res/raw/send_sound.ogg`, SoundPool, `USAGE_ASSISTANCE_SONIFICATION`) plays once the server confirms a send; offline-queued messages stay silent and silent/vibrate mode mutes it. Your own messages carry a clock icon while queued in the outbox, a single tick once the server has them, and a green double tick when every other member's `conversation_members.last_read_at` is at or past the message (`readByOthers`); no per-device "delivered" state is tracked. Long-press your own message within 2 minutes of sending to Edit (shows “· edited”) or Delete (shows “This message was deleted”); others cannot edit/delete it. |
| Meal invitations | One-tap 🍳 Breakfast / 🍛 Lunch / 🍽 Dinner / 🍵 Tea buttons. Rendered as colourful cards with countdown, expiry, and 4 response buttons: Going 🙌, Maybe 🤔, Not going 🙅, Wait for me 🏃. Responses are live for everyone, changeable until expiry. |
| Expiry | Default 15 minutes; the sender can close their own invitation early via `close_invitation` RPC (sets `expires_at = now()`). Enforced **server-side** by a Postgres trigger (`INVITATION_EXPIRED`) plus RLS checks; UI just disables buttons. |
| Notifications | Foreground realtime service listens to Supabase and posts notifications for messages, new invitations and responses to your invitations. Tapping a notification opens that chat. FCM data messages are handled by `PickleFirebaseService`; the `send-push` Edge Function sends them through the Firebase v1 API. Per-conversation mute suppresses both local notifications and server push for that chat. |
| Offline | Room snapshot cache (`OfflineCache`) shows the last loaded Home/chat immediately; `OutboxManager` queues failed sends and flushes on reload/reconnect. |
| Profile | Edit display name, pick an illustrated avatar (or keep initials + colour), change password, theme (system/light/dark), global message/meal notification toggles, invite code, version display, logout. |
| Extras | `AppUpdater` checks GitHub releases on resume; `gmail-bot` Edge Function DMs connected users a digest from their Gmail accounts. |

---

## 2. Project layout

```
app/src/main/java/com/pickle/app/
  PickleApplication.kt        Hilt app + notification channels
  MainActivity.kt             Edge-to-edge Compose host, notification intent handling, app visibility flag
  data/
    Models.kt                 @Serializable DTOs (tables + insert payloads)
    AuthRepository.kt         Signup via Auth REST, login/logout, profiles, device token
    ChatRepository.kt         Conversations, messages, invitations, responses, group RPCs
    local/                    Room cache (`OfflineCache`), outbox, cache models
  di/AppModule.kt             SupabaseClient + Ktor HttpClient providers
  notifications/
    NotificationHelper.kt     Channels, notification builders, deep-link extras
    PickleRealtimeService.kt  Foreground service: realtime listener → local notifications
    PickleFirebaseService.kt  FCM data-message handler
  ui/
    PickleApp.kt              Auth-state gate + Navigation (home / chat/{id} / profile)
    RootViewModel.kt          Exposes Supabase sessionStatus
    auth/ home/ chat/ profile/
    components/Components.kt  Shared dialogs, rows, avatars, controls
    theme/                    Colours, shapes, typography
  util/                       ActiveChat, AppPreferences, PresenceManager, TypingSound,
                              NetworkStatus, AppUpdater, time formatting
supabase/migrations/          Versioned schema/RLS/RPC/trigger migrations (incremental)
supabase/functions/
  send-push/                  FCM v1 sender (skips muted conversations)
  gmail-bot/                  Gmail OAuth + digest DM bot
docs/
  FEATURES.MD                 Product spec
  SETUP.md                    Supabase + Firebase + Gmail bot setup
  ARCHITECTURE.md             This file
```

---

## 3. Database schema (Supabase Postgres)

| Table | Purpose | Key columns |
|---|---|---|
| `profiles` | User profile linked 1:1 to `auth.users` (auto-created by trigger) | `id`, `username` unique, `display_name`, `avatar`, `last_active_at` |
| `deleted_users` | Preserves display identity after account deletion so old messages keep sender names | `user_id`, `username`, `display_name`, `deleted_at` |
| `conversations` | Direct or group chat | `type` (`direct`/`group`), `name`, `direct_key` unique |
| `conversation_members` | Membership join table + per-user chat state | PK `(conversation_id, user_id)`, `last_read_at`, `hidden_at`, `muted` |
| `messages` | Text messages (sender can edit/soft-delete own) | `conversation_id`, `sender_id`, `body`, `created_at`, `edited_at`, `deleted_at`, `reply_to_id` |
| `meal_invitations` | Structured meal invite | `meal_type` (`breakfast`/`lunch`/`dinner`/`tea`), `expires_at` default `now()+15m`, `scheduled_for` |
| `invitation_responses` | One response per user per invitation | PK `(invitation_id, user_id)`, `response` |
| `device_tokens` | FCM token per user | `user_id` PK, `token` |

Private schema (not reachable through the API):

- `private.app_config` — holds `invite_code = PICKLE2026`.
- `private.before_auth_user_insert()` — trigger on `auth.users` BEFORE INSERT: enforces max 5 users, checks invite code against `app_config`, validates/normalizes username, rejects duplicates, auto-confirms email.
- `private.after_auth_user_insert()` — creates the matching `profiles` row from signup metadata.
- `private.guard_invitation_response()` — trigger on `invitation_responses` that rejects inserts/updates after `expires_at` and stamps `updated_at`.
- `private.guard_message_update()` — trigger on `messages`: only the sender can update; immutable fields (conversation/sender/created_at); editing is only allowed within 2 minutes of `created_at` (`EDIT_WINDOW_EXPIRED`), trims text and stamps `edited_at`; soft delete (allowed any time) sets `deleted_at = now()` and clears `body`; deleted messages cannot be edited again (`MESSAGE_DELETED`).
- `private.cleanup_empty_conversation()` — trigger on `conversation_members` AFTER DELETE: deletes the group when its last member leaves (or account is deleted), so no orphan groups remain.

### RPCs (`security definer`, authenticated only)

- `get_or_create_direct(p_other uuid) -> uuid` — finds/creates the pair conversation and both memberships.
- `create_group(p_name text, p_members uuid[]) -> uuid` — creates group + adds creator and selected friends.
- `add_group_member(p_conversation uuid, p_user uuid)` / `remove_group_member(...)` — membership changes after verifying caller is a member of a group. Any group member can manage membership/rename (no owner role).
- `is_conversation_member(p_conversation uuid) -> boolean` — helper used by RLS policies.
- `mark_conversation_read(p_conversation uuid)` / `hide_conversation(p_conversation uuid)` — per-user `last_read_at` / `hidden_at`.
- `close_invitation(p_invitation uuid)` — sender ends an invitation early.
- `set_conversation_muted(p_conversation uuid, p_muted boolean)` — toggles `conversation_members.muted` for the caller.

### Row Level Security

Every table has RLS enabled:

- `profiles`: any authenticated user can read all profiles; update own row only.
- `conversations`, `conversation_members`, `messages`, `meal_invitations`, `invitation_responses`: readable only when the caller is a member of the conversation (helper function). Messages/invitations insert only as yourself; messages update policy allows only `sender_id = auth.uid()` (edit/delete own). Responses: only your own row, only if you are a member **and** `expires_at > now()`.
- `device_tokens`: own row only.
- Realtime publication includes `messages`, `meal_invitations`, `invitation_responses`, `conversations`, `conversation_members` so Postgres changes are delivered respecting the same RLS.
- All public tables use `REPLICA IDENTITY FULL` (in the migration) so Realtime can evaluate RLS on UPDATE/DELETE events; without it UPDATE events for `invitation_responses` were not delivered.

---

## 4. Auth flow

1. **Register** → app POSTs directly to `${SUPABASE_URL}/auth/v1/signup` with email `username@pickle.local`, password, and metadata `{username, display_name, invite_code}`.
2. Postgres trigger validates the invite code, 5-user cap and username uniqueness before the user row is written. Errors like `INVALID_INVITE_CODE` are mapped to friendly messages in `AuthRepository`.
3. Trigger marks the user confirmed and creates the profile row.
4. App calls `signInWith(Email)` with the same credentials. Supabase session is persisted by supabase-kt's default session manager.
5. `PickleApp` observes `auth.sessionStatus`: `Initializing` → splash, `NotAuthenticated` → AuthScreen, `Authenticated` → main navigation.

No Edge Functions or service-role keys are required.

---

## 5. Real-time & notifications

- **Chat screens** subscribe to Postgres change flows on their channel (messages, invitations, responses, members, conversation updates) and update state live. The channel topic is the shared, **private** `conversation:<id>` (`isPrivate = true`), so Broadcast reaches every member; joining and sending are gated by RLS policies on `realtime.messages` (`20261221060000_realtime_private_channels.sql`).
- **Typing indicator** rides Realtime Broadcast on that channel, no DB rows: `ChatViewModel.setTyping()` sends `{user_id, typing}` at most once per 2 s while the input holds text, and `typing = false` on send/clear. The header shows "<name> is typing…" while events are younger than `TYPING_TIMEOUT_MS` (4 s). It only shows while both people have that chat open, because the channel lives with the screen.
- **Socket healing**: after a channel resubscribe (`status == SUBSCRIBED` more than once) the chat calls `load()` to refetch messages missed while the socket was down; dedupe by message id prevents doubles.
- **Ktor engine:** the Supabase client uses `OkHttp.create()` (`ktor-client-okhttp`). The `ktor-client-android` engine does **not** support `WebSocketCapability`, so Realtime silently failed to connect with it — keep OkHttp on the Supabase client.
- **Home** subscribes to messages/invitations/member/conversation changes and refreshes summaries.
- **Background notifications**: `PickleRealtimeService` is a `specialUse` foreground service started after login and stopped on logout. It subscribes to `messages`, `meal_invitations`, `invitation_responses` and `conversation_members` and posts a system notification when someone else acts. Notifications are suppressed for the conversation currently open in the foreground, and skipped for conversations the user muted (`conversation_members.muted`, cached locally in `AppPreferences` and updated live). Tapping a notification launches `MainActivity` with `extra_conversation_id`, which navigates straight into that chat.
- **FCM**: `PickleFirebaseService` handles data messages (`title`, `body`, `conversation_id`, `type`), refreshes `device_tokens` via `onNewToken`, and suppresses alerts for the open chat. The `send-push` Edge Function sends data-only high-priority FCM messages through the Firebase v1 API. Postgres triggers on `messages`, `meal_invitations` and `invitation_responses` call it via `pg_net`; the trigger reads the function URL + shared secret from `private.app_config`, and the function verifies the `x-pickle-secret` header. The Firebase service account lives only in Edge Function secrets.
- **Mute**: Long-pressing a chat on Home opens mute/delete actions. Mute is per-user, stored on `conversation_members.muted`, and enforced in three places: local notification code (realtime service + FCM service), `send-push` (skips muted members/senders), and the UI (muted icon on the row). Global message/meal toggles stay in Settings.
- **Duplicates**: Realtime and FCM can both deliver the same event, so `NotificationHelper` drops repeated notification IDs seen within 10 seconds.

Trade-off: the foreground service shows an ongoing low-priority notification ("Pickle is ready") and some OEM battery savers may still kill it. FCM is now the off-device delivery path; the foreground service remains a realtime fallback and keeps the chat connection warm.

---

## 6. UI / design

- Cream background, pickle-green gradients, deep amber/tomato/indigo meal cards with white text for strong contrast, rounded 24–28dp cards and pill buttons. Avatars use a dark, colour-safe palette with white initials.
- Avatars are bundled DiceBear `adventurer-neutral` unisex face illustrations (`res/drawable-nodpi/avatar_*.webp`), chosen from Settings and stored in `profiles.avatar`; null falls back to colour hash + initial. Mail Bot uses the bundled `mailbot_avatar.png` via the `mailbot` avatar key.
- Meal invitations use Material icons, countdown text and big tap targets for one-handed use while walking to the mess.
- Dialogs all share `PickleDialog`: icon + title header, body content, then a separated action row (Cancel / primary action). Used for new group, group details, message options, edit and delete.
- Playful motion: logo sway on Auth, logo pulse on splash, list items animate in/out, selected meal response chips spring-bounce. `rememberReducedMotion()` reads `Settings.Global.ANIMATOR_DURATION_SCALE`; when 0 (Android "Remove animations") all custom animations are disabled/snapped.
- Dark theme uses deep green-black surfaces; follows system setting.

---

## 7. Deliberately deferred (trimmed v1)

No uploaded profile photos (preset illustrated avatars only; fallback is initials + colour hash), message reactions, media/voice/video/calls, owner-only group permissions (any member manages), per-device delivery receipts, message search, or pinned chats. Offline cache/outbox, unread badges, typing indicators, presence, replies, read receipts, per-conversation mute and themes are implemented. `docs/FEATURES.MD` keeps the full product vision; these can be layered on without changing the schema significantly.

---

## 8. Testing done

### Backend (live Supabase project, via REST/psql)
- Wrong invite code rejected (`INVALID_INVITE_CODE`); correct code auto-confirms and triggers profile creation.
- Max-5 users cap and duplicate username enforced by trigger.
- `get_or_create_direct` idempotent; `create_group` adds creator + selected members.
- Non-member sees `[]` for messages/invitations and insert is blocked by RLS (`42501`).
- Invitation → response insert and change work; response after `expires_at` rejected with `INVITATION_EXPIRED`.
- Message edit/delete: sender edit sets `edited_at` + new body; non-sender PATCH returns `[]` and leaves row unchanged; sender delete clears body + sets `deleted_at`; editing a deleted message fails with `MESSAGE_DELETED`.
- Group auto-delete: group with both members removed no longer exists (`count = 0` in conversations).
- Realtime publication includes `messages`, `meal_invitations`, `invitation_responses`, `conversations`, `conversation_members`.

### On-device (Android 16 / API 36 emulator, `app-debug.apk`)
- Signup with `PICKLE2026` from the UI → notification permission prompt (ALLOW) → Home shows "Hey Kunal 👋" and foreground service running (`isForeground=true`).
- Second user created via REST; DM message delivered live to Home + system notification (`Bob B` / message text) with correct title/body.
- Opened chat, sent message from app (persisted in Postgres), sent Dinner invitation → card rendered with emoji, countdown and 4 response buttons.
- Second user responded Going → card updated live to "🙌 Going (1): Bob"; tapping "Wait for me 🏃" in app persisted `kunal=wait_for_me`.
- Background (`HOME`): invitation notification ("Bob B is heading for dinner 🍽 — tap to join!"), response notification ("Your dinner plan 🍽" / "Bob B is going 🙌"), UPDATE response notification ("Bob B is a maybe 🤔").
- Notification deep link (`extra_conversation_id`) launched straight into the chat.
- Expired invitation card shows "You · Expired" + "⏰ This invite expired — start a new one!", buttons disabled, tapping did not create a response row.
- Created group "Mess Squad" with Bob from UI → group chat opened with "2 pickle pals", group info dialog shows members / Remove / Leave group.
- Realtime connection log confirmed `Connected to realtime websocket!`; no `FATAL EXCEPTION` in logcat.

### Bugs found & fixed during device testing
1. Realtime failed with `Engine doesn't support WebSocketCapability` → switched Supabase client to OkHttp engine.
2. Response UPDATE events missing with RLS → set `REPLICA IDENTITY FULL` on public tables.
3. Response notification REST lookup ran with anon token when session wasn't ready → service now awaits auth init and caches its own invitations instead of querying mid-stream.

After testing, all test users/conversations were deleted; database is clean (0 users/profiles/conversations).
