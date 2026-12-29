# AlumCut

Android app built with **Kotlin 2.5.0**, **Jetpack Compose**, **Material 3**, and **Room 2.8.5** for calculating all **13 LTZ aluminum partition wall profiles and accessories**.

## Features
- **Interactive Gridded Partition Designer:** Up to 15 bays × 6 rows, tap any grid line to highlight/de-highlight for shaped partitions, double-tap any cell to mark/unmark a door.
- **Exact LTZ Ruleset (`5970 mm` usable bar, `0 mm` kerf):**
  - Door offset: `10 mm` left, right, and top (`X_door = WD + 20`, `HD = sum(door rows) - 10`).
  - Double doors (`WD > 900 mm`): both **Symmetric** (`WD/2 + 10`) and **Asymmetric** (`900 + (WD - 900)`) options.
  - Horizontal T & 90° Ferma: `X - 30` (end bays), `X - 20` (middle bays), `WD - 30` above door, `WD - 40` (4 pcs) inside door.
  - Cross-partition **FFD bar packing** pooling reusable leftovers from earlier partitions.
  - Gasket rounded up to the nearest `1,000 mm`.
- **Two Output Tables:**
  - **Table 1:** All 13 items with quantity, **editable unit price**, line totals, and **Grand Total** (with Metric `mm` / FPS `ft/in` toggle).
  - **Table 2:** Exact cut pieces & leftovers per partition wall, plus one-tap Share report.

## Build & Test
```bash
./gradlew testDebugUnitTest assembleRelease
```
