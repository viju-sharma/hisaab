# Hisaab restyle: neutral glass, lit balance cards, tactile motion

Date: 2 January 2027. Covers the web app (`app/`, `components/`) and the Android app (`android/`).

## Intent
The owner wants Hisaab to feel premium and tactile on both web and Android. This **replaces** the
"ink on bone" newspaper look (flat warm paper, hairlines, near-square corners, mono labels, paper
grain). The owner reviewed mockups and a clickable prototype and approved them:
`.superpowers/brainstorm/46940-1798865922/content/motion-prototype-v3.html` (look + motion) and
`direction-v5-both.html` (light and dark side by side). **Those two files are the visual reference.
When this document and the prototype disagree on a visual detail, the prototype wins.**

## What the owner decided
- Full restyle, not glass layered on the old palette.
- **Not colourful.** Two earlier rounds were rejected for colour washing across the layout. The
  base is neutral black, white and grey.
- Ambient light lives **inside some cards only**, never on the page background.
- Both light and dark modes ship, on both platforms.
- All thirteen requested items are in scope (list under Goals).

## Goals
1. Visual hierarchy from four text sizes plus weight and brightness.
2. 8-point grid for spacing, sizes and radii.
3. Exactly four font sizes.
4. Ambient light in balance cards.
5. Layered glass on things that float.
6. Skeleton handoff. 7. Pill glide. 8. Shared element transition. 9. Velocity tilt.
10. Haptics. 11. Number roll. 12. Stack recede. 13. Hold to confirm.

## Non-goals
- No change to data, API, money logic, routes, copy meaning or features.
- No iOS app.
- No new screens.

## Anti-goals (these make it a failure even if it "works")
- Colour on the page background, or glow on lists, rows, forms or nav.
- Any fifth font size, or off-grid spacing introduced by this work.
- Money colours losing contrast (must stay WCAG AA against their surface in both modes).
- Motion that ignores reduced-motion settings, or blocks input while it plays.
- Breaking existing tests, accessibility labels, touch targets or the 160% text-scale support.

## Tokens (same values on both platforms)

### Colour
| Token | Light | Dark |
| --- | --- | --- |
| page | `#f4f4f2` | `#070709` (web: radial lift `#121216` at top centre fading to `#070709` at 70%) |
| layer (cards, lists) | `#ffffff` | vertical gradient `#1d1d22` to `#131316`; solid fallback `#18181c` |
| text | `#111113` | `#ffffff` |
| text dim | `#6c6c74` | `#a3a3ad` |
| hairline | `rgba(17,17,19,.09)` | `rgba(255,255,255,.10)` |
| chip (glass inside a lit card, form fields) | `rgba(255,255,255,.60)` | `rgba(255,255,255,.08)` |
| top shine (inset 1px highlight) | `rgba(255,255,255,.90)` | `rgba(255,255,255,.20)` |
| bar glass | `rgba(255,255,255,.72)` | `rgba(38,38,46,.55)` |
| sheet glass | `rgba(255,255,255,.92)` | `rgba(30,30,36,.78)` |
| positive (owed to you) | `#0e7a55` | `#4ade9f` |
| negative (you owe) | `#c23f2a` | `#ff7a66` |
| settled | text dim | text dim |
| primary button | text colour fill, page colour label | same rule |
| skeleton | `rgba(17,17,19,.08)` | `rgba(255,255,255,.10)` |

Marigold `brand` is retired from UI chrome. It stays only in the logo and app icon. Destructive
red stays as is (web `--destructive`, Android `error`). Chart category colours (`--viz-*`) stay.

### Glow (lit cards only)
Two soft radial blobs inside the card, clipped by its corners: a main one top-right, a fainter
one bottom-left, drifting slowly (10 s, alternate). Strength 0.30 in light, 0.62 in dark.

