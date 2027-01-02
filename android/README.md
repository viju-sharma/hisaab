# Hisaab for Android

Kotlin and Compose, one module, talking to `/api/v1` in this repository.
The design and its data-safety rules are in [docs/android/DESIGN.md](../docs/android/DESIGN.md).

## Run it

1. Start the web app against a **local** database: `DATABASE_URL=postgres://… pnpm dev`
2. `adb reverse tcp:3000 tcp:3000`
3. `cd android && ./gradlew installDebug`

Debug builds install beside the real app as "Hisaab Dev" and never use the live site.

## Settings

Read from `android/local.properties` or the environment. None belong in git.

| Name | For |
| --- | --- |
| `CLERK_TEST_PUBLISHABLE_KEY` | Sign-in in debug and staging builds |
| `CLERK_LIVE_PUBLISHABLE_KEY` | Sign-in in the released app |
| `FIREBASE_PROJECT_ID`, `FIREBASE_APP_ID`, `FIREBASE_API_KEY`, `FIREBASE_SENDER_ID` | Instant push. Without them the app checks for alerts about every 15 minutes |
| `HISAAB_KEYSTORE`, `HISAAB_KEYSTORE_PASSWORD`, `HISAAB_KEY_ALIAS`, `HISAAB_KEY_PASSWORD` | Signing a release |
| `HISAAB_VERSION_CODE` | Must go up with every upload |
| `HISAAB_DEBUG_API_URL`, `HISAAB_API_URL` | Only to point somewhere else |

The server needs `FIREBASE_SERVICE_ACCOUNT`, `ANDROID_CERT_SHA256` and, to retire old
versions, `MIN_ANDROID_VERSION`. See `.env.example`.

## Builds

- `debug`: for development.
- `staging`: the release build, shrunk and optimised, against the local server. Measure speed on this one.
- `release`: `./gradlew bundleRelease` writes `app/build/outputs/bundle/release/app-release.aab`.

## Checks

- `./gradlew testDebugUnitTest lintDebug`
- To look at the design without an account or a server, with an emulator running:
  `./gradlew :app:connectedDebugAndroidTest`, then
  `adb exec-out run-as site.hisaab.app.debug tar c -C files look | tar x`.
  `LookTest` draws the main pieces with made-up data, light and dark, and saves a picture of each.
- After changing `lib/money.ts` or `lib/split.ts`, run `pnpm fixtures`. The app's tests then fail until its copy agrees.

## How it fits together

- `core/` money, splits, drafts, filters, links. No Android code.
- `data/` the API client, saved copies (`cached`), unsent entries (`outbox`) and background sync.
- `ui/` screens. Each draws the saved copy first, then refreshes.

New expenses, payments and comments go through the outbox with an id made on the phone,
so a retry can never add one twice. Edits and deletes need a connection, and an edit is
refused if someone else changed the expense first.
