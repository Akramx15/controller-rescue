package local.quest.controllerrescue;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Explicit user-requested opt-in/opt-out with preflight checks, snapshot, and rollback. */
final class AccessibilitySetup {
    private static final String PREFS = "prefs";
    private static final String SNAP_VALID = "a11ySnapshotValid";
    private static final String SNAP_SERVICES = "a11yPrevServices";
    private static final String SNAP_ENABLED = "a11yPrevEnabled";
    private static final String SNAP_USER = "a11yPrevUser";
    private static final String SNAP_FLIPPED_GLOBAL = "a11yFlippedGlobal";
    private static boolean inFlight;

    static boolean hasSnapshot(Context context) {
        return context.getSharedPreferences(PREFS, 0).getBoolean(SNAP_VALID, false);
    }

    static boolean isActive(Context context) {
        return VolumeService.connected || hasSnapshot(context);
    }

    static synchronized void enable(Context context, Runnable completion) {
        Context app = context.getApplicationContext();
        if (inFlight) { post(app, completion); return; }
        inFlight = true;
        Rescue.message(app, "Enabling volume access");
        new Thread(() -> {
            File dir = null;
            String user = null;
            String original = null;
            String enabledBefore = null;
            boolean createdSnapshot = false;
            boolean listWritten = false;
            boolean globalWritten = false;
            try {
                dir = new File(app.getFilesDir(), "accessibility-setup");
                dir.mkdirs();
                user = verifyRootAndUser(dir);
                Rescue.recordRootState(app, true);
                String prefix = "settings --user " + user;
                original = read(dir, "before", prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES);
                enabledBefore = AccessibilityPolicy.validateEnabledFlag(
                        read(dir, "enabled-before", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED));
                Map<String, String> flags = readConflictingFlags(dir, prefix);
                String blockReason = AccessibilityPolicy.enableBlockReason(enabledBefore, original, flags);
                if (blockReason != null) {
                    Rescue.message(app, "Volume access blocked: " + blockReason);
                    return;
                }
                Set<String> previous = AccessibilityPolicy.parse(original);
                String merged = AccessibilityPolicy.append(original);
                boolean willFlipGlobal = !AccessibilityPolicy.isEnabledFlag(enabledBefore);
                // Recheck both keys right before mutating so concurrent changes are never overwritten.
                String recheckServices = read(dir, "recheck", prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES);
                String recheckEnabled = AccessibilityPolicy.validateEnabledFlag(
                        read(dir, "enabled-recheck", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED));
                if (!original.equals(recheckServices) || !enabledBefore.equals(recheckEnabled)) {
                    throw new Exception("Accessibility changed during setup; try again.");
                }
                SharedPreferences prefs = app.getSharedPreferences(PREFS, 0);
                if (!prefs.getBoolean(SNAP_VALID, false)) {
                    prefs.edit()
                            .putBoolean(SNAP_VALID, true)
                            .putString(SNAP_SERVICES, original)
                            .putString(SNAP_ENABLED, enabledBefore)
                            .putString(SNAP_USER, user)
                            .putBoolean(SNAP_FLIPPED_GLOBAL, willFlipGlobal)
                            .commit();
                    createdSnapshot = true;
                }
                if (!original.equals(merged)) {
                    read(dir, "write-list", AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_SERVICES, merged));
                    listWritten = true;
                }
                if (willFlipGlobal) {
                    read(dir, "enable", AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_ENABLED, "1"));
                    globalWritten = true;
                }
                Set<String> actual = AccessibilityPolicy.parse(
                        read(dir, "after", prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES));
                String enabledAfter = read(dir, "enabled-after", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED);
                if (!AccessibilityPolicy.preserves(previous, actual)
                        || !AccessibilityPolicy.containsSelf(actual)
                        || !AccessibilityPolicy.isEnabledFlag(enabledAfter)) {
                    throw new Exception("Accessibility verification failed.");
                }
                for (int attempt = 0; attempt < 12 && !VolumeService.connected; attempt++) {
                    Thread.sleep(500);
                }
                captureDiagnostics(dir, "framework");
                if (!VolumeService.connected) {
                    throw new Exception("Volume service did not bind within 6 seconds.");
                }
                Rescue.message(app, "Volume access enabled; test delivery");
            } catch (Exception exception) {
                String detail = exception.getMessage() == null ? exception.toString() : exception.getMessage();
                if (listWritten || globalWritten) {
                    boolean restored = rollback(dir, user, original, enabledBefore, listWritten, globalWritten);
                    if (restored) {
                        if (createdSnapshot) clearSnapshot(app);
                        Rescue.message(app, "Volume access rolled back: " + detail);
                    } else {
                        Rescue.message(app, "Volume access rollback incomplete: " + detail);
                    }
                } else {
                    if (createdSnapshot) clearSnapshot(app);
                    boolean rootMissing = detail.contains("Root unavailable") || detail.contains("Cannot run program");
                    if (rootMissing) Rescue.recordRootState(app, false);
                    Rescue.message(app, rootMissing
                            ? "Root unavailable" : "Volume access setup incomplete: " + detail);
                }
            } finally {
                synchronized (AccessibilitySetup.class) { inFlight = false; }
                post(app, completion);
            }
        }, "accessibility-setup").start();
    }

    static synchronized void disable(Context context, Runnable completion) {
        Context app = context.getApplicationContext();
        if (inFlight) { post(app, completion); return; }
        inFlight = true;
        Rescue.message(app, "Disabling volume access");
        new Thread(() -> {
            try {
                File dir = new File(app.getFilesDir(), "accessibility-disable");
                dir.mkdirs();
                String user = verifyRootAndUser(dir);
                Rescue.recordRootState(app, true);
                String prefix = "settings --user " + user;
                String current = read(dir, "before", prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES);
                String currentEnabled = AccessibilityPolicy.validateEnabledFlag(
                        read(dir, "enabled-before", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED));
                Set<String> before = AccessibilityPolicy.parse(current);
                String remaining = AccessibilityPolicy.remove(current);
                SharedPreferences prefs = app.getSharedPreferences(PREFS, 0);
                boolean flippedGlobal = prefs.getBoolean(SNAP_VALID, false)
                        && user.equals(prefs.getString(SNAP_USER, ""))
                        && prefs.getBoolean(SNAP_FLIPPED_GLOBAL, false);
                boolean listChanged = AccessibilityPolicy.containsSelf(before);
                String targetEnabled = (listChanged || (remaining.isEmpty() && flippedGlobal))
                        ? AccessibilityPolicy.restoreEnabledValue(currentEnabled, remaining)
                        : null;
                boolean globalChanged = targetEnabled != null && !targetEnabled.equals(currentEnabled)
                        && !(targetEnabled.equals("0") && (currentEnabled.isEmpty() || currentEnabled.equals("null")));
                if (!listChanged && !globalChanged) {
                    clearSnapshot(app);
                    Rescue.message(app, "Volume access already disabled");
                    return;
                }
                String recheckServices = read(dir, "recheck", prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES);
                String recheckEnabled = AccessibilityPolicy.validateEnabledFlag(
                        read(dir, "enabled-recheck", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED));
                if (!current.equals(recheckServices) || !currentEnabled.equals(recheckEnabled)) {
                    throw new Exception("Accessibility changed during disable; try again.");
                }
                // Drop accessibility_enabled first when turning it off so input filtering stops immediately.
                if (globalChanged && "0".equals(targetEnabled)) {
                    read(dir, "disable-global",
                            AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_ENABLED, "0"));
                }
                if (listChanged) {
                    String writeCmd = remaining.isEmpty()
                            ? AccessibilityPolicy.clearServicesCommand(user)
                            : AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_SERVICES, remaining);
                    read(dir, "write-list", writeCmd);
                }
                if (globalChanged && "1".equals(targetEnabled)) {
                    read(dir, "restore-global",
                            AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_ENABLED, "1"));
                }
                Set<String> actual = AccessibilityPolicy.parse(
                        read(dir, "after", prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES));
                String enabledAfter = AccessibilityPolicy.validateEnabledFlag(
                        read(dir, "enabled-after", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED));
                if (AccessibilityPolicy.containsSelf(actual)
                        || !AccessibilityPolicy.preservesWithoutSelf(before, actual)
                        || (targetEnabled != null && !targetEnabled.equals(enabledAfter)
                        && !(targetEnabled.equals("0") && (enabledAfter.isEmpty() || enabledAfter.equals("null"))))) {
                    throw new Exception("Disable verification failed.");
                }
                for (int attempt = 0; attempt < 6 && VolumeService.connected; attempt++) {
                    Thread.sleep(500);
                }
                captureDiagnostics(dir, "framework-after-disable");
                clearSnapshot(app);
                Rescue.message(app, "Volume access disabled; previous accessibility state restored");
            } catch (Exception exception) {
                String detail = exception.getMessage() == null ? exception.toString() : exception.getMessage();
                boolean rootMissing = detail.contains("Root unavailable") || detail.contains("Cannot run program");
                if (rootMissing) Rescue.recordRootState(app, false);
                Rescue.message(app, rootMissing
                        ? "Root unavailable" : "Volume access disable incomplete: " + detail);
            } finally {
                synchronized (AccessibilitySetup.class) { inFlight = false; }
                post(app, completion);
            }
        }, "accessibility-disable").start();
    }

    private static boolean rollback(File dir, String user, String original, String enabledBefore,
                                    boolean listWritten, boolean globalWritten) {
        try {
            String prefix = "settings --user " + user;
            if (globalWritten) {
                read(dir, "rollback-enabled",
                        AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_ENABLED, enabledBefore));
            }
            if (listWritten) {
                read(dir, "rollback-list",
                        AccessibilityPolicy.settingsWriteCommand(user, AccessibilityPolicy.KEY_SERVICES, original));
            }
            String actualServices = read(dir, "rollback-after-list",
                    prefix + " get secure " + AccessibilityPolicy.KEY_SERVICES);
            String actualEnabled = AccessibilityPolicy.validateEnabledFlag(
                    read(dir, "rollback-after-enabled", prefix + " get secure " + AccessibilityPolicy.KEY_ENABLED));
            boolean servicesMatch = matchesStoredValue(original, actualServices);
            boolean enabledMatch = matchesStoredValue(enabledBefore, actualEnabled);
            return servicesMatch && enabledMatch;
        } catch (Exception rollbackFailure) {
            return false;
        }
    }

    private static boolean matchesStoredValue(String expected, String actual) {
        String e = expected == null ? "null" : expected.trim();
        String a = actual == null ? "null" : actual.trim();
        if (e.equals(a)) return true;
        return (e.isEmpty() || e.equals("null")) && (a.isEmpty() || a.equals("null"));
    }

    private static Map<String, String> readConflictingFlags(File dir, String prefix) {
        Map<String, String> values = new LinkedHashMap<>();
        for (String flag : AccessibilityPolicy.CONFLICTING_SECURE_FLAGS) {
            try {
                Rescue.Result result = Rescue.run(dir, "flag-" + flag, prefix + " get secure " + flag);
                if (result.exit == 0) values.put(flag, result.text.trim());
            } catch (Exception optionalReadFailure) {
                // Non-critical diagnostic flag read; core keys remain strictly verified.
            }
        }
        return values;
    }

    private static String verifyRootAndUser(File dir) throws Exception {
        Rescue.Result uid = Rescue.run(dir, "root", "id -u");
        if (uid.exit != 0 || !uid.text.trim().equals("0")) throw new Exception("Root unavailable");
        String user = AccessibilityPolicy.user(read(dir, "current-user", "am get-current-user"));
        if (Integer.parseInt(user) != android.os.Process.myUid() / 100000) {
            throw new Exception("Current user differs from this app user; no changes made.");
        }
        return user;
    }

    private static void clearSnapshot(Context app) {
        app.getSharedPreferences(PREFS, 0).edit()
                .remove(SNAP_VALID)
                .remove(SNAP_SERVICES)
                .remove(SNAP_ENABLED)
                .remove(SNAP_USER)
                .remove(SNAP_FLIPPED_GLOBAL)
                .commit();
    }

    private static void captureDiagnostics(File dir, String label) {
        try { Rescue.run(dir, label, "dumpsys accessibility"); }
        catch (Exception optionalDiagnosticFailure) { /* Verification does not depend on dumpsys. */ }
    }

    private static void post(Context app, Runnable completion) {
        new android.os.Handler(app.getMainLooper()).post(completion);
    }

    private static String read(File dir, String label, String command) throws Exception {
        Rescue.Result result = Rescue.run(dir, label, command);
        if (result.exit != 0) throw new Exception("Command failed: " + label);
        return result.text.trim();
    }
}
