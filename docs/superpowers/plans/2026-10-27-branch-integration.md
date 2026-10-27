# Preserve all branch features

Goal: integrate master/blue-white-theme, Niiknaks and thembakuna305 on a local branch without pushing or changing remote branches. Main contributes its license. Preserve existing features rather than inventing replacements.

- [x] Merge branch histories; keep blue-white home, login roles, seller dashboard, store hours, trends, cart and account settings.
- [x] Keep AI chat, natural-language search, categorisation, price advice and AI-assisted listing form. Keep seller profile and camera/gallery listing form.
- [x] Make both listing paths use Room and the same observable feed. Restore trends/reviews/seller views lost by the repository replacement. Preserve store hours through entity conversions; use real seller ownership.
- [x] Repair missing login layout IDs, MaterialButton import, removed activity declarations and dead navigation from prior merges.
- [x] Add regression checks for entity round-trip and persistence, listing-to-feed visibility, AI query results, cart arithmetic, role login and navigation to both listing forms/profile/trends.
- [x] Run debug APK, full JVM tests, Android-test APK build and lint. Inspect packaged activities and merge ancestry. Report hardware-only checks as unrun.

Known existing limitations retained: local demo login rather than server authentication; AI service uses local heuristic fallback; shelf buttons in seller profile are prototypes; checkout has no real payment backend. Tests must not imply those are completed integrations.

Validation: Gradle :app:assembleDebug :app:test :app:assembleDebugAndroidTest :app:lintDebug exited 0. All 17 JVM tests passed (15 integrated Android checks, 1 AI category contract, 1 existing arithmetic template). Lint has 0 errors and 316 non-error findings. Physical-device instrumentation and camera/gallery interaction remain unrun. Independent code review's three integration findings were fixed and regression-tested.
