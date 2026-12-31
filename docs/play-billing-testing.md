# Play Billing testing runbook (SnapSort Pro)

Phase 7 ships Google Play Billing Library **9.2.1** (latest stable).
Product id: `snapsort_pro_monthly` (monthly, auto-renewing subscription).

## One-time Play Console setup

1. Create the subscription product `snapsort_pro_monthly` in Play Console
   (Monetize → Subscriptions), with a monthly auto-renewing base plan.
   **Until this exists, the paywall price stays empty and Subscribe is
   disabled** — the price is always read from Play, never hardcoded.
2. Upload a build signed with the **release** key (or use an internal
   test track build) — Billing only works for apps installed from Play.
3. Add license tester Google accounts (Play Console → Settings → License
   testing), including your own dev account.

## License tester states to verify

Each tester below maps to an entitlement outcome the app must handle.
Verify every row once on device before calling Phase 7 done.

| Tester / test card | Expected app behavior |
| --- | --- |
| Always approves purchase | Subscribe → Play sheet → success → back navigation + "Pro is active" snackbar; Settings shows "Active"; PDF export and rules unlock |
| Always cancels purchase | Subscribe → cancel → returns to paywall, no error spam, still not Pro |
| Pending (slow test card, e.g. cash) | Subscribe → "Payment pending" dialog; Pro does **not** unlock until payment clears |
| Test card that fails | Subscribe → generic error snackbar; no raw Billing debug text shown |
| Cancelled subscription (cancel in Play, still in paid period) | Pro stays active until the period ends, then turns off; **all data stays** (rules pause, folders/tags/exports untouched) |
| Expired / never purchased | Paywall shows the Play-read price; PDF and rule creation route to paywall; existing rules remain listed but pause while Pro is off |
| Grace period (renewal payment fails, Play grace) | Pro keeps working (Play still reports PURCHASED); no action needed in-app |
| Unacknowledged purchase (kill app right after buying) | On next launch the purchase is acknowledged automatically (Play refunds after 3 days otherwise) |
| Reinstall / second device | Restore purchase (or just open the paywall) re-grants Pro from Play |

## Test cards reference

License testers can use Play's built-in test payment methods:

- `visa 4020...` variants are not needed; use the license-tester
  "always approve / always cancel" behaviors and the slow (pending)
  test card from Play Console → License testing.
- Renewal/expiry cycles run on a compressed clock for testers
  (a monthly subscription renews every few minutes), which makes
  cancel/grace/expiry quick to exercise.

## Notes for the implementer

- `PlayBillingRepository.PRODUCT_ID` (`snapsort_pro_monthly`) must match
  the Play Console product id exactly.
- If the build fails reading Billing 9.2.1 metadata under Kotlin 2.0.21,
  either bump Kotlin or pin `billing = "8.3.0"` in
  `gradle/libs.versions.toml` — the code uses only APIs present in
  8.0–9.2.1 (`QueryProductDetailsResult`,
  `PendingPurchasesParams.enableOneTimeProducts()`,
  `QueryPurchasesParams`, `Purchase.productsList`).
- Amharic PDF check: export a screenshot whose OCR text contains
  Ethiopic characters and confirm glyphs render (not tofu boxes)
  in the shared PDF on device.
