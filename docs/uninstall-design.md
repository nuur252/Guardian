# Uninstall protection design

Step 9 keeps Guardian on the phone until a parent removes it. No remote server,
no hidden behavior, and a visible path out for the parent.

## Mechanism

An active Device Admin is the whole mechanism: Android refuses to uninstall a
package that has one. The app requests no `<uses-policies>` entries, so the
admin cannot wipe, lock, reset the password, or hide the launcher icon. The
receiver is a plain `DeviceAdminReceiver`.

The child's uninstall path is therefore:

1. Long press Guardian, choose Uninstall, or open Settings > Apps > Guardian.
2. Android refuses, or offers to deactivate the admin and uninstall.
3. The deactivation screen is `DeviceAdminAdd` on AOSP and
   `com.samsung.android.settings.applications.specialaccess.SecDeviceAdminAdd`
   on One UI (measured on the SM-A155F).
4. Guardian catches that screen and asks for the parent PIN.

Android still shows every step. Nothing is intercepted silently and no screen
text is read; the guard matches the window's package and class only.

## Parent removal path

Settings > Remove Guardian (`parent/settings/remove`):

- Title "Remove Guardian", the body from `design.md`, primary "Turn off and
  remove", secondary "Keep Guardian".
- The PIN is always required here, even in an unlocked parent session.
- On success: `removeActiveAdmin`, stop the DNS filter and the accessibility
  service, then `ACTION_DELETE` for the package. The system uninstall screen
  does the rest and Android deletes the app data with the package.
- If the parent cancels the system uninstall, Guardian stays installed with
  protection off and the status screen says so. That is a truthful state, not
  an error.

## Guard behavior

- Trigger: a window from a Settings package (`com.android.settings` or
  `com.samsung.android.settings`) whose class ends in `DeviceAdminAdd` or equals
  the Samsung class above. The guard is armed only while the parent's own
  "uninstall protection" switch is on, so a parent who turned it off is not
  gated.
- Class source: the window class decides first. On the SM-A155F the Samsung
  deactivation screen is an appcompat dialog, so the accessibility event reports
  `androidx.appcompat.app.AlertDialog` and the activity name never appears.
  When the window class is a generic container, the service asks
  `UsageStatsManager` for recent resumed activity class names in that package
  (up to two minutes back) and matches the last non-container Settings screen.
  It ignores a transient `DeviceAdminAdd` entry when resolving a `SubSettings`
  screen, so a VPN gear subpage is not misclassified as admin protection. It is
  package and class information only: no view is read, no text is compared, and
  no gesture is performed.
- Host: `GuardActivity`, in its own empty-affinity task excluded from recents.
  Both Accessibility and fallback starts pass `EXTRA_KIND`; the activity arms
  `GuardState` only when it actually starts, and `GuardState.showing` tracks
  whether it is resumed, so a hidden or destroyed guard cannot leave stale
  state that suppresses later fallback launches. It ignores Back and lets Home
  work.
- Copy: "Uninstall protection is on" / "Enter your parent PIN to change it.
  Turning it off lets the child remove Guardian without the parent PIN." The
  unlock button reads "Unlock settings" (or "Unlock protection" on the admin
  screen), and the grace note under it reads "After a correct PIN, settings
  stay unlocked for 60 seconds." The PIN pad is the existing gate, including
  the wrong-try lockout.
- Correct PIN: grant a per-kind 60 second grace, close the host, and return to
  Settings. The guard ignores the screen while the grace lasts, so the parent
  can finish deactivating or uninstalling. A recheck runs at expiry so leaving
  the guarded screen open does not leave it ungated after 60 seconds.
- Wrong PIN, lockout, or Back/Home: the host stays or exits to Home, and the
  Settings screen is not usable underneath.
- Guardian's own package is always allowed so the guard cannot block itself.

## Release 1.0.3 recovery build and 1.0.4 restoration

Release 1.0.3 was a temporary recovery build made while the Parent PIN was lost.
It set `UninstallProtectionPolicy.enabled = false`, hid the Device Admin card,
and called `GuardianProtection.enforceBuildPolicy()` from app launch, boot,
package replacement, Accessibility start, and Device Admin enable to remove
Guardian's own active admin component without the PIN. It deliberately did not
change app data, rules, schedules, filter settings, or the PIN hash, and the
1.0.3 release remains published and intact.

