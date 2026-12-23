# RC mixed suggestion APK validation

Source commit `4fdaebb7419c043c348c31512debc15bc361ec56` modifies `app/src/main/java/com/opensolr/keys/BarView.kt` with two-word and three-emoji suggestion selection and layout.

Validation checklist:
- GitHub Actions APK build must pass on `polish/rc-new-suggestions` after source commit.
- Test `ha` and `ca` for two word suggestions and three emoji suggestions.
- Confirm tapping words, corrections, emoji, toolbar, Clipboard and emoji panel still works.
- Do not merge draft PR #3 until checks and device test pass.
