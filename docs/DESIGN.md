# Sakura UI — the app's design system

How the SakuraTV app looks and moves, and why. The rules come from looking at how large
apps design clean, calm interfaces (sources at the end). Code tokens live in
`app/src/main/java/tv/sakura/app/ui/theme/`.

## Principles (what the big apps do)

| Learned from | Rule for us |
|---|---|
| Apple TV, Disney+ (2025 redesign) | Artwork carries the design. Pure-black canvas, few large hero billboards, little chrome. |
| Netflix, Disney+ | Home is themed horizontal rows. A detail page has one primary **Play** and labeled icon actions. |
| Spotify (Encore) | Near-black base with stepped surfaces instead of borders. One accent colour. 4 dp grid. One compact type scale. |
| Crunchyroll (Figma story) | Messy apps come from inconsistent navigation, buttons and type. One button system, one type scale. |
| Apple, *Designing Fluid Interfaces* + HIG Motion | Motion starts from where things are, keeps the finger's velocity, can be interrupted, uses springs, has a purpose, respects reduce-motion. |
| Material motion, M3 Expressive | Container transform (card → page), shared axis (forward/back), fade through (tabs). Spatial springs separate from effects. |
| Emil Kowalski | Strong ease-out, never ease-in. Press feedback in 100–160 ms. Don't animate what people see hundreds of times a day. |
| Android Compose performance docs | Defer state reads into layout/draw lambdas, keep models stable, measure only R8 release builds with a Baseline Profile. |

## Colour (`Color.kt`)
- Canvas `#0A0A0B`. Surfaces step up: `#121214` → `#18181B` → `#202024` → `#2A2A2F`.
- Hierarchy comes from tone, not lines. Hairlines (`#FFFFFF0F` / `#FFFFFF1A`) only where tone can't do it.
- Text: `#F5F5F7` primary, `#A1A1AA` secondary, `#71717A` muted.
- Red `#E50914` is reserved for the primary action, the active state and progress. Gold for scores only.

## Type (`Type.kt`)
- **Sakura Display**: our own drawn face (`tools/font/build_display_font.py`), for the wordmark, titles and section headers. SemiBold and Bold.
- **Geist** (SIL OFL) for everything people read in sentences.
- Scale: display 34/40 · headline 26/32 · title 20/26 · body 15/22 · label 13/18 · caption 11/14.
- Numbers that line up (scores, episodes, timers) use tabular figures (`SakuraType.Tabular`).

## Space and shape (`Tokens.kt`)
- 4 dp grid: 4, 8, 12, 16, 20, 24, 32, 40, 56. Screen side margin 20 dp.
- Radii: chips 8, buttons 12, cards 16, sheets 28. No drop shadows: elevation is tonal.

## Motion (`Motion.kt`) — calm and cinematic
| Token | Spec | Used for |
|---|---|---|
| `spatialCalm` | spring, damping 1.0, stiffness 200 (~0.5 s, no bounce) | page changes, shared elements, hero |
| `spatialGentle` | spring, damping 0.9, stiffness 320 | sheets, expand/collapse, tab indicator |
| `effects` | 250 ms, ease-out `(0.23, 1, 0.32, 1)` | fades, colour |
| `effectsSlow` | 450–600 ms, same curve | artwork and hero crossfades |
| `feedback` | spring, stiffness 1400 (< 150 ms) | press scale 0.97, toggles |

- Navigation: forward/back = shared axis X (30 dp + fade); bottom tabs = fade through; poster card → detail = container transform with predictive back.
- Hero: slow Ken Burns (1.0 → 1.06 over 8 s), 900 ms crossfade, a new title every 7 s, swiping always interrupts.
- Lists animate in once, on first load only, at most 6 items. Recycled items never animate.
- Reduce motion (system animator scale 0): crossfades only, no drift or autoplay.

## Performance rules
- Read fast-changing state (scroll, animation) only inside `graphicsLayer {}`, `drawBehind {}` or `offset {}` lambdas.
- No `Modifier.blur` on images: blurred backdrops are a tiny image drawn scaled up.
- Stable keys and `contentType` on every lazy list; `@Immutable` UI models.
- Check smoothness only on the R8 release build with the Baseline Profile (`:baselineprofile`).

## Sources
- Material motion system — https://material.io/design/motion/the-motion-system.html
- Material motion for Android — https://developer.android.com/codelabs/material-motion-android
- Compose `MotionScheme` — https://developer.android.com/reference/kotlin/androidx/compose/material3/MotionScheme
- Androidify: delightful UI with Compose — https://android-developers.googleblog.com/2025/05/androidify-building-delightful-ui-with-compose.html
- WWDC18 *Designing Fluid Interfaces* — https://developer.apple.com/videos/play/wwdc2018/803/
- Apple HIG, Motion — https://developer.apple.com/design/human-interface-guidelines/motion
- Disney+ redesign — https://9to5mac.com/2025/10/02/disney-reveals-app-redesign-coming-soon-to-ios-and-tvos/
- Apple TV design notes — https://www.webdesignhot.com/design.md/apple-tv/
- Spotify Encore, three years on — https://cur.at/q8afwkA?m=web
- Spotify design guide — https://blakecrosley.com/guides/design/spotify
- Crunchyroll × Figma — https://www.figma.com/customers/how-crunchyroll-streamlined-workflow/
- Airbnb Lottie — https://airbnb.design/introducing-lottie
- Emil Kowalski, great animations — https://emilkowal.ski/ui/great-animations
- Compose performance best practices — https://developer.android.com/develop/ui/compose/performance/bestpractices
- Shared elements with Navigation — https://developer.android.com/develop/ui/compose/animation/shared-elements/navigation
- Predictive back setup — https://developer.android.com/develop/ui/compose/system/predictive-back-setup
- Adaptive refresh rate — https://developer.android.com/develop/ui/views/animations/adaptive-refresh-rate