| State | Main | Secondary |
| --- | --- | --- |
| owed (net > 0) | light `95 215 164`, dark `40 214 150` | light `70 150 255`, dark `56 132 255` |
| owe (net < 0) | light `255 120 96`, dark `255 98 76` | light `255 176 46`, dark `255 168 40` |
| settled (0) | `150 150 160` | `150 150 160` |

Lit cards are exactly: the home overall-balance card, the group header balance card, the settle-up
amount card. On the marketing landing page, the hero product card may be lit. Nothing else.

### Type: four sizes
| Name | Size / line | Weight | Use |
| --- | --- | --- | --- |
| display | 40 / 48 | 700, tracking -0.035em, tabular | the one big number or page hero per screen |
| title | 20 / 32 | 600, tracking -0.01em | screen titles, card titles, sheet titles |
| body | 14 / 24 | 400; 600 for emphasis and row titles | everything readable |
| caption | 12 / 16 | 400/500; uppercase + 0.08em tracking when used as a section label | labels, meta, tab labels |

Web: Tailwind `text-4xl`/`text-xl`/`text-sm`/`text-xs` are remapped in `@theme` to exactly these
four and every other `text-*` size (including arbitrary `text-[…]`) is replaced by the nearest of
the four. Enforce with a test that greps for disallowed size classes. Exempt: generated OG/icon
images (`opengraph-image.tsx`, `twitter-image.tsx`, `icons/`), Clerk's own components, and
avatar/mark initials whose size derives from the avatar size.
Android: the Material `Typography` is rebuilt so every slot maps to one of the four; same
exemption for avatar initials. Font stays Archivo. The mono label face is retired.

### Grid and shape
- Spacing, padding, gaps and fixed sizes: multiples of 8, with 4 allowed only for icon-to-label
  gaps and hairline offsets. Web: prefer Tailwind steps 1, 2, 4, 6, 8, 10, 12, 14, 16 (4 px and
  8 px multiples); replace `.5` steps and `2.5`, `3`, `5`, `7` style steps.
- Radii: 8 (small controls), 16 (chips, fields, marks), 24 (cards, lists, FAB), 32 (lit cards,
  bottom bar), pill for buttons. Web `--radius` becomes `1rem` with the scale adjusted so
  `rounded-md`=8, `rounded-lg`=16, `rounded-2xl`=24, `rounded-3xl`=32.
- Touch targets stay at least 48.

### Surfaces: three levels
1. **Page.** Flat neutral.
2. **Layer.** Cards and lists: layer fill, 1px hairline, 1px inset top shine. No blur, no glow.
3. **Glass.** Only things that float over content: mobile bottom bar, desktop sidebar, sticky
   mobile header, sheets, dialogs, drawers, popovers/menus, toasts, and chips inside a lit card.
   Translucent fill + backdrop blur 24px saturate 150% + top shine + soft shadow.
   Android: backdrop blur needs API 31+. Use the Haze library if it builds cleanly against the
   project's Compose BOM; otherwise, and always below API 31, fall back to a more opaque fill
   (bar `.92`, sheet `.97`). Never ship glass that leaves text unreadable.

The paper-grain overlay and `.label-mono` are removed.

## Motion
Shared curve: `cubic-bezier(.16,1,.3,1)`; standard duration 450-550 ms for travel, 200-300 ms for
fades. All of it collapses to an instant state change under reduced motion (web media query and
`useReducedMotion`; Android "remove animations" / animator scale 0).

