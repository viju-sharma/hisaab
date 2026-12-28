# Android progress

Status: `[ ]` to do, `[~]` in progress, `[x]` done **and checked**.

## 1. Server
- [ ] `/api/v1` routes, error codes, bearer auth
- [ ] Safe retries (client ids) and edit conflicts
- [ ] Fix: editing a foreign-currency expense reset its rate to 1
- [ ] Fix: archived groups were still writable; no way to unarchive
- [ ] Fix: owners could never leave (no ownership transfer)
- [ ] Fix: re-signing up with a deleted account's email failed
- [ ] Faster home: one ledger read for all groups
- [ ] New: restore expense, people view, payment list, invite preview, nudge
- [ ] FCM push; push for edits, deletes and comments
- [ ] App Links file, privacy page, account deletion page

## 2. App foundation
- [ ] Project, theme, font, icons, splash
- [ ] API client, cache, outbox, sync
- [ ] Clerk sign-in, sign-out, account deletion
- [ ] Money and split logic checked against server fixtures

## 3. Screens
- [ ] Home, people, activity, notifications, account
- [ ] Group: expenses, balances, insights, settings
- [ ] Add/edit expense, expense detail, comments
- [ ] Settle up, payments, recurring
- [ ] Create, join, invite

## 4. Platform
- [ ] Notifications: channels, permission, taps open the right screen
- [ ] Deep links: https App Links and `hisaab://`
- [ ] Offline, slow, failed and expired-session states
- [ ] Accessibility: labels, touch sizes, large text

## 5. Release
- [ ] R8 release build, signing, backup rules, network security
- [ ] Startup measured
- [ ] Checked on an emulator, light and dark
- [ ] Store checklist

## Needs the owner
(filled in as found)
