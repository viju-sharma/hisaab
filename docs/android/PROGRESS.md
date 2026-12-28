# Android progress

Status: `[ ]` to do, `[~]` built but not fully checked, `[x]` done **and checked**.

Last checked 28 December 2026, on an Android 17 emulator against a local copy of the
server and a throwaway database. No real phone and no live data were used.

## 1. Server
- [x] `/api/v1` routes, error codes, bearer auth
- [x] Safe retries (client ids) and edit conflicts
- [x] Fix: editing a foreign-currency expense reset its rate to 1
- [x] Fix: archived groups were still writable; no way to unarchive
- [x] Fix: owners could never leave (no ownership transfer)
- [x] Fix: re-signing up with a deleted account's email failed
- [x] Faster home: one ledger read for all groups
- [x] New: restore expense, people view, payment list, invite preview, nudge
- [x] Fix: simplify debts could swap debts around, or add one, without saving a payment
- [x] Fix: a repeating expense starting today skipped its first time
- [~] FCM push. Written, never sent through a real Firebase project
- [~] App Links file. Served, but Android has not verified it: that needs the live site and a release key
- [x] Privacy page, account deletion page

## 2. App foundation
- [x] Project, theme, font, icons, splash
- [x] API client, cache, outbox, sync
- [x] Email sign-in, sign-out, account deletion
- [ ] Google sign-in
- [x] Money and split logic checked against server fixtures

## 3. Screens
- [x] Home, people, activity, notifications, account
- [x] Group: expenses, balances, insights, settings
- [x] Search and filters: mine, when, paid by, category
- [x] Add/edit expense, expense detail, comments
- [x] Settle up, payments, recurring
- [x] Create, join, invite

## 4. Platform
- [x] Notifications without Firebase: arrive with the app closed, about every 15 minutes, and open the right screen
- [x] Links open the right screen: app closed, open, signed out, and just updated
- [x] Offline, slow, failed and expired-session states
- [x] Labels, touch sizes and 160% text
- [ ] A full pass by ear with TalkBack

## 5. Release
- [x] Shrunk build (R8), backup rules, network security: checked on `staging`
- [ ] Signed `release` build. Needs the keystore
- [x] Cold start 133 to 201 ms on the emulator
- [x] Light and dark
- [ ] A real phone, ideally an older one
- [x] Store checklist written: [STORE.md](STORE.md)

## Web, done alongside
- [x] Insights tab, search, named periods
- [x] Fix: in production builds, changing a filter often never showed its result
- [x] Long names and large amounts at 320 and 375 px

## Needs the owner
See [STORE.md](STORE.md): deploying the server, Clerk production settings, Firebase,
the keystore, a Play account, and a read of the privacy page.
