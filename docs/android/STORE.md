# Putting Hisaab on Google Play

Work through this in order. Nothing here has been done yet.

## 1. Server first

- [ ] Merge and deploy the server changes. The app cannot work against the current live site: `/api/v1` is not there yet.
- [ ] No database change is needed.
- [ ] Open `https://www.hisaab.site/privacy` and `/delete-account`. Play asks for both.

## 2. Keys and accounts

- [ ] **Clerk, production:** turn on the Native API, and add the package `site.hisaab.app` with the release SHA-256.
- [ ] **Clerk live publishable key** in `CLERK_LIVE_PUBLISHABLE_KEY`.
- [ ] **Release keystore.** Back it up somewhere safe, then set the four `HISAAB_KEY…` values.
- [ ] **Links:** set `ANDROID_CERT_SHA256` on the server. Include Play's own signing certificate (Play Console, App signing), or links open in the browser.
- [ ] **Instant push (optional at launch):** a Firebase project, the four `FIREBASE_…` values in the app and `FIREBASE_SERVICE_ACCOUNT` on the server. Without it, alerts arrive about every 15 minutes at best.

## 3. Build

- [ ] Raise `HISAAB_VERSION_CODE`.
- [ ] `./gradlew testDebugUnitTest lintDebug bundleRelease`
- [ ] Upload to **internal testing** first.
- [ ] On a real phone: sign in, open a hisaab.site link, receive a push, add an expense in flight mode and reconnect.

## 4. Data safety form

What the app sends, as the code stands. Check it against the privacy page before submitting.

| Data | Why | Shared |
| --- | --- | --- |
| Name, email, photo | Account, shown to people in your groups | Clerk handles sign-in |
| Expenses, payments, comments | The app's purpose | With your groups |
| User ID | Account | Clerk |
| Firebase installation ID | Push, only if Firebase is set up | Google |

No ads, analytics, location or contacts. Sent over HTTPS. People can delete their account in the app and at `/delete-account`.

## 5. Listing

- [ ] Icon 512×512, feature graphic 1024×500, at least two phone screenshots.
- [ ] Short description (80 characters) and full description.
- [ ] Content rating, target audience, and a test login for Play's reviewers.
- [ ] Financial features declaration: Hisaab records who owes whom. It does not move money or lend.

## Good to add soon after

- Crash reports. There are none today, so problems only show up in Play's own vitals.
