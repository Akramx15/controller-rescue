package local.quest.controllerrescue;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Strict component-list and settings policy; prevents shell injection and unsafe enables. */
final class AccessibilityPolicy {
    static final String COMPONENT = "local.quest.controllerrescue/local.quest.controllerrescue.VolumeService";
    static final String SHORT_COMPONENT = "local.quest.controllerrescue/.VolumeService";
    static final String KEY_SERVICES = "enabled_accessibility_services";
    static final String KEY_ENABLED = "accessibility_enabled";
    static final String[] CONFLICTING_SECURE_FLAGS = {
            "accessibility_display_magnification_enabled",
            "accessibility_display_magnification_navbar_enabled",
            "accessibility_magnification_activated",
            "touch_exploration_enabled",
            "accessibility_display_inversion_enabled"
    };

    static Set<String> parse(String value) {
        Set<String> entries = new LinkedHashSet<>();
        if (value == null) return entries;
        String text = value.trim();
        if (text.isEmpty() || text.equals("null")) return entries;
        for (String entry : text.split(":", -1)) {
            if (!entry.matches("[A-Za-z0-9_.$]+/[A-Za-z0-9_.$]+")) {
                throw new IllegalArgumentException("Unexpected accessibility service list; no changes made.");
            }
            entries.add(entry);
        }
        return entries;
    }

    static Set<String> canonical(Set<String> entries) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String entry : entries) {
            normalized.add(canonicalEntry(entry));
        }
        return normalized;
    }

    private static String canonicalEntry(String entry) {
        int slash = entry.indexOf('/');
        String packageName = entry.substring(0, slash);
        String className = entry.substring(slash + 1);
        return packageName + "/" + (className.startsWith(".") ? packageName + className : className);
    }

    static boolean isSelf(String entry) {
        return COMPONENT.equals(canonicalEntry(entry));
    }

    static boolean containsSelf(Set<String> entries) {
        return canonical(entries).contains(COMPONENT);
    }

    static boolean preserves(Set<String> before, Set<String> after) {
        return canonical(after).containsAll(canonical(before));
    }

    static boolean preservesWithoutSelf(Set<String> before, Set<String> after) {
        Set<String> expected = canonical(before);
        expected.remove(COMPONENT);
        return canonical(after).containsAll(expected);
    }

    static String append(String value) {
        Set<String> entries = parse(value);
        if (!containsSelf(entries)) entries.add(COMPONENT);
        return String.join(":", entries);
    }

    static String remove(String value) {
        Set<String> entries = parse(value);
        Set<String> remaining = new LinkedHashSet<>();
        for (String entry : entries) {
            if (!isSelf(entry)) remaining.add(entry);
        }
        return String.join(":", remaining);
    }

    static boolean hasOtherServices(String value) {
        return !remove(value).isEmpty();
    }

    static String validateEnabledFlag(String value) {
        if (value == null) return "null";
        String text = value.trim();
        if (text.isEmpty() || text.equals("null") || text.equals("0") || text.equals("1")) return text;
        throw new IllegalArgumentException("Unexpected accessibility_enabled value; no changes made.");
    }

    static boolean isEnabledFlag(String value) {
        return "1".equals(validateEnabledFlag(value));
    }

    /**
     * Blocks enabling VolumeService when flipping accessibility_enabled=1 would activate
     * dormant services or when known magnification/touch-exploration flags are set.
     */
    static String enableBlockReason(String currentEnabled, String currentServices,
                                      Map<String, String> secureFlags) {
        boolean alreadyEnabled = isEnabledFlag(currentEnabled);
        if (!alreadyEnabled && hasOtherServices(currentServices)) {
            return "Dormant accessibility services are saved while accessibility_enabled is off; refusing to turn them on.";
        }
        if (secureFlags != null) {
            for (String flag : CONFLICTING_SECURE_FLAGS) {
                String raw = secureFlags.get(flag);
                if (raw != null && raw.trim().equals("1")) {
                    return "Conflicting accessibility setting is active (" + flag + "); refusing to enable volume shortcuts.";
                }
            }
        }
        return null;
    }

    static String restoreEnabledValue(String currentEnabled, String remainingServices) {
        if (parse(remainingServices).isEmpty()) return "0";
        return isEnabledFlag(currentEnabled) ? "1" : "0";
    }

    static String settingsWriteCommand(String user, String key, String value) {
        String validUser = user(user);
        if (!KEY_SERVICES.equals(key) && !KEY_ENABLED.equals(key)) {
            throw new IllegalArgumentException("Disallowed accessibility setting key.");
        }
        if (value == null || "null".equals(value.trim())) {
            return "settings --user " + validUser + " delete secure " + key;
        }
        return "settings --user " + validUser + " put secure " + key + " " + quote(value);
    }

    static String clearServicesCommand(String user) {
        return settingsWriteCommand(user, KEY_SERVICES, null);
    }

    static String quote(String value) {
        return "'" + value.replace("'", "'\\''") + "'";
    }

    static String user(String value) {
        if (value == null) throw new IllegalArgumentException("Cannot identify current Android user.");
        String user = value.trim();
        if (!user.matches("[0-9]{1,6}")) throw new IllegalArgumentException("Cannot identify current Android user.");
        return user;
    }
}
