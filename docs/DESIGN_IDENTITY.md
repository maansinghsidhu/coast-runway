# CoastRunway — Design Identity (`Nordic Actuarial Ledger`)

## 1. Visual Archetype & Mood
- **Archetype:** *Nordic Actuarial Ledger* (Editorial Ink meets Tactile Actuarial Instrument)
- **Brand Mood:** Calm, disciplined financial stewardship. Crisp editorial serif milestones paired with tabular slate financial grids, muted botanical emerald confidence bands, and amber-ochre crash-stress markers. Zero hype, zero neon crypto gradients, zero ad clutter.
- **Navigation Paradigm:** **Interactive Dual-Axis Simulation Canvas with Bottom Parameter Dock** — the primary screen is a live actuarial workbench where the top viewport displays the interactive pinch-and-scrub Sequence-of-Returns Fan Chart (or Year-by-Year Ledger), and the bottom docked rail houses 3 focused parameter tabs (`Coast Inputs`, `Withdrawal & Crash`, `Milestones & Tax`) plus top-bar scenario & studio sheets.

## 2. Verified Color System (`>= 4.5:1` WCAG Contrast)
### Light Theme (Daylight Paper Ledger)
- `Background / Surface`: `#F7F8F6` (Warm off-paper)
- `SurfaceContainerLow`: `#FFFFFF`
- `SurfaceContainer`: `#EEF1EE`
- `SurfaceContainerHigh`: `#E3E8E3`
- `OnSurface / OnBackground`: `#131A17` (Contrast on `#F7F8F6`: **16.1:1**)
- `OnSurfaceVariant`: `#44514B` (Contrast on `#F7F8F6`: **7.6:1**)
- `Primary`: `#1B6B4A` (Botanical Emerald — Contrast on `#F7F8F6`: **6.0:1**)
- `OnPrimary`: `#FFFFFF` (Contrast on `#1B6B4A`: **6.5:1**)
- `PrimaryContainer`: `#D4EFE2` · `OnPrimaryContainer`: `#0B3825` (**10.4:1**)
- `Secondary`: `#9A4D00` (Actuarial Ochre Text/Control — Contrast on `#F7F8F6`: **5.7:1**)
- `OnSecondary`: `#FFFFFF` (**6.1:1**)
- `SecondaryContainer`: `#FDE7C8` · `OnSecondaryContainer`: `#4A2200` (**10.8:1**)
- `ChartCrashAccent`: `#D97706` (High-visibility stroke/handle for Bear-Market Crash Year marker)
- `Error`: `#B42318` · `OnError`: `#FFFFFF` (**6.0:1**)
- `Outline`: `#707D76` · `OutlineVariant`: `#C7D0CB`

### Dark Theme (Midnight Pine Ledger)
- `Background / Surface`: `#0F1412` (Deep Pine-Slate)
- `SurfaceContainerLow`: `#161D1A`
- `SurfaceContainer`: `#1C2521`
- `SurfaceContainerHigh`: `#242F2A`
- `OnSurface / OnBackground`: `#E9EEEB` (Contrast on `#0F1412`: **15.5:1**)
- `OnSurfaceVariant`: `#B0BEB7` (Contrast on `#0F1412`: **9.4:1**)
- `Primary`: `#52C493` (Luminous Sage Emerald — Contrast on `#0F1412`: **8.7:1**)
- `OnPrimary`: `#062417` (**8.0:1**)
- `PrimaryContainer`: `#144832` · `OnPrimaryContainer`: `#C7F2DD` (**9.2:1**)
- `Secondary`: `#F59E0B` (Warm Amber Marker — Contrast on `#0F1412`: **8.5:1**)
- `OnSecondary`: `#241400` (**8.1:1**)
- `SecondaryContainer`: `#593302` · `OnSecondaryContainer`: `#FDE3B4` (**8.9:1**)
- `Error`: `#F97066` · `OnError`: `#3B0704` (**7.2:1**)
- `Outline`: `#6E7D76` · `OutlineVariant`: `#2E3B35`

### Dynamic Color Strategy
- Defaults to **Nordic Actuarial Ledger** signature palette (`dynamicColorEnabled = false` by default) so brand identity and chart legibility remain unmistakable, with an optional **Material You Dynamic Color** toggle in Settings / Studio.

## 3. Typography Pairing & Tabular Numerals
- **Milestone Display (`displayLarge`, `headlineMedium`, `titleLarge`):** `FontFamily.Serif` (editorial serif character reflecting *Newsreader* ledger milestones) with tight optical tracking (`-0.02em`).
- **UI Body & Labels (`bodyLarge`, `bodyMedium`, `labelMedium`):** `FontFamily.SansSerif` (crisp *Inter*-style legibility), tested up to `150%` `fontScale` without clipping.
- **Actuarial Numerals (`labelLarge`, KPI counters, ledger cells, chart axes):** `FontFamily.Monospace` + `fontFeatureSettings = "tnum"` so scrubbing the crash-year marker keeps every column vertically locked without horizontal jitter.

## 4. Signature Interactive Control & Haptics
- **Pinch-and-Scrub Sequence-of-Returns Fan Chart (`SequenceFanChartCanvas`)**:
  - Renders 1,000-path Monte Carlo percentile bands (`P10–P90`, `P25–P75`, median `P50`), deterministic Coast-FIRE / Barista-FIRE curves, and an interactive **Bear-Market Crash Year** vertical handle.
  - Supports horizontal drag scrubbing across any projection age, pinch-to-zoom horizon inspection, and `HapticFeedbackType.TextHandleMove` when crossing each year step.
  - Real-time KPI header animates Coast-FIRE %, Survival Odds %, Freedom Age, and Safe Monthly Draw in `<40ms` per recalculation.

## 5. Native Android Superpowers
1. **Jetpack Glance Home-Screen Widget (`CoastRunwayGlanceWidget`)**: Displays Coast-FIRE % completion progress bar, Freedom Date / Age countdown, and safe monthly draw right on the home screen.
2. **Static App Shortcuts (`shortcuts.xml`)**: Quick-launch directly into `Crash Stress Test` or `Compare Scenarios`.

## 6. Accessibility & Edge-to-Edge Invariants
- `enableEdgeToEdge()` with `WindowInsets.safeDrawing` / `navigationBarsPadding()` / `imePadding()`.
- Minimum `48.dp` touch targets on all interactive controls, sliders, icon buttons, and dock tabs.
- `Modifier.semantics { testTagsAsResourceId = true }` at root container for deterministic UI testing and Maestro selectors.
- Zero login wall, zero ads, instant offline simulation on first launch.
