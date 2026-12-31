# Play Console — Data safety answers

Answers for Play Console → Policy → Data safety, derived from how
SnapSort actually works (all processing on-device; the only network
counterparty is Google Play Billing for the optional subscription).
Review each row when submitting; SDKs added later change answers.

## Data collected

| Data type | Collected? | Notes |
| --- | --- | --- |
| Personal info (name, email, address, phone) | **No** | No accounts; identity lives in the user's Google Play account, handled by Google |
| Financial info (payment card / bank details) | **No** | Payment is processed by Google Play; SnapSort never sees card details |
| Purchase history | **Yes, via Google Play Billing** | Subscription status/token processed by Google Play on the app's behalf. Purpose: App functionality. Linked to user: yes (Google Play account). Ephemeral: processed transiently by Google |
| Photos and videos | **No (accessed on-device only)** | Photos are read locally for OCR/classification and never transmitted or stored off-device. If the form forces a choice for on-device-only access, declare: collected = No, shared = No, purpose = App functionality |
| Messages, contacts, calendar, location, audio, files | **No** | Not accessed |
| Device or other IDs | **No** | No ads/analytics SDKs |
| App activity / crash logs / diagnostics | **No** | No reporting SDK integrated. (Android vitals in Play Console are platform-level, not app-collected) |
| Web browsing history | **No** | — |

## Data shared

**No.** SnapSort shares no data with third parties. The only data
exchange is with Google Play itself for subscription purchase/
restore flows.

## Processing guarantees

- **Ephemeral processing:** Yes — photos and recognized text are
  processed on-device and never leave it.
- **Data encrypted in transit:** Not applicable (no off-device
  transmission by the app).
- **Independent security review:** No.
- **Data deletion:** Users can delete all SnapSort data in-app
  (Settings → Delete all app data) or by uninstalling; both remove
  the entire local index. Declare deletion available, no account
  needed.
- **Committed to the Families policy:** No — SnapSort is not
  directed at children and has no child-directed features.

## Permission declarations (separate forms)

- **Photo and Video Permissions:** see
  [photo-permissions-declaration.md](photo-permissions-declaration.md).
- **REQUEST_INSTALL_PACKAGES / QUERY_ALL_PACKAGES:** not used.
