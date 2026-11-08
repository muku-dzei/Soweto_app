# Soweto proposal completion implementation plan

> **For agentic workers:** Use a persistent task ledger, test-first changes and independent final review. Work in the existing isolated feature worktree; do not push/deploy automatically.

**Goal:** Complete the corrected Soweto presentation's marketplace, Admin and advisory features without changing brand assets.
**Architecture:** Java shared API + SQLite; Android Java repositories + Room local demo/cache.
**Spec:** docs/superpowers/specs/2026-11-08-soweto-doc-completion-design.md

## Global constraints
Java source and XML UI; byte-identical emblem/colours/themes. Simulated payments. No embedded admin credentials; no silent offline mutation fallback. User approved implementation of the previously reviewed requirements; implementation choices recorded in spec.

## Review focus
Account swaps cannot leak cart/orders; server sessions never authorize by request actor IDs; unavailable/draft items never appear in customer guidance; quantities compare matching units and total budget; insufficient sales history yields no invented forecast.

## Tasks
1. Baseline and domain schema/Admin: tests for guarded first-admin creation, verification/category operations, review purchase eligibility; Room v5 migration. Add isolated Admin screens and local roles. Preserve all existing migration paths.
2. Java persistent shared backend: test auth/ownership, persistent catalog, atomic checkout/stock race, scoped tracking, reviews and Admin. Implement API in spec with integration tests using separate clients. Test restart durability.
3. Vendor/customer screens: tests owner CRUD, same-ID draft resume, full listing fields retained, customer-visible order items/aggregate, completed-purchase review. Add detail screen, shelf actions and history status/report entry points.
4. Grounded guidance/insights: test active comparable offers, price bounds/quantity, data freshness and insufficient history; implement deterministic analysis and UI with confidence labels based on real sample counts.
5. Cart/checkout corrections and remote integration: reproduce first-login/switch/load issues; bind carts safely, validate quantity and reconcile reload; dynamic pickup totals. Integrate remote auth/catalog/listing/images/orders/reviews/admin into repository facades and configure local/server mode.
6. Verification/documentation/artifacts: full Android tests/assemble/lint, Java server integration/persistence tests, exact brand-hash check. Update README and FR1-FR8 matrix based on working paths, produce new APK, screenshots and server setup. Fresh independent whole-branch review, fix material findings and rerun affected checks.

Each task: add failing behavioural tests, observe expected failure, implement focused changes, run focused checks. Commit coherent verified changes and record commands/outcomes in ledger. Shared-file ownership coordinated with root; no agent commits unrelated files. All implementation completes before requesting deployment/push approval.

## Completion record

All six tasks implemented and verified on 8 November 2026. Final serialized run: 103 Android tests, 18 Java server tests, assembleDebug, lintDebug and server installDist passed. Independent review findings were reproduced with regression tests and resolved. Four emblem/colour/theme hashes are unchanged. APK, 12 rendered screens and machine-readable verification are in docs/artifacts and docs/images/proposal-complete. Hosting/push are separate actions; no paid services or public deployment were performed.
