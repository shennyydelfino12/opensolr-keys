# RC-style keyboard UI repair

Current source-level targets:
- In BarView.kt, replace word suggestion baselines based on `top` with baselines based on `band.centerY()` to stop text clipping.
- When at least three word suggestions exist, keep the PAGE toggle plus three WORD items, without emoji chips in the same row.
- In Layouts.kt, rebalance MODE, EMOJI and ENTER weights while preserving the SPACE key and actions.

Do not merge until the actual Kotlin files change and the APK build passes. Stable branch: `luvette-ui-redesign`.
