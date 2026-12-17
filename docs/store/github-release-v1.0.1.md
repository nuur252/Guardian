# Guardian 1.0.1

Guardian is a parental-control app for one Android phone. Everything runs on that
phone: there is no Guardian account, no Guardian server, and no ads or analytics.

**This update fixes the Settings guards and the UsageStats classification race
found in 1.0.0.** It updates in place over 1.0.0 signed with the same key and
keeps the PIN, limits, schedules, blocked sites, and usage data.

## What changed in 1.0.1

- **VPN gear screen is now guarded.** On the SM-A155F the gear on a VPN row opens
  a generic `com.android.settings.SubSettings` screen. The service now carries
  the last handled Settings screen class as context, so the VPN details and
  Always-on VPN controls require the parent PIN. Unrelated Settings subpages
  are not gated.
- **Safer UsageStats fallback.** When Accessibility reconnects on a generic
  Settings container (SubSettings or the Samsung Device Admin dialog), the
  service resolves the context from recent resumed activity class names in
  `UsageStatsManager` and ignores a transient `DeviceAdminAdd` when resolving a
  `SubSettings` screen.
- **No screen text reading.** The rules still use package and class names only.
  No view content, screen text, screen capture, or gestures are used.
- **Standard Protection and release 1.0.1.** The existing Standard Protection
  status, tamper alerts, recovery attempts, watchdog, and Accessibility/app
  details guards are included. `versionCode` is 2 and `versionName` is 1.0.1.

## Requirements

- Android 8.0 (API 26) or newer.
- A phone the child uses. Guardian is set up and controlled by a parent.
- Network access for the website filter. When CleanBrowsing cannot be reached,
  lookups fail instead of silently falling back to an unfiltered resolver.

## Install from this release

1. Download `Guardian-1.0.1.apk` below.
2. Open it on the phone. Android updates Guardian in place and keeps your data.
3. If installing on a new phone, allow your browser or file manager to install
   unknown apps when Android asks. This is a one-time switch and can be turned
   back off afterwards.
4. Play Protect may warn that the app was not downloaded from Google Play. Verify
   the fingerprint below and install anyway.
5. Open Guardian and grant the checks you want: Usage access, Accessibility,
   the local VPN, notifications, and Device Admin for uninstall protection.

**Updating:** Android will install this over an earlier Guardian signed with the
same key and keep the PIN, limits, and usage data. A build signed with a different
key cannot be installed over it; Android will refuse with "App not installed".

## Verify the download

```
sha256sum Guardian-1.0.1.apk
35abe9e24fd8caa5699e3e9c261756f4e2e93fe9703031aa22bbcfa997256c7c
```

The APK is signed with APK Signature Scheme v2 by the release key:

```
Signer certificate SHA-256:
BB:8E:AA:B0:27:F9:29:FA:B4:1B:B1:86:B0:4D:29:58:07:62:8D:CE:4E:E4:B6:50:75:1C:8C:F5:D9:77:A2:69
```

## Assets

| Asset | Size | Purpose |
| --- | --- | --- |
| `Guardian-1.0.1.apk` | 14,273,461 bytes | Install on a phone (Android 8.0+) |

## Privacy

Guardian keeps app usage, limits, schedules, and the PIN on the phone. The only
data that leaves the device is the domain names the phone looks up while the
website filter is on; they go over encrypted DNS to CleanBrowsing's Family filter.
Guardian keeps no browsing history and sends nothing to the developer. It does not
read messages, photos, or what is typed, and does not use the camera, microphone,
or location.

Full policy: https://nor2522.github.io/Guardian/site/

## Known limitations

- A DNS filter cannot see inside HTTPS. Apps and browsers that use their own
  encrypted DNS, or connect to a hardcoded IP address, can bypass it.
- Android's Quick Settings can turn the VPN off without the app's guard.
- When CleanBrowsing is unreachable, blocked and allowed names both fail rather
  than resolving unfiltered.
- No filter is perfect. Guardian does not promise that.

## Who this is for

Guardian is a monitoring app for parents, used on a child's phone. It shows a
persistent notification while protection runs and does not hide itself. It is not
for monitoring another adult.
