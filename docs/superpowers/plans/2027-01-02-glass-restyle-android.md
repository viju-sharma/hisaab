# Glass Restyle (Android) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the Kotlin/Compose Android app to the approved neutral-glass look with the eight motion/tactile behaviours.

**Architecture:** `ui/theme/Theme.kt` owns colours, the four-size type scale and shapes. New primitives go in `ui/components/` (one file per concern). `ui/Root.kt` owns the bottom bar, shared-transition scope and stack recede. Screens in `ui/screens/` are then swept. Pure logic that can be unit-tested goes in `core/`.

**Tech Stack:** Kotlin, Jetpack Compose (BOM 2026.12.00), Material 3, Navigation 3, minSdk 26, JUnit tests in `android/app/src/test/kotlin/site/hisaab/app/`. Paths below are relative to `android/app/src/main/kotlin/site/hisaab/app/`.

**Spec:** `docs/superpowers/specs/2027-01-02-glass-restyle-design.md`. Visual reference: `.superpowers/brainstorm/46940-1798865922/content/motion-prototype-v3.html` (open it in a browser; it wins on visual detail).

## Global Constraints
- Exactly four font sizes: 40/48, 20/32, 14/24, 12/16 sp. Exempt: avatar/mark initials sized from the avatar.
- Spacing on 8 dp (4 allowed for icon gaps). Radii 8/16/24/32/pill. Touch targets at least 48 dp.
- Glow only in lit cards: home balance, group balance, settle-up amount.
- Glass only on floating things (bottom bar, sheets, dialogs, snackbars). Lists and cards are flat layers.
- Light and dark. Money colours AA on their surface.
- All animation respects the system animator scale (0 = instant).
- No change to data, API, sync, money logic, navigation routes or copy meaning.
- Keep content descriptions, 160% font-scale support and TalkBack semantics.
- Only touch files under `android/` and `docs/android/`. Do not commit.

## Review Focus
1. Amount changing digit count (₹9,300.00 to ₹0.00): no stale columns. Test in Task 2.
2. Hold released at 899 ms, finger sliding off, or app backgrounded mid-hold: cancels. Test in Task 2.
3. API 26-30 (no RenderEffect blur): glass falls back to opaque fills, text readable. Task 3.
4. Font scale 1.6 in the bottom bar and lit card: labels ellipsize, nothing overlaps. Task 6 check.
5. TalkBack on `HoldButton`: exposes a normal click action that opens a plain confirm. Task 3.

---

### Task 1: Theme
**Files:** Modify `ui/theme/Theme.kt`. Create test `ThemeTest.kt`.

**Produces:** `HisaabColors` (or extended existing scheme) exposing `page, layerTop, layerBottom, text, textDim, hairline, chip, shine, barGlass, sheetGlass, skeleton` with the spec's values; `MoneyColors.positive/negative/settled` updated (`#0e7a55/#c23f2a` light, `#4ade9f/#ff7a66` dark); `enum class Tone { Owed, Owe, Settled }` with `fun toneOf(minor: Long): Tone`; `data class Glow(val a: Color, val b: Color, val strength: Float)` and `fun glowFor(tone: Tone, dark: Boolean): Glow`; `Typography` where every Material slot maps to one of four `TextStyle`s exposed as `Type.display, Type.title, Type.body, Type.caption`; `Shapes` = 8/8/16/24/32; `val Settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)`.

- [ ] Test: collect `fontSize` of all 15 Material typography slots; assert the set equals `{40.sp, 20.sp, 14.sp, 12.sp}`. `toneOf(1)`, `toneOf(-1)`, `toneOf(0)`. Run `./gradlew :app:testDebugUnitTest --tests '*ThemeTest*'` from `android/`; expect FAIL, implement, PASS.

### Task 2: Pure logic
**Files:** Create `core/Roll.kt`, `core/Hold.kt`; tests `RollTest.kt`, `HoldTest.kt`.

**Produces:** `data class RollCell(val char: Char, val digit: Int?, val key: String)`; `fun splitForRoll(text: String): List<RollCell>` with keys assigned from the right per character class; `const val HOLD_MS = 900L`; `fun holdProgress(startedAt: Long, now: Long): Float`; `fun holdFires(startedAt: Long, releasedAt: Long): Boolean`.

- [ ] Tests: `splitForRoll("₹9,300.00")` digits `[null,9,null,3,0,0,null,0,0]`; last three keys equal those of `splitForRoll("₹0.00")`; `holdFires(0, 899) == false`, `holdFires(0, 900) == true`; `holdProgress(0, 450) == 0.5f`. FAIL, implement, PASS.

