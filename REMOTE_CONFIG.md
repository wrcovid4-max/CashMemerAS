# CashMemer Remote Configuration

CashMemer uses Firebase Remote Config for server-managed switches that control functionality already included in the installed app. It does not download executable code or replace Play Store/App Store releases.

## Firebase Console parameters

Create these Boolean parameters in the `cash-memer` Firebase project:

| Parameter | Default | Purpose |
|---|---:|---|
| `cashmemer_new_year_decorations` | `true` | Allow the New Year theme (fireworks, 2027, Happy New Year). It only appears from 26 December to 5 January; Christmas shows before that |
| `cashmemer_christmas_decorations` | `true` | Enable/disable Christmas snowfall, trees, lights and Santa animations |
| `cashmemer_holiday_music` | `true` | Permit the Christmas background song, which stops from 26 December (the user's in-app sound preference still applies) |
| `cashmemer_halloween_decorations` | `false` | Enable/disable Halloween decorations |
| `cashmemer_halloween_sound_effects` | `false` | Permit Halloween sound effects |

Publish a template after adding the parameters. Keep parameter values non-secret: every client app can read its Remote Config values.

## Android setup

The Android build intentionally treats Firebase as optional. Download the Android app configuration for package `com.cashmemer` from Firebase Console and place it at:

```
app/google-services.json
```

Do not commit that local configuration file. The app already applies the Google Services Gradle plugin only when this file exists. Without it, the app uses bundled defaults and all existing offline functionality remains available.

## iOS setup

The iOS target already links Firebase through Swift Package Manager and includes `GoogleService-Info.plist`. XcodeGen now links the `FirebaseRemoteConfig` product as well. Run `./bootstrap.sh` (or `xcodegen generate` after pulling) and build the CashMemer scheme.

## Runtime behaviour

- Bundled defaults are applied immediately, including offline and unconfigured installs.
- A fetch occurs at startup with a one-hour minimum fetch interval.
- Real-time listeners receive published changes while the app is in the foreground.
- Failed fetches keep the last activated/bundled values.
- Android and iOS use the same parameter names and defaults.
- The local sound preference remains authoritative: remote permission never forces audio on.
- Remote Config controls only switches already implemented in the app. Native code, permissions, and new features still require a normal app release.

## Rollback

In Firebase Console, restore the previous Remote Config template version and publish it. Connected foreground clients receive the rollback through the real-time listener; other clients receive it on their next successful fetch.
