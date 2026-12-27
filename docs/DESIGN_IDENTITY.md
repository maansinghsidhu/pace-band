# PaceBand — Design Identity Specification

## 1. Visual Archetype: Swiss Utility
PaceBand is engineered like a physical Swiss marathon split-card and endurance telemetry instrument: crisp hairline rules (`1.dp`), high-legibility tabular numerals, zero decorative blur or card clutter, and instant daylight/night readability on the track or trailhead.

## 2. Verified Brand Color System (`>= 4.5:1` WCAG AA Contrast)
- **Light Surface (`#F7F5F0`)** — warm Tyvek paper canvas for glare-free outdoor daylight planning
  - `primary`: `#B84400` (`onPrimary = #FFFFFF`, contrast `5.32:1`)
  - `primaryContainer`: `#FFE2D1` (`onPrimaryContainer = #3B1300`)
  - `secondary`: `#1B4965` (`onSecondary = #FFFFFF`, contrast `9.81:1`)
  - `secondaryContainer`: `#D6E7F2` (`onSecondaryContainer = #0C2536`)
  - `tertiary`: `#14532D` (`onTertiary = #FFFFFF`, contrast `9.12:1`)
  - `tertiaryContainer`: `#D3F0DC` (`onTertiaryContainer = #082B16`)
  - `surface`: `#F7F5F0`, `surfaceContainerLow`: `#F1EFE9`, `surfaceContainer`: `#EAE7DF`, `surfaceContainerHigh`: `#E2DFD6`
  - `onSurface`: `#11161C` (`16.2:1`), `onSurfaceVariant`: `#444E59` (`7.5:1`)
  - `brandRibbonOrange`: `#E85D04` (used for graphic strokes and with `#0E1217` dark ink `5.18:1`)
- **Dark Surface (`#0E1217`)** — low-glare pre-dawn race-morning instrument surface
  - `primary`: `#FF8133` (`onPrimary = #0E1217`, contrast `7.25:1`)
  - `primaryContainer`: `#5C2200` (`onPrimaryContainer = #FFE2D1`)
  - `secondary`: `#7FB3D5` (`onSecondary = #0E1217`, contrast `8.41:1`)
  - `secondaryContainer`: `#133449` (`onSecondaryContainer = #D6E7F2`)
  - `tertiary`: `#52B788` (`onTertiary = #0E1217`, contrast `8.13:1`)
  - `tertiaryContainer`: `#123C27` (`onTertiaryContainer = #D3F0DC`)
  - `surface`: `#0E1217`, `surfaceContainerLow`: `#151B22`, `surfaceContainer`: `#1C232C`, `surfaceContainerHigh`: `#242D38`
  - `onSurface`: `#F1F3F5` (`16.4:1`), `onSurfaceVariant`: `#A8B2BD` (`8.5:1`)
- **Dynamic Color (Material You)**: Optional user toggle in Settings (OFF by default so PaceBand's Swiss Utility identity stays unmistakable).

## 3. Typography & Tabular Numerals
- **Display & Numeric Headings**: `Space Grotesk` (`Regular`, `Medium`, `Bold`) bundled in `res/font/` with `fontFeatureSettings = "tnum"`.
- **Body & Ledger Cells**: `Inter` bundled in `res/font/`, with `fontFeatureSettings = "tnum"` enforced on every pace, split, VDOT score, elevation grade, carb/fluid/sodium counter, and price.
- **Font Scale Resilience**: All layouts tested up to `150%` (`1.5f`) fontScale using adaptive wrapping (`FlowRow` / `weight(1f)` / vertical stack fallbacks) so zero numerals clip or truncate.

## 4. Bespoke UX Paradigm: Split-Pane Pace & Fuel Timeline
- Top Swiss header rail with active race selector, `KM` / `MI` unit switch, `PRO` / `FREE` tier badge, Export/Print action, and Settings/Cloud Sync action.
- **Signature Interactive Control (`SplitCurveRibbonCanvas`)**: Custom Compose `Canvas` plotting the course elevation profile (`#1B4965` slate fill + hairline grid) beneath an interactive pace-strategy ribbon (`#E85D04` Swiss Orange) with 3 draggable control points (**Start Conservation**, **Mid Cruise**, **Finish Surge**), firing `HapticFeedbackType.TextHandleMove` ticks on 2 sec/km increments while preserving exact goal finish time.
- **Split-Pane Workspace**: Single-pane mode switcher on compact phones (`Splits`, `Fuel`, `VDOT`, `AI Course`) and side-by-side persistent split-pane on `>= 600.dp` tablets/landscape.

## 5. Native Android Superpowers
1. **Jetpack Glance Home Screen Widget**: Race countdown (days remaining), goal race finish, VDOT score, and today's Easy / Marathon / Threshold / Interval training paces.
2. **Printable 1:1 Wrist Pace-Band PDF (`PrintManager`)**: Renders waterproof Tyvek/laminate cut-line wrist strips with checkpoint splits, grade indicators, and gel/hydration/sodium badges.
3. **Static App Shortcuts**: Direct launch shortcuts to `VDOT Zones` and `Race Wrist Band`.
