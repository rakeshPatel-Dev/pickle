# Pickle Setup Guide

Everything here is free and requires **no credit card** (done for the current project).

## 1. Local prerequisites

- Android Studio / Android SDK (this machine: `/home/patel/Android/Sdk`).
- JDK 17+ for Gradle.

`local.properties` (gitignored) must contain:

```properties
sdk.dir=/home/patel/Android/Sdk
SUPABASE_URL=https://<project-ref>.supabase.co
SUPABASE_ANON_KEY=<anon-key>
DB_PASSWORD=<database-password>   # only needed for psql/migrations, not read by the app build
```

## 2. Supabase project (already created)

Project ref: `bvurjoitvqnakixktkhv`.

### Schema

The complete schema + RLS + trigger + RPC migration lives in:

```
supabase/migrations/20261220000000_init.sql
```

It has already been applied to the live project. To re-apply or recreate on a fresh project:

- **Supabase Dashboard → SQL Editor**: paste the file contents and Run, or
- **psql via the pooler** (direct `db.<ref>.supabase.co` is IPv6-only and can be refused on some networks):

```bash
PGPASSWORD="$DB_PASSWORD" psql \
  "host=aws-1-ap-south-1.pooler.supabase.com port=5432 dbname=postgres user=postgres.bvurjoitvqnakixktkhv sslmode=require" \
  -v ON_ERROR_STOP=1 -f supabase/migrations/20261220000000_init.sql
```

### Invite code

Static code stored in `private.app_config`: **`PICKLE2026`**

Change it when you want (SQL Editor):

```sql
update private.app_config set value = 'NEWCODE' where key = 'invite_code';
```

Registration is invitation-only and capped at 5 users — enforced by a trigger on `auth.users`, so it cannot be bypassed from the app.

### Auth settings

No dashboard change needed: `mailer_autoconfirm` can stay off because the signup trigger marks users confirmed automatically (usernames are mapped to fake emails `username@pickle.local`; no real emails are sent).

## 3. Firebase push (deployed)

Already configured via `app/google-services.json` (ignored by git). The app registers its FCM token in `device_tokens` and handles data messages. The `send-push` Edge Function is deployed and triggered by Postgres (`supabase/migrations/20261221030000_push_notifications.sql`).

Secrets (set in the Supabase project, never committed):
- `FCM_SERVICE_ACCOUNT` — compact Firebase admin service-account JSON.
- `PICKLE_PUSH_SECRET` — random shared secret also stored in `private.app_config` as `push_function_secret`.

Function config is `verify_jwt = false`; it accepts only requests carrying `x-pickle-secret`. `supabase/migrations/20261221040000_service_role_grants.sql` gives the service role the table privileges the function needs. Admin service-account key stays outside git.

```bash
supabase link --project-ref bvurjoitvqnakixktkhv
supabase secrets set --env-file <local-secrets-file> --project-ref bvurjoitvqnakixktkhv
supabase functions deploy send-push --project-ref bvurjoitvqnakixktkhv --no-verify-jwt
```

## 4. Build & install

```bash
./gradlew assembleRelease
```

### Releases and auto-update

The app checks the latest GitHub Release (`rakeshPatel-Dev/pickle`, configurable via `GITHUB_REPO`), compares the tag (`vX.Y.Z`) with `BuildConfig.VERSION_NAME`, downloads `pickle-release.apk`, and opens the Android installer. Android still asks the user once to allow installs from Pickle.

Pushing a tag like `v0.2.0` runs `.github/workflows/release.yml`, builds the signed release, and publishes the APK asset. The workflow expects these GitHub Actions secrets:

- `SUPABASE_URL`, `SUPABASE_ANON_KEY`
- `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`
- `GOOGLE_SERVICES_JSON_BASE64`

- Signed, minified release APK: `app/build/outputs/apk/release/app-release.apk` (~2.9 MB).
- Signing uses `pickle-release-key.jks` in the repo root (gitignored) and the `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` keys in `local.properties` (gitignored). Keep the keystore and passwords safe and backed up: future updates must be signed with the same key.
- Release build is verified on an Android 16 (API 36) emulator (fresh install, signup with the invite code, Home loads) and installed on the connected phone. Debug APK is still available with `./gradlew assembleDebug`.

Verified end-to-end on an Android 16 (API 36) emulator with the app: signup, DM, group, live messages, meal invitations/responses, expiry and background notifications all pass (details in `docs/ARCHITECTURE.md` §8).

```bash
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk` — share this directly with friends (allow "install unknown apps"). No Play Store publishing.

Install on a connected phone:

```bash
~/Android/Sdk/platform-tools/adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 5. First run checklist

1. Install APK, open **Pickle**.
2. Tap **Join 🎉**, enter display name, username (e.g. `kunal`), password (6+ chars) and invite code `PICKLE2026`.
3. Allow notifications when Android asks.
4. Tap a friend in "Your crew" to open a DM, or **＋ Group** to make a group.
5. Hit 🍳 / 🍛 / 🍽 to send a meal invitation; friends respond Going / Maybe / Not going / Wait for me.
6. Lock the phone and send a message/invite from another phone — a notification should arrive and open the chat.

## 6. Troubleshooting

- **No notifications on a Xiaomi/Oppo/Vivo/Realme**: disable battery optimisation for Pickle (Settings → Apps → Pickle → Battery → Unrestricted) and allow autostart. The foreground service should stay alive otherwise.
- **"Pickle is listening" notification is always there**: expected — that's the realtime service keeping notifications working without a push server.
- **Signup fails with invite message**: check the code and that fewer than 5 accounts exist.
- **Gradle SDK error**: fix `sdk.dir` in `local.properties`.
