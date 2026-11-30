# Android ↔ iOS feature parity

Status after the parity pass. "Same" means both apps now behave the same way.

| Area | Status |
|---|---|
| Theme colour (green default, blue, red, yellow) | Same: Settings → Appearance on both |
| Payment methods | Same twelve on both: Cash, Card, Bank Transfer, Mobile Wallet, Apple Pay, Google Wallet, Google Pay, Klarna, PayPak, Easypaisa, JazzCash, Credit |
| Categories | Same ten on both (Android's Medical = iOS Health) |
| Receipt sync between the apps | Payment and category now map one-to-one in both directions |
| History: date range filter | Same |
| History: pinned receipts | Same on screen. iOS keeps pins on the device only (they don't sync) |
| History: select, select all, bulk share, print, delete | Same (iOS shares one merged PDF) |
| History: weekly summary with AI sentence | Same |
| Mass Print Option (Page 1, Page 2, both) | Same (iOS applies it to bulk print and share) |
| JSON backup and restore | Same: export and idempotent restore from a selected JSON file |
| Languages | Same nine |

## Still different

| Item | Why |
|---|---|
| Price unit (per piece, kg…) is Android-only | Not yet built on iOS |
| Show Page 1 / Page 2 in the viewer is Android-only | On iOS the markup tools use page numbers, so hiding a page needs a larger change |
| Bluetooth devices, payment terminal and OCR companion screens are Android-only | iOS does not allow classic Bluetooth serial devices; scanners that act as keyboards still work |
| Watch app, widgets, CarPlay, Siri, Spotlight are iOS-only | Android has Wear OS, Android Auto and launcher shortcuts as its counterparts |
| AirPrint auto-printer is iOS-only | Android prints through its own print service |
