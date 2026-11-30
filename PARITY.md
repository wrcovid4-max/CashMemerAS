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
| Price unit (Qty, Kg, g, L) | Same: iOS now has the Android-matching setting and applies it to New Receipt line-item rates |
| Show Page 1 / Page 2 | Same: iOS settings control visibility in the saved-receipt viewer; at least one page remains visible |
| Camera/photo OCR and barcode scanning | Native on both platforms; iOS uses VisionKit, PhotosPicker and DataScanner |
| JSON backup and restore | Same: export and idempotent restore from a selected JSON file |
| Languages | Same nine |

## Still different

| Item | Why |
|---|---|
| Classic Bluetooth SPP devices and the Android OCR companion are Android-only | iOS uses native camera/photo/barcode scanning. Classic Bluetooth SPP is not available to ordinary iOS apps; a BLE or Made for iPhone device protocol would be required |
| Generic payment-terminal integration | Android has a raw SPP transport. iOS has no vendor SDK/protocol configured, so there is no safe one-to-one terminal integration yet |
| Watch app, widgets, CarPlay, Siri, Spotlight are iOS-only | Android has Wear OS, Android Auto and launcher shortcuts as its counterparts |
| AirPrint auto-printer is iOS-only | Android prints through its own print service |
