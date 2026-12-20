# Pickle Setup Guide

Everything here is free and requires **no credit card**.

## 1. Local prerequisites

- Android Studio (with Android SDK). Note your SDK path (e.g. `~/Android/Sdk`).
- JDK 17+ available to Gradle.

## 2. Supabase project (database + auth + realtime)

1. Go to <https://supabase.com> → sign in → **New project**.
   - Name: `pickle`
   - Region: closest to you (e.g. Mumbai/Singapore)
   - Database password: generate and save it.
2. Wait for provisioning (~2 min).
3. Open **Project Settings → API** (or **Data API**) and copy:
   - **Project URL** → `SUPABASE_URL`
   - **anon / publishable key** → `SUPABASE_ANON_KEY`
4. Create `local.properties` in the repo root:

   ```properties
   sdk.dir=/home/you/Android/Sdk
   SUPABASE_URL=https://<your-project>.supabase.co
   SUPABASE_ANON_KEY=<anon-key>
   ```

   `local.properties` is gitignored. Never put the `service_role` key here.

> Do not run schema SQL yet — it will be added with the first data-layer step (tables, RLS policies, invite code).

### Edge Functions + secrets (needed later for push + invite signup)

Requires the Supabase CLI (`npm i -g supabase`) and `supabase login`.

```bash
supabase link --project-ref <your-project-ref>
supabase secrets set FCM_SERVICE_ACCOUNT='<contents of firebase service-account json>'
supabase functions deploy <function-name>
```

Edge Functions run on the free tier with no card.

## 3. Firebase project (FCM push only)

1. Go to <https://console.firebase.google.com> → **Add project** (analytics optional → skip).
2. **Add app → Android**:
   - Package name: `com.pickle.app`
   - Nickname: `Pickle`
3. Download `google-services.json` and put it at `app/google-services.json` (gitignored).
   - Until this file exists the build still works; the google-services plugin is applied automatically once it's present.
4. In Firebase Console → **Project settings → Service accounts** → **Generate new private key**.
   - Save the JSON somewhere safe **outside the repo**.
   - This becomes the `FCM_SERVICE_ACCOUNT` secret above (used by the Edge Function to send pushes via FCM HTTP v1).

## 4. Build

```bash
./gradlew assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`. Share it directly with the 4–5 users (allow install from unknown sources). No Play Store.

## 5. Verify

1. Install APK → app opens showing **Pickle**.
2. (Once features land) sign up with the static invite code, send a message, confirm it appears on a second phone, lock the first phone and confirm the push arrives.
