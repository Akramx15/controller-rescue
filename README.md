# Controller Rescue

Tiny root app for Meta Quest to reconnect dropped controllers without re-pairing them.

**[Download APK](https://github.com/Akramx15/controller-rescue/releases/latest)**

## What it does

- Restarts `vendor.oculus.sensors-hal-1-0` to bring stuck controllers back while keeping pairing intact.
- Checks root, connection status, and whether a SyncBoss firmware update is active before doing anything.
- Supports Quest 2, Quest Pro, Quest 3, and Quest 3S on Android 12L–15 (API 32–35). Tested directly on Quest 3.
- Includes optional **Double Power** (LSPosed/Vector) and **Volume Up / Down** (Accessibility) shortcuts, plus a test mode that doesn't trigger a restart.

## Setup

Install the APK and grant root access. The main screen shows live status for **Root**, **LSPosed / Vector**, **Accessibility**, and your **Headset**.

Manual recovery (**Bring controllers back**) only needs root — both shortcuts are optional.

### Double Power (LSPosed / Vector) — Recommended

1. Enable **Controller Rescue** in LSPosed or Vector for **System Framework** (`system/0`).
2. Reboot the headset (re-apply temp root if you use one).
3. Flip **Double Power** on in the app.

This never touches Android Accessibility. Everything lives in one APK now — if you're coming from v0.2.x, uninstall the old **Controller Rescue · Power** app and reboot first. [More details](docs/power.md).

### Volume Keys (Accessibility) — Optional

If you don't use LSPosed/Vector, you can tap **Enable volume access** and toggle **Double Volume Up** and/or **Double Volume Down**.

> **Heads-up for Quest 3 / Horizon OS:** Android Accessibility can sometimes zoom or shift system panels and break pointer input. Setup checks for existing magnification/touch-exploration flags, keeps other services intact, and rolls back if binding fails. Use **Double Power** if you'd rather avoid Accessibility completely.

If panels ever act up, disable it over ADB:

```sh
adb shell am get-current-user
adb shell settings --user 0 put secure accessibility_enabled 0
```

Replace `0` if `am get-current-user` returns a different user ID. If you don't rely on another accessibility app (like QGO), clear the saved list too:

```sh
adb shell settings --user 0 delete secure enabled_accessibility_services
```

If scaling stays stuck after disabling, reset magnification and reboot:

```sh
adb shell settings --user 0 put secure accessibility_display_magnification_enabled 0
adb shell settings --user 0 put secure touch_exploration_enabled 0
adb shell settings put system font_scale 1.0
adb reboot
```

## Notes

- Tracking pauses briefly while the sensor service restarts.
- Cooldown is 2 minutes, and it only starts when a restart actually runs.
- Aborts automatically if `/data/local/tmp/fw-init-syncboss.lck` exists so firmware updates aren't interrupted.
- Fully offline: no internet permission, analytics, or uploads. Keeps the last 10 logs locally.

[Build from source](docs/build.md) · [MIT](LICENSE)

Unofficial project, not affiliated with Meta.
