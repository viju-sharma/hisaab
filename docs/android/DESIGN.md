# Hisaab for Android: design

**Goal.** A fast, release-ready native Android app with everything the web app
does, that keeps working on a bad connection, plus the features people expect
from Splitwise. iOS follows later in Swift against the same API.

**Decided by the owner.** Kotlin for Android only for now; Swift for iOS later;
use the Android CLI; deep links, proper icons and notifications are required;
existing users' data must not be corrupted.

## Approaches considered
| Approach | Trade-off |
| --- | --- |
| **Kotlin + Compose (chosen)** | Best speed and platform feel; iOS is a second app |
| Expo / React Native | One codebase and shared TS money code; not what the owner wants |
| Compose Multiplatform | Shared Kotlin; iOS feels less native |

## Data safety rules
1. **No schema change.** Everything fits the existing tables, so deploying this
   needs no production migration.
2. **Retries cannot duplicate.** The app mints the row id. Sending the same
   expense, payment or comment twice returns the first one.
3. **Edits cannot overwrite blindly.** An edit carries the `updatedAt` it was
   based on; if someone changed it since, the server answers `conflict`.
4. **The server decides the money.** The app's preview is checked against
   fixtures generated from `lib/split.ts`; the server recomputes regardless.
5. **Development uses a throwaway local Postgres**, never `.env`'s database.

## Server
- `/api/v1/*`: a thin JSON layer over the existing queries and actions, using
  Clerk session tokens as bearer tokens. Same authorisation path as the web.
- Errors: `{ error: { code, message, fieldErrors? } }`. Codes tell the app
  whether to retry (`internal`), sign in, or stop and show the message.
- Push: FCM tokens live in `PushSubscription` as `fcm:<token>` endpoints.

## App
- Single activity, Compose, Navigation 3, one Gradle module.
- **Cache first.** Screens read Room and refresh behind it, so they open
  instantly and work offline.
- **Outbox.** New expenses, payments and comments are saved locally and sent by
  WorkManager when there is a connection. Edits and deletes need a connection,
  because replaying them later could undo someone else's change.
- Look: the web app's ink-on-bone palette, Archivo, hairlines, light and dark.

## Not included, and why
- Receipt photos (needs file storage and a privacy decision).
- UPI "pay now" (needs people's UPI ids, which are not collected).
- iOS.
