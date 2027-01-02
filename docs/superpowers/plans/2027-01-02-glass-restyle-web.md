# Glass Restyle (Web) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the Next.js web app to the approved neutral-glass look with the eight motion/tactile behaviours.

**Architecture:** Tokens live in `app/globals.css`; pure logic (haptic patterns, digit splitting, balance tone) lives in `lib/` with vitest tests; client primitives live in `components/motion/`; screens are then swept to use tokens and primitives. A grep-based test enforces the four-size rule.

**Tech Stack:** Next.js 16.2.6 (read `node_modules/next/dist/docs/` before using Next APIs), React 19.2, Tailwind 4, `motion` 13, `vaul`, vitest (node env, `lib/**/*.test.ts`).

**Spec:** `docs/superpowers/specs/2027-01-02-glass-restyle-design.md`. Visual reference: `.superpowers/brainstorm/46940-1798865922/content/motion-prototype-v3.html` (wins on visual detail).

## Global Constraints
- Exactly four font sizes: 40/48, 20/32, 14/24, 12/16. Exempt: `app/opengraph-image.tsx`, `app/twitter-image.tsx`, `app/icons/`, Clerk components, avatar/mark initials.
- Spacing on 8 (4 allowed for icon gaps). Radii 8/16/24/32/pill.
- Glow only in lit cards: home balance, group header balance, settle-up amount, landing hero card.
- Glass only on floating things. Lists and cards are flat layers.
- Both light and dark. Money colours AA on their surface.
- Every animation collapses under `prefers-reduced-motion`.
- No change to data, routes, server code, or copy meaning.
- Do not commit; the owner commits.
- After code changes run: `python3 -c "from graphify.watch import _rebuild_code; from pathlib import Path; _rebuild_code(Path('.'))"` (skip if `graphify` is not importable).

## Review Focus
1. Amount with a different digit count after an update (₹9,300.00 to ₹0.00): roll must not leave stale columns. Test in Task 2.
2. Foreign currency / negative / compact amounts through `RollingMoney`: non-digit characters (minus, currency code, "k") stay static and in order. Test in Task 2.
3. Hold released at 899 ms, pointer leaving the button, or the tab losing focus mid-hold: must cancel, never fire. Test the pure timing reducer in Task 2.
4. Browser without `navigator.vibrate` (iPhone Safari) or without view transitions: no throw, plain behaviour. Test in Task 2 (haptics) and guard in Task 7.
5. Long group names and 160% text zoom inside glass bar and lit card: truncate, never overlap. Check by screenshot in Task 10.

---

### Task 1: Tokens and the four-size guard
**Files:** Modify `app/globals.css`. Create `lib/design-rules.test.ts`.

**Produces:** CSS variables and Tailwind theme keys used by every later task:
`--background --foreground --card --muted-foreground --border --positive --negative --settled` (existing names, new values from the spec table), plus new `--layer` (gradient in dark), `--chip`, `--shine`, `--glass-bar`, `--glass-sheet`, `--skeleton`, `--glow-a`, `--glow-b`, `--glow-strength`. Utilities: `.layer`, `.glass`, `.glass-sheet`, `.chip`, `.lit` (with `data-tone="owed|owe|settled"`), `.eyebrow`, `.sk` (skeleton bar, active under an ancestor `[data-loading]`). `@theme`: `--text-xs: 12px/16px`, `--text-sm: 14px/24px`, `--text-xl: 20px/32px`, `--text-4xl: 40px/48px`; `--radius: 1rem` with `md`=8, `lg`=16, `2xl`=24, `3xl`=32.

- [ ] Write `lib/design-rules.test.ts`: walk `app/` and `components/` `.tsx` files (excluding the exempt paths and `components/ui/sidebar.tsx`-style vendor internals only if untouched), fail on any `text-(base|lg|2xl|3xl|5xl|6xl|7xl|8xl|9xl)` or `text-\[[0-9.]+(px|rem|em)\]` class, on `label-mono`, and on `font-mono` outside code blocks. Second test: `globals.css` contains the four `--text-*` values above.
- [ ] Run `pnpm test lib/design-rules.test.ts`; expect FAIL listing offenders.
- [ ] Rewrite the `:root` / `.dark` blocks and `@theme` per the spec tables; delete paper grain and `.label-mono`; add the utilities. Keep `--viz-*`, `--destructive`, sidebar variable names (new values), reduced-motion block, scrollbar block.
- [ ] Test stays red until Task 6/9 finish the sweep; the `globals.css` test passes now.

