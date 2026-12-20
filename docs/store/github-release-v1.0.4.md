# Guardian 1.0.4

Guardian is a parental-control app for one Android phone. Everything runs on that
phone: there is no Guardian account, no Guardian server, and no ads or analytics.

**Protection restored:** Release 1.0.3 was a temporary recovery build with
uninstall protection disabled. Release 1.0.4 restores production Device Admin
uninstall protection and removes the automatic admin-removal code. The package
name and signing key are unchanged. Installing 1.0.4 over an earlier Guardian
keeps app data, the Parent PIN, rules, schedules, and filter settings; there is no
hidden bypass or backdoor.

**Verification status:** This release passed 128 unit tests, Android lint, and a
signed release build with the same upload certificate as earlier releases. On the
Samsung SM-A155F, the release build was tested for Device Admin activation and
deactivation PIN gates, uninstall refusal, Settings/VPN PIN guards, in-place
update preservation, VPN profile deletion detection and consent recovery, and the
UsageStats fallback guard with Accessibility turned off. Reboot recovery was not
re-run in this pass because the phone's lock credential was not available to the
test harness. Exact limits, including unguardable routes, are documented in
`docs/vpn-design.md` and `docs/uninstall-design.md`.

`versionCode` is 5 and `versionName` is 1.0.4.

## What changed in 1.0.4

- **Uninstall protection restored.** `UninstallProtectionPolicy` is enabled again
  and the 1.0.3 `GuardianProtection.enforceBuildPolicy()` cleanup and its call
  sites are removed. Deactivating Device Admin or uninstalling Guardian goes
  through the normal system screens and the Parent PIN guard.
- **VPN deletion is always reported.** Any VPN loss outside Guardian's own off
  switch is detected, recorded, and passed to verified recovery, including a
  profile deletion made during the 60-second PIN grace. Deleting the profile
  withdraws VPN consent on the SM-A155F, so recovery posts the "Website filter
  needs parent approval" alert (id 44) and the consent path restores the tunnel
  and clears id 44. Starting a tunnel clears stale id 44 alerts.
- **Limited fallback when Accessibility is off.** While the filter service is
  running and Accessibility is turned off, a `SettingsGuardMonitor` watches the
  grant and posts notification id 45. With Usage access and Display over other
  apps granted, a UsageStats watcher guards VPN Settings screens with the Parent
  PIN using package/class names only. If either grant is missing or revoked, the
  notification and Status screen switch to an honest unprotected message. Id 45
  clears when Accessibility returns or the filter service stops.
- **Guard state fixes.** `GuardActivity` now arms from `EXTRA_KIND` when it
  actually starts, and `GuardState.showing` tracks whether the guard is resumed.
  A hidden or destroyed guard can no longer leave stale state that suppresses
  later fallback launches. A recheck timer and the fallback poller re-arm the
  guard when the 60-second grace expires on a guarded screen.
- **New optional permission disclosure.** Permissions and onboarding include a
  Display over other apps card with its own disclosure. Guardian does not draw
  an overlay; the permission is used only as Android's background activity-start
  exemption for the fallback PIN screen.
- **Truthful Status and notification copy.** Status distinguishes "fallback
  available" from "fallback unavailable", and the Web help card states the
  Accessibility/fallback limits.

## Verify the download

```
sha256sum Guardian-1.0.4.apk
cd658a54a2f2afc81215f030483bb0ce9e48a7639e213949386766e99f744579
```

The APK is signed with APK Signature Scheme v2 by the same release key as earlier
releases:

```
Signer certificate SHA-256:
BB:8E:AA:B0:27:F9:29:FA:B4:1B:B1:86:B0:4D:29:58:07:62:8D:CE:4E:E4:B6:50:75:1C:8C:F5:D9:77:A2:69
```

## Assets

| Asset | Size | Purpose |
| --- | --- | --- |
| `Guardian-1.0.4.apk` | 14,314,497 bytes | Install or update on a phone (Android 8.0+) |

## Install from this release

1. Download `Guardian-1.0.4.apk` below.
2. Open it on the phone. Android updates Guardian in place and keeps your data.
3. If installing on a new phone, allow your browser or file manager to install
   unknown apps when Android asks. This can be switched back off afterwards.
4. Play Protect may warn that the app was not downloaded from Google Play. Verify
   the fingerprint above and install anyway.
5. Open Guardian and grant the checks you want: Usage access, Accessibility, the
   local VPN, notifications, Display over other apps (limited fallback if
   Accessibility is off), and Device Admin for uninstall protection.

**Updating from 1.0.3:** Data, rules, schedules, filter settings, and the Parent
PIN are preserved. 1.0.3 temporarily disabled Device Admin; open Guardian once
after the update and confirm Uninstall protection is on, or activate it from
Permissions if the admin was deactivated under 1.0.3.

## Known limitations

- Android's Quick Settings can turn the VPN off without passing the app's guard.
  Guardian cannot password-lock that system control. Without Device Owner, Android
  does not let Guardian fully prevent VPN profile deletion.
- Other unguardable routes include `adb`/developer tools on a debuggable build,
  system force-stop, safe mode, OS recovery, and a match miss on an OEM-renamed
  Settings class. A direct deep link into a generic `SubSettings` or
  `AppManagement` container with no prior VPN Settings context is not recognized.
- With Accessibility off, only the limited UsageStats fallback remains, and only
  while the filter service is running with Usage access and Display over other
  apps granted. Without both grants, VPN settings can be changed without the PIN;
  notification id 45 and the Status screen say so.
- A DNS filter cannot see inside HTTPS. Apps and browsers that use their own
  encrypted DNS, or connect to a hardcoded IP address, can bypass it.
- When CleanBrowsing is unreachable, blocked and allowed names both fail rather
  than resolving unfiltered.
- No filter is perfect. Guardian does not promise that.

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

## Who this is for

Guardian is a monitoring app for parents, used on a child's phone. It shows a
persistent notification while protection runs and does not hide itself. It is not
for monitoring another adult.
