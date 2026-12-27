package local.quest.controllerrescue;

/** Keeps diagnostics out of the main page; original messages stay private. */
final class UiStatus {
    static long cooldownDeadline(String raw, long last) {
        if (raw.startsWith("Cooldown until ")) {
            try { return Long.parseLong(raw.substring("Cooldown until ".length())); }
            catch (NumberFormatException invalid) { return 0; }
        }
        return raw.contains("120-second") && last > 0 ? last + 120000 : 0;
    }

    static String remaining(long deadline, long now) {
        long seconds = Math.max(0, (deadline - now + 999) / 1000);
        if (seconds == 0) return "Ready when you need me.";
        return String.format(java.util.Locale.US, "Try again in %d:%02d.", seconds / 60, seconds % 60);
    }

    static String friendly(String raw) {
        long deadline = cooldownDeadline(raw, 0);
        if (deadline > 0) return remaining(deadline, System.currentTimeMillis());
        if (raw.equals("Enabling volume access")) return "Enabling volume shortcuts…";
        if (raw.equals("Disabling volume access")) return "Disabling volume shortcuts…";
        if (raw.equals("Volume access enabled; test delivery")) return "Volume access enabled. Try Test shortcuts.";
        if (raw.equals("Volume access disabled; previous accessibility state restored"))
            return "Volume shortcuts disabled. Previous accessibility settings restored.";
        if (raw.equals("Volume access already disabled")) return "Volume shortcuts are already disabled.";
        if (raw.startsWith("Volume access blocked:")) {
            if (raw.contains("Dormant accessibility services"))
                return "Other accessibility services are saved while accessibility is off. Use Double Power instead.";
            if (raw.contains("Conflicting accessibility setting"))
                return "A magnification or touch-exploration setting is active. Volume shortcuts blocked for safety.";
            return "Volume shortcuts blocked for safety. Use Double Power instead.";
        }
        if (raw.startsWith("Volume access rolled back:"))
            return "Volume shortcuts did not start and were rolled back.";
        if (raw.startsWith("Volume access rollback incomplete:"))
            return "Could not confirm rollback. Tap Disable volume access or check README recovery commands.";
        if (raw.startsWith("Volume access disable incomplete:"))
            return "Could not disable volume shortcuts. Check README ADB recovery commands.";
        if (raw.equals("Volume access saved; framework pending")) return "Access saved. Waiting for Android; try again shortly.";
        if (raw.startsWith("Volume access setup incomplete")) return "Could not confirm shortcut access. Try again.";
        if (raw.equals("Power shortcut enabled")) return "Power shortcut enabled.";
        if (raw.equals("Power shortcut disabled")) return "Power shortcut disabled.";
        if (raw.isEmpty()) return "Ready when you need me.";
        if (raw.contains("Shortcut detected")) return "Shortcut detected. No repair.";
        if (raw.contains("interrupted")) return "Check interrupted. Try a connection check.";
        if (raw.contains("Root unavailable") || raw.contains("Cannot run program"))
            return "Root needed. Enable root and allow this app, then try again.";
        if (raw.contains("120-second")) return "Wait a moment before trying again.";
        if (raw.contains("already running")) return "Working on it…";
        if (raw.contains("Checking")) return "Checking the connection…";
        if (raw.contains("Restarting")) return "Bringing them back… Tracking may pause briefly.";
        if (raw.contains("both controllers report connected")) return "Both connected.";
        if (raw.contains("paired controller reports connected")) return "Controller connected.";
        if (raw.contains("Read-only status:")) {
            if (raw.contains("active controllers=2")) return "Both connected.";
            if (raw.contains("active controllers=1")) return "One connected. Waiting for the other.";
            if (raw.contains("active controllers=0")) return "No controllers connected.";
            return "Could not verify the connection.";
        }
        if (raw.contains("awake and mounted")) return "Put on and wake the headset, then try again.";
        if (raw.contains("not a supported Quest headset")) return "This device or OS version is not supported.";
        if (raw.contains("SyncBoss firmware update")) return "SyncBoss firmware update in progress. Try again after it finishes.";
        if (raw.contains("is not running; repair stopped")) return "Sensor service is not running on this build. No restart requested.";
        if (raw.contains("Controller stack (OVRRemoteService")) return "Controller service not detected on this build. No restart requested.";
        if (raw.contains("supports only")) return "This system version is not supported yet.";
        if (raw.contains("Accessibility settings")) return "Shortcut settings are unavailable here.";
        if (raw.contains("Partial recovery")) return "Could not confirm both controllers. Try a connection check.";
        return "Could not finish. Try a connection check.";
    }
}