### Task 2: Pure logic
**Files:** Create `lib/haptics.ts`, `lib/roll.ts`, `lib/tone.ts`, `lib/hold.ts` and a `.test.ts` beside each.

**Produces:**
- `type Haptic = "tick" | "press" | "confirm" | "reject"`; `HAPTIC_PATTERNS: Record<Haptic, number | number[]>` = tick 8, press 6, confirm [12,40,24], reject [30,40,30]; `haptic(kind: Haptic): void` (no-op without `navigator.vibrate`, never throws).
- `splitForRoll(text: string): { char: string; digit: number | null; key: string }[]`: keys are assigned **from the right** per character class so a shorter number reuses the right-hand columns.
- `toneOf(minor: number): "owed" | "owe" | "settled"`.
- `HOLD_MS = 900`; `holdProgress(startedAt: number, now: number): number` clamped 0..1; `holdOutcome(startedAt: number, releasedAt: number): "fire" | "cancel"`.

- [ ] Tests (exact assertions): `splitForRoll("₹9,300.00")` digits are `[null,9,null,3,0,0,null,0,0]`; keys of the last three entries equal those of `splitForRoll("₹0.00")`'s last three; `splitForRoll("-US$1.2k")` keeps `-`, `U`, `S`, `$`, `.`, `k` as `digit: null` in order; `toneOf(1)`/`toneOf(-1)`/`toneOf(0)`; `holdOutcome(0, 899) === "cancel"`, `holdOutcome(0, 900) === "fire"`; `haptic("tick")` with `globalThis.navigator` undefined does not throw, and with a stub `vibrate` is called with `8`.
- [ ] Run, expect FAIL; implement; run, expect PASS.

### Task 3: Motion primitives
**Files:** Create in `components/motion/`: `rolling-money.tsx`, `hold-button.tsx`, `lit-card.tsx`, `tilt-row.tsx`, `glide.tsx`. Modify `components/ui/skeleton.tsx`, `components/hisaab/money.tsx`.

**Consumes:** Task 1 utilities, Task 2 functions, `formatMoney` from `lib/money`.
**Produces:**
- `<RollingMoney minor currency? signed? compact? className? />`: same props as `Money`; renders `aria-label` with the plain string and `aria-hidden` digit columns.
- `<HoldButton onConfirm={() => void} disabled? variant?: "default" | "destructive" className?>children</HoldButton>`: pointer and keyboard (Space/Enter held) hold of `HOLD_MS`; fill sweep; fires `haptic("press")` on start, `"confirm"` on fire, `"reject"` on cancel; cancels on pointerleave/blur/visibilitychange.
- `<LitCard tone: "owed"|"owe"|"settled" className?>`: `.lit` wrapper.
- `<TiltRow className?>`: horizontal scroller whose direct children get `--tilt` (max 14deg) from scroll velocity.
- `<Glide id: string className? />`: `motion.span` with `layoutId={id}` for pill glide.
- `Skeleton` restyled to `--skeleton`, radius 8, opacity pulse.

- [ ] Implement each; `pnpm typecheck` clean.

### Task 4: Shell
**Files:** Modify `components/shell/app-shell.tsx`, `components/shell/nav.ts` if needed.
- [ ] Mobile bottom bar: floating glass bar (inset 16, height 64, radius 32), equal cells, icon 20 + caption label, `<Glide id="tab-pill">` behind the active cell (text-colour fill, page-colour content), add-expense button becomes a 56 square radius-24 FAB above the bar at right. `haptic("tick")` on tab press.
- [ ] Desktop sidebar: glass panel, nav items radius 16 with `<Glide id="side-pill">` behind the active item; group marks 24.
- [ ] Mobile header: glass. Main: padding on grid; bottom padding clears bar + FAB.
- [ ] Keep `aria-current`, unread badge, safe-area handling.