| Item | Behaviour | Web | Android |
| --- | --- | --- | --- |
| Skeleton handoff | Each route's loading state has the **same geometry** as its loaded state: bars sit where text will be, then cross-fade to it, staggered ~45 ms. Replaces the generic `PageSkeleton`. | per-route `loading.tsx` built from the same layout components in a `loading` mode | only where a screen has no cached data yet (cache-first means this is rare): skeleton variants of Home, Group, Feed |
| Pill glide | Active-tab pill slides between tabs. | mobile bottom bar and desktop sidebar via `motion` `layoutId`; also tab strips/segmented controls (`components/ui/tabs.tsx`, toggle-group) | bottom bar and segmented controls, animated offset |
| Shared element | Group row's mark and name travel into the group header; expense row into expense detail. | React `ViewTransition`/CSS view transitions if Next 16.2 supports it per `node_modules/next/dist/docs`; else `motion` `layoutId` is not possible across routes, so fall back to a plain cross-fade | `SharedTransitionLayout` with Navigation 3 |
| Velocity tilt | Horizontally scrolled cards lean with scroll velocity, max 14°, settling to flat. Applies only to horizontal card rows (member balances, people, category chips if carded). If a platform has no such row, add it to group balances as in the prototype. | scroll listener + CSS vars | `graphicsLayer` rotationY from scroll velocity |
| Haptics | tick: tab change, toggle, picker step. press: hold start. confirm: save, settle, hold complete. reject: validation error, cancelled hold. | `navigator.vibrate` behind a `lib/haptics.ts` helper; silently no-op where unsupported (iPhone Safari, desktop) | existing `Ui.tick/confirmFeel/rejectFeel`, extended and called at these points |
| Number roll | Digits roll to their value on first show and on change; non-digits static; tabular. Used for display-size amounts and balance figures in lit cards, not for every list row. Screen readers get the plain value. | `RollingMoney` wrapping `formatMoney` | `AnimatedContent` per digit |
| Stack recede | When a sheet/drawer opens, the screen behind scales to 0.92, moves down 16, rounds to 32 and dims. | `vaul` drawer `shouldScaleBackground` (already a dependency) plus wrapper; mobile widths only; dialogs on desktop just dim | scale the nav host behind `ModalBottomSheet` |
| Hold to confirm | Press and hold ~900 ms with a fill sweeping left to right; release early cancels. Keyboard: Enter/Space held, or a normal confirm dialog as the accessible path. Used for: settle up (record payment), delete expense, delete/leave group, delete account. Replaces the second "are you sure" tap where a dialog exists today; the dialog stays as the explanation, its confirm button becomes the hold. | `HoldButton` | `HoldButton` composable |

## Hierarchy rules
- One display-size element per screen at most.
- Section labels are caption, uppercase, dim. Row titles are body 600. Meta is caption dim.
- Primary action per screen is the only filled (text-colour) button; others are chip-style.
- Money is the only saturated colour outside lit cards and charts.

## Constraints
- Next.js 16.2.6 has breaking changes: read `node_modules/next/dist/docs/` before using any Next
  API (`AGENTS.md`).
- Web checks: `pnpm typecheck`, `pnpm lint`, `pnpm test`. Android: `./gradlew` unit tests and a
  debug build from `android/`.
- `docs/android/DESIGN.md` "Look" line and any code comments praising the old look must be updated
  so they do not contradict the code.
- Commit only when the owner asks.

## Approaches considered
| Approach | Trade-off |
| --- | --- |
| **Tokens and primitives first, then sweep screens (chosen)** | One place defines the look; screens change mostly by swapping classes/components. Slower to first visible result, but consistent and testable. |
| Screen by screen, restyling inline | Fast first screen; drifts, and the four-size and grid rules cannot be enforced. |
| New parallel component set behind a flag | Safe rollout; doubles the UI code for a one-person project with no users to stage. |

## My calls (not the owner's; correct any)
- Marigold leaves the UI and stays only in the logo and icon.
- Mono label face retired; section labels use caption uppercase.
- Glass also applies to the desktop sidebar, dialogs, menus and toasts.
- Landing, sign-in, privacy, offline and error pages get the new tokens and type scale but no new
  motion beyond what they have.
- Hold to confirm is limited to the four destructive/irreversible actions listed.
- Number roll is limited to headline amounts.
- Android blur via Haze only if it builds cleanly; otherwise opaque fallback.

## Left to the builder
Exact class names, component file layout, how per-route skeletons share markup with loaded views,
spring constants on Android, and the order of the screen sweep.
