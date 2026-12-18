# Guardian 1.0.3

Guardian is a parental-control app for one Android phone. Everything runs on that
phone: there is no Guardian account, no Guardian server, and no ads or analytics.

**Recovery build:** Uninstall protection (Device Admin) is temporarily disabled in
this release so a phone whose Parent PIN was lost can remove Guardian and create a
new PIN. The package name and signing key are unchanged. Installing 1.0.3 over an
earlier Guardian keeps app data and the existing PIN hash; it does not reset,
clear, or replace the Parent PIN or any rules, schedules, or filter settings. It
only removes Guardian's active Device Admin component.

**Verification status:** This release passed unit tests, lint, and a signed
release build with the same upload certificate as 1.0.1 and 1.0.2. Real-phone
verification of the update-then-uninstall path on the SM-A155F is still pending
because the phone was not connected; do not treat the Samsung on-device result as
confirmed until it is tested. The 1.0.2 VPN deletion guard and recovery also remain
pending real-device verification on that phone.

`versionCode` is 4 and `versionName` is 1.0.3.

## What changed in 1.0.3

- **Uninstall protection temporarily disabled.** The release policy keeps Device
  Admin off. The Permissions screen hides the Device Admin card, onboarding no
  longer requests or records Device Admin consent, and the Accessibility guard no
  longer gates the Device Admin screens. The stored uninstall-protection
  preference is left untouched and the status screen shows a neutral Off state.
- **Existing Device Admin removed without the lost PIN.** Android allows an app to
  remove its own active admin. Guardian removes its `GuardianDeviceAdminReceiver`
  admin component on app launch, during boot or app update (including
  `ACTION_MY_PACKAGE_REPLACED`), when the Accessibility service starts, and if the
  component is re-enabled. No app data, settings, or PIN hash is changed by this
  cleanup.
- **Normal uninstall restored.** Once the installed build is running, Android can
  uninstall Guardian through the normal Settings path, allowing a fresh install
  and a new Parent PIN.
- **Other protections unchanged.** Daily limits, schedules, usage reporting, the
  local DNS website filter, and their guards are not disabled by this recovery
  change.

## Remove Guardian and set a new PIN

1. Download `Guardian-1.0.3.apk` below.
2. Open it on the phone. Android updates Guardian in place if a previous release
   signed with the same key is installed. If installing on a new phone, allow your
   browser or file manager to install unknown apps when Android asks.
3. Wait for the update to finish. The update broadcast removes Guardian's old
   Device Admin automatically. If Android still reports an active admin, open
   Guardian once so it can remove the component, then try again.
4. Open Android Settings > Apps > Guardian > Uninstall (or long-press Guardian and
   choose Uninstall). Confirm Android no longer lists Guardian under Device Admin
   apps. If it still does, open Guardian once and retry before uninstalling.
5. Reinstall Guardian and create a new Parent PIN on the permissions/setup screen.
   The old PIN is not recovered or replaced by this build; uninstalling removes
   app data as Android normally does.

Play Protect may warn that the app was not downloaded from Google Play. Verify the
fingerprint below and install anyway.

The APK is signed with APK Signature Scheme v2 by the same release key as 1.0.0,
1.0.1, and 1.0.2:

```
Signer certificate SHA-256:
BB:8E:AA:B0:27:F9:29:FA:B4:1B:B1:86:B0:4D:29:58:07:62:8D:CE:4E:E4:B6:50:75:1C:8C:F5:D9:77:A2:69
```

## Verify the download

```
sha256sum Guardian-1.0.3.apk
dd407c64704a67abe46a7804b6931db4f0549e4c50148201c7832607b259fc58
```

## Assets

| Asset | Size | Purpose |
| --- | --- | --- |
| `Guardian-1.0.3.apk` | 14,293,685 bytes | Install or update on a phone (Android 8.0+) |

## Requirements

- Android 8.0 (API 26) or newer.
- A phone the child uses. Guardian is set up and controlled by a parent.
- Network access for the website filter. When CleanBrowsing cannot be reached,
  lookups fail instead of silently falling back to an unfiltered resolver.

## Privacy

Guardian keeps app usage, limits, schedules, and the PIN on the phone. The only
data that leaves the device is the domain names the phone looks up while the
website filter is on; they go over encrypted DNS to CleanBrowsing's Family filter.
Guardian keeps no browsing history and sends nothing to the developer. It does not
read messages, photos, or what is typed, and does not use the camera, microphone,
or location.

Full policy: https://nor2522.github.io/Guardian/site/

## Known limitations

- This release leaves uninstall protection disabled. A later release is needed
  to re-enable Device Admin.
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