Release 1.0.4 restores normal uninstall protection:

- `UninstallProtectionPolicy.enabled` is `true` again, and the
  `enforceBuildPolicy()` cleanup and all of its call sites are removed.
- Permissions and onboarding show the Device Admin card and disclosure again;
  the status screen treats a missing admin as "Needs attention" when the
  parent's stored `uninstallProtectionWanted` is true.
- Updating in place keeps the package name, signing key, app data, PIN hash,
  rules, schedules, and filter settings. On the SM-A155F the active Device
  Admin stayed active through `adb install -r` of 1.0.4. If the admin had been
  deactivated under 1.0.3, the status screen shows Attention and the parent can
  reactivate it from Permissions after the PIN gate and disclosure.
- There is no hidden bypass or backdoor: deactivation and uninstall still pass
  through the normal system screens and the Parent PIN guard.

## Failure states

| State | Detection | UI |
| --- | --- | --- |
| Admin inactive | `DevicePolicyManager.isAdminActive` false | status check "Uninstall protection" shows a problem row and the Permissions row shows Off |
| Accessibility off | service not bound | status problem row explains the guard needs Accessibility; the OS still blocks uninstall, but the Settings guard may not gate deactivation. The UsageStats fallback is designed for the VPN settings route and is not claimed as complete Device Admin protection without Accessibility |
| Another admin app | system list | not Guardian's concern; the guard only matches the screens, not the admin list |
| Device owner or managed profile | `isDeviceOwnerApp` | out of scope for version 1; the app never provisions one |

## What this cannot do

- With Accessibility turned off, a child who reaches Android Settings may
  deactivate the admin through the Samsung deactivation screen. The OS still
  requires that visible step, the OS still refuses uninstall while the admin is
  active, and the status screen reports the weaker state.
- Safe mode, recovery, and `adb uninstall` (debug builds) bypass the admin. The
  release build has no debug flag. Quick Settings and other system-level routes
  outside the matched Settings classes are not covered.
- An OEM that hides or renames the deactivation screen can slip past the guard.
  The class list is a constant with a recorded measurement per OEM, and a miss
  fails open to the system screen rather than trapping the child.
- Device Admin is a sensitive permission. The Play listing must declare it and
  the disclosure copy stays as written in `design.md`.

## Verification plan and measured results

Measured on the SM-A155F: the Samsung deactivation screen refuses any intent
that carries `FLAG_ACTIVITY_NEW_TASK` and finishes itself (`SecDeviceAdminAdd:
Cannot start ADD_DEVICE_ADMIN as a new task`). `adb shell am start` always sets
that flag, so the screen is verified from inside Settings, never from adb. The
same screen also hides its activity name from Accessibility, which is why the
guard resolves the class from UsageStats as described above.

Verified on the SM-A155F with the 1.0.4 release build on 20 December 2026:

- Admin active, `adb shell pm uninstall com.nordev.guardian` failed with
  `DELETE_FAILED_DEVICE_POLICY_MANAGER` (exit 1) and the package stayed
  installed.
- Settings → Apps → Guardian → Uninstall showed the "Uninstall protection is
  on" guard; wrong PIN `000000` was rejected; the correct PIN reached the
  Samsung `DeviceAdminAdd` screen ("Deactivate and uninstall"). Canceling left
  the admin active and the package intact.
- Device Admin settings: wrong PIN stayed blocked; correct PIN granted 60
  seconds; Deactivate within grace deactivated the admin; status then showed
  Attention; re-activating through Review → Parent PIN gate → Permissions →
  disclosure → Activate Device Admin restored the active admin.
- In-place `adb install -r` of 1.0.4 preserved app data, schedules, settings,
  Device Admin, and VPN consent (`tun0` stayed up).
- Fallback mode (Accessibility off, Usage access and Display over other apps
  allowed) guarded the VPN settings and VPN profile pages as documented in
  `vpn-design.md`; the Device Admin fallback path itself was not re-tested.
- Not tested in this pass: actual uninstall/uninstall-cancel after Parent PIN
  (the removal screen behavior was covered in the earlier 1.0.2 pass), battery
  optimization, and reboot recovery (rebooting would lock the phone with a
  credential unavailable to the test harness). Do not report those as
  re-verified for 1.0.4.
