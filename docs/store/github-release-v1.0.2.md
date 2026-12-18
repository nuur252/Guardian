# Guardian 1.0.2

Guardian is a parental-control app for one Android phone. Everything runs on that
phone: there is no Guardian account, no Guardian server, and no ads or analytics.

**Verification status:** This release is built and unit-tested, but the new VPN
profile deletion guard and automatic recovery have **not yet been verified on the
SM-A155F** because the test phone was not connected. Do not treat those Samsung
VPN behaviors as confirmed until they are tested on the real device.

This update installs in place over 1.0.1 signed with the same key and keeps the
PIN, limits, schedules, blocked sites, and usage data. `versionCode` is 3 and
`versionName` is 1.0.2.

## What changed in 1.0.2

- **Recovery for a lost VPN tunnel.** Guardian now detects a VPN loss through
  `onRevoke()`, a dead tunnel reader, or a VPN-transport network callback. It
  records the event, alerts the parent, and tries to restore the filter without
  asking for the Parent PIN when Android still allows it.
- **Verified restoration.** Recovery no longer treats a saved "on" switch or a
  foreground notification as proof. It restarts the tunnel and checks the
  system's active VPN network plus the running service before reporting that
  filtering is restored.
- **Honest outcome alerts.** The parent notification now distinguishes detected,
  restored, needs approval, another VPN active, and failed states. If the parent
  turns the stored filter switch off, recovery stops silently.
- **Broader Samsung/AOSP Settings guard coverage.** Metadata-only matching covers
  more VPN settings and profile classes, generic `SubSettings`, dialogs, and
  Samsung `AppManagementActivity` containers. No screen text or window content is
  read.
- **Boot, update, and watchdog recovery.** Boot/update restoration and the
  15-minute watchdog use the same verified recovery path. Repeated background
  approval or failure alerts are limited to once per six-hour window.

## What is still limited or unconfirmed

- **Real-device verification is pending** on the SM-A155F for: Samsung One UI VPN
  Settings and Forget-profile guard coverage, Parent PIN prompt, recovery after
  profile deletion and revoke, notifications, tunnel restoration, CleanBrowsing
  filtering, blocked-site checks, reboot recovery, and force-stop recovery.
- Without Device Owner, Android does not let Guardian fully prevent VPN profile
  deletion or Quick Settings changes. This remains a best-effort guard plus
  recovery and parent notification.
- AOSP's Forget VPN clears VPN authorization, so recovery may require the parent
  to grant VPN approval again. Exact Samsung behavior is unconfirmed until tested.
- Android force-stop blocks background recovery until Guardian is opened again or
  the phone restarts.

## Requirements

- Android 8.0 (API 26) or newer.
- A phone the child uses. Guardian is set up and controlled by a parent.
- Network access for the website filter. When CleanBrowsing cannot be reached,
  lookups fail instead of silently falling back to an unfiltered resolver.

## Install from this release

1. Download `Guardian-1.0.2.apk` below.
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
sha256sum Guardian-1.0.2.apk
a16291a223c2b180635f24560c855ebdfc2fe161e1a805a05e68ffeeb15facf2
```

The APK is signed with APK Signature Scheme v2 by the same release key as 1.0.0
and 1.0.1:

```
Signer certificate SHA-256:
BB:8E:AA:B0:27:F9:29:FA:B4:1B:B1:86:B0:4D:29:58:07:62:8D:CE:4E:E4:B6:50:75:1C:8C:F5:D9:77:A2:69
```

## Assets

| Asset | Size | Purpose |
| --- | --- | --- |
| `Guardian-1.0.2.apk` | 14,293,685 bytes | Install on a phone (Android 8.0+) |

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