### Task 3: Primitives
**Files:** Create `ui/components/{Glass.kt, LitCard.kt, RollingMoney.kt, HoldButton.kt, Skeleton.kt, Tilt.kt}`. Modify `ui/components/Layout.kt`, `ui/components/Sheets.kt`, `ui/Ui.kt`, `gradle/libs.versions.toml` + `app/build.gradle.kts` only if Haze is added.

**Produces:**
- `Modifier.layer(shape)`: gradient fill, hairline border, top shine. `Panel`, `PanelList`, `ListRow` restyled onto it (24 dp radius, hairline dividers, 16 dp row padding).
- `Modifier.glass(shape, fill)`: translucent fill + shine; backdrop blur via Haze on API 31+ if the dependency resolves and builds, else opaque fallback (bar alpha .92, sheet .97).
- `@Composable fun LitCard(tone: Tone, modifier, content)`: 32 dp radius layer with two drifting radial glows clipped inside (10 s, reverse), static when animations are off.
- `@Composable fun RollingMoney(text: String, style: TextStyle, modifier)`: per-digit vertical roll, `semantics { contentDescription = text }`.
- `@Composable fun HoldButton(text: String, onConfirm: () -> Unit, modifier, danger: Boolean = false, enabled: Boolean = true)`: fill sweep over `HOLD_MS`; `Ui` haptics press/confirm/reject; accessibility click action opens a standard confirm dialog instead.
- `Modifier.skeleton(visible: Boolean)` and skeleton variants for Home/Group/Feed that reuse the real row composables with placeholder text, cross-fading to content.
- `Modifier.velocityTilt(state: LazyListState)`: `rotationY` up to 14° from scroll velocity, spring back.
- `Ui`: add `pressFeel()`; keep `tick()`, `confirmFeel()`, `rejectFeel()`.
- `PrimaryButton` pill 48 dp filled text colour; `SecondaryButton` chip style; `SectionTitle` caption uppercase dim; `TopBar` title style `Type.title`; `Sheet` uses glass and 32 dp top corners.

- [ ] Implement; `./gradlew :app:compileDebugKotlin` clean.

### Task 4: Root: bar, shared elements, recede
**Files:** Modify `ui/Root.kt`, `ui/components/Sheets.kt`.
- [ ] Bottom bar: floating glass bar (16 dp inset, 64 dp tall, 32 dp radius), equal cells, 20 dp icon + caption label, a pill (text colour) that animates its x offset between cells with `Settle` over 500 ms; `ui.tick()` on change. FAB 56 dp, 24 dp radius, above the bar at end.
- [ ] Wrap the nav display in `SharedTransitionLayout`; expose the scopes via composition locals; key `group-mark-{id}` / `group-name-{id}` on the Home/Groups row and the Group header, and `expense-{id}` title on expense row and detail.
- [ ] Stack recede: a root-level `sheetDepth` state; while any `Sheet` is open the nav host animates to scale .92, translationY 16 dp, corner 32 dp, dim .45.

### Task 5: Screens sweep
**Files:** every file in `ui/screens/`, `ui/components/{Identity.kt, Input.kt}`.
- [ ] Home: greeting caption + title; `LitCard(toneOf(net))` with eyebrow, `RollingMoney` display, two chips; groups list on layer rows.
- [ ] Group: header with shared mark/name; lit balance card; member balances in a `LazyRow` with `velocityTilt`; expenses list.
- [ ] Settle: lit amount card; "record payment" becomes `HoldButton`.
- [ ] `HoldButton` for delete expense, delete/leave group (GroupSettings), delete account (Account); existing dialogs keep their text.
- [ ] Haptics: `confirmFeel` after successful save/settle, `rejectFeel` on validation or server error, `tick` on switches, segmented picks, filter chips.
- [ ] Replace every `fontSize =`/custom `TextStyle` and off-grid `dp` with the four styles and the grid. Inputs 48 dp tall, 16 dp radius, chip fill.
- [ ] Sign-in, Permission, UpdateRequired: tokens only.

### Task 6: Verify and docs
- [ ] From `android/`: `./gradlew :app:testDebugUnitTest :app:assembleDebug` passes.
- [ ] If an emulator/device is available (`adb devices`), install and screenshot Home, Group, Settle, a sheet, in light and dark, and at font scale 1.6; look at each and fix visible faults. If none is available, say so plainly.
- [ ] Update the "Look" line in `docs/android/DESIGN.md` and add a dated "Restyle" section to `docs/android/PROGRESS.md` using its `[ ]/[~]/[x]` convention honestly (`[~]` for anything not seen on a device).
