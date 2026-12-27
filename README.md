# Controller Rescue

Controllers on a break? Bring them back.

One small app for rooted Quest 3. One button to recover the connection.

**[Download the APK](https://github.com/Akramx15/controller-rescue/releases)**

## A little help

- Recover your controllers without clearing pairing.
- Check whether both are connected.
- Double-press Power (recommended on Quest 3) or Volume Up / Volume Down to run a repair.
- Test shortcuts without running a repair.

## Set it up

Install **Controller Rescue** and grant it root access.

Starting with **v0.4.0**, the main screen shows everything up front:

- **Permissions & Status card:** Live read-only status for **Root access (Required)**, **LSPosed / Vector (Optional)**, **Android Accessibility (Optional)**, and **Headset build compatibility**.
- **Shortcut mode cards:** Choose **Double Power · LSPosed / Vector (Recommended)** or **Volume Keys · Accessibility (Caution · Quest 3)** right from the main screen — no buried Settings dialog.
- **Built-in ADB recovery help:** Tap **ADB recovery help** on the main card anytime to view Quest 3 accessibility recovery commands.

Manual recovery (**Bring controllers back**) needs **Root only** — both shortcut modes are optional.

### Recommended shortcut: Double Power (LSPosed / Vector)

For Power, enable **Controller Rescue** in LSPosed/Vector for **System Framework / Android System**, reboot the headset normally, then turn on **Double Power** on the main screen. Two quick presses keep the screen awake and request recovery. LSPosed is only needed for this shortcut, and it never enables Android Accessibility.

**Everything is in one APK.** If you used v0.2.x, turn off Double Power, disable and uninstall **Controller Rescue · Power**, then activate the updated app in LSPosed and reboot normally before turning Power back on. Your main app settings stay with you. [Power setup details](docs/power.md).

### Optional: Volume shortcuts (Android Accessibility)

In the **Volume Keys · Accessibility** card, tap **Enable volume access**, read the warning dialog, then toggle **Double Volume Up** and/or **Double Volume Down**. Turn them off anytime with **Disable volume access** on the card (or **Disable volume access now** on the top card while active).

> **Quest 3 Horizon OS warning ([issue #1](https://github.com/Akramx15/controller-rescue/issues/1)):** Volume shortcuts rely on `AccessibilityService` with `flagRequestFilterKeyEvents`, which requires `accessibility_enabled=1` and attaches Android's `AccessibilityInputFilter`. On Quest 3 build `52433670036000520`, active Accessibility Services have been reported to enlarge or offset Horizon OS panels and block pointer input. Starting with v0.3.1, setup drops the unused `typeWindowStateChanged` event subscription, blocks enabling when dormant services or magnification/touch-exploration flags are already set, snapshots previous settings, automatically rolls back if binding fails, and provides a one-tap disable button that removes only Controller Rescue while keeping other services intact. If you do not want Android Accessibility active at all, use **Double Power (LSPosed)** instead. (A `/dev/input` root reader is intentionally not shipped yet because Quest 3 input-node behavior has not been verified on hardware.)

## Quest 3 accessibility recovery (ADB)

If Horizon OS panels become enlarged, offset, or unreachable after enabling volume shortcuts, connect over ADB and check the current values first:

```sh
adb shell am get-current-user
adb shell settings --user 0 get secure accessibility_enabled
adb shell settings --user 0 get secure enabled_accessibility_services
adb shell settings --user 0 get secure accessibility_display_magnification_enabled
adb shell settings --user 0 get secure touch_exploration_enabled
```

Replace `0` with your user ID if `am get-current-user` prints another number.

Turn off global accessibility immediately (stops the key filter without deleting other saved services):

```sh
adb shell settings --user 0 put secure accessibility_enabled 0
```

Clear `enabled_accessibility_services` if you do not use another accessibility app (such as Quest Games Optimizer):

```sh
adb shell settings --user 0 delete secure enabled_accessibility_services
```

If you want to keep another service, write back only that service's component string instead of deleting the whole key, then set `accessibility_enabled 1` only if you know that service works on your build.

If panels stay enlarged or offset after disabling accessibility, reset magnification and font scaling, then reboot the headset:

```sh
adb shell settings --user 0 put secure accessibility_display_magnification_enabled 0
adb shell settings --user 0 put secure touch_exploration_enabled 0
adb shell settings put system font_scale 1.0
adb reboot
```

## Before you tap

Requires root. Starting with **v0.4.1**, **Controller Rescue** supports **Quest 2, Quest Pro, Quest 3, and Quest 3S** on **Android 12L–15 (API 32–35)** using runtime capability checks instead of locking to a single build:

- **Verified:** Quest 3 on build `52433670036000520` (API 34).
- **Compatible:** Other Quest Horizon OS builds on API 32–35 — repairs only run if the headset is awake/mounted, `vendor.oculus.sensors-hal-1-0` is running, and `OVRRemoteService` (`ControllerGlue`) is present.
- **Safety & speed:** Preflight and status checks run in a single batched `su` call, abort safely if a SyncBoss firmware update lock (`/data/local/tmp/fw-init-syncboss.lck`) is present, start the two-minute cooldown only when a restart actually executes, poll adaptively starting at `3.5s` (up to `4` checks / `12s`, supporting single-controller setups), and validate the full `PhoneWindowManager` / `KeyCombinationManager` / `GestureLauncherService` contract once at boot with a 3-error auto-disarm circuit breaker.

Recovery briefly pauses tracking. It restarts the existing sensor service; it does not change firmware or clear pairing. This is a recovery tool, not a proven cure for the underlying fault.

Repairs have a two-minute cooldown, with a countdown when you try again early. Nothing runs automatically when the timer ends. If verification is interrupted, use **Check connection**.

No network permission, analytics, or uploads. Up to ten recovery logs stay on your headset.

[Build from source](docs/build.md) · [MIT license](LICENSE)

Unofficial. Not affiliated with Meta. Controllers deserve shorter breaks.