### Task 5: UI kit
**Files:** Modify `components/ui/{button,card,dialog,alert-dialog,sheet,drawer,popover,dropdown-menu,select,sonner,tabs,toggle-group,input,textarea,badge,empty,switch,checkbox,tooltip}.tsx` as needed.
- [ ] Buttons pill, heights 32/40/48, default = filled text colour, secondary/outline = chip. Inputs height 48, radius 16, chip fill.
- [ ] Card = `.layer` radius 24. Dialog/sheet/drawer/popover/menu/toast = `.glass-sheet`.
- [ ] Drawer: enable vaul `shouldScaleBackground` and add `data-vaul-drawer-wrapper` on the app root wrapper so the page recedes (scale .92, radius 32) on mobile.
- [ ] Tabs and toggle-group: active indicator via `<Glide>`.
- [ ] Replace off-scale text sizes in these files.

### Task 6: App screens and per-route skeleton handoff
**Files:** Modify every file in `components/hisaab/` and `app/(app)/**/page.tsx`, `layout.tsx`; replace each `app/(app)/**/loading.tsx`; delete `components/hisaab/page-skeleton.tsx` once unused.
- [ ] Dashboard: greeting + title; `<LitCard tone={toneOf(net)}>` with eyebrow state, `<RollingMoney>` display size, two glass chips; other-currency pills as chips; groups as one `.layer` list with hairline dividers, mark 40 radius 16, row title body-600, meta caption dim, amount right with caption under.
- [ ] Group header: lit card with the member's balance in that group; member balances in a `<TiltRow>` of layer cards; expense browser rows as layer list.
- [ ] Settle up: lit amount card.
- [ ] Each `loading.tsx` renders the same layout shell as its page with `data-loading` and `.sk` bars sized like the real text (same classes, placeholder strings), so geometry matches. Page content fades in with the existing row stagger.
- [ ] Section headings use `.eyebrow`. Replace every off-scale text size and off-grid spacing step touched.
- [ ] `pnpm test lib/design-rules.test.ts` now only lists public pages (Task 9).

### Task 7: Shared element transition
**Files:** `next.config.ts`, `components/hisaab/group-mark.tsx`, group list rows, `group-header.tsx`, expense rows/detail.
- [ ] Read `node_modules/next/dist/docs/` for view transitions (`viewTransition` experimental flag / React `<ViewTransition>`). If supported in 16.2.6: enable it and give the group mark and name `view-transition-name: group-mark-{id}` / `group-name-{id}` on both the row and the header (same for expense rows if a detail route exists). Duration 500 ms, curve from spec; disabled under reduced motion.
- [ ] If not supported, leave the existing route fade and record that in the final report. Do not hand-roll a router.

### Task 8: Hold to confirm and haptics wiring
**Files:** `components/hisaab/{settle-up,delete-expense-button,group-danger-zone}.tsx`, `app/delete-account/page.tsx` or its form component, `expense-form.tsx`, `group-form.tsx`, `simplify-debts-switch.tsx`, `theme-switcher.tsx`.
- [ ] In each existing confirm dialog for: record payment, delete expense, delete group, leave group, delete account, replace the confirm button with `<HoldButton>` (destructive variant where it was destructive). Dialog copy stays.
- [ ] `haptic("confirm")` after successful save actions; `haptic("reject")` on validation/server error; `haptic("tick")` on switches and segmented picks.

### Task 9: Public pages
**Files:** `app/page.tsx`, `app/{sign-in,sign-up,privacy,delete-account,offline,join}/**`, `app/{error,not-found,global-error}.tsx`, `components/brand/*`.
- [ ] Apply tokens, four sizes (landing hero headline = display 40), grid, layers; landing hero product card may be `<LitCard>`. No new motion.
- [ ] `pnpm test` fully green including `design-rules`.

### Task 10: Verify
- [ ] `pnpm typecheck && pnpm lint && pnpm test` all pass.
- [ ] `pnpm dev`, open landing, dashboard, a group, settle-up, a dialog, in light and dark at 390 px and 1280 px; screenshot and look at each; fix what is visibly wrong (overlap, unreadable text, off-colour). If the app cannot be reached signed-in locally, say so and report what was and was not seen.
- [ ] Update comments that describe the old look.
