package local.quest.controllerrescue;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class AccessibilityPolicyTest {
    private static int checks;

    private static void expect(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expectThrows(Runnable action, String message) {
        checks++;
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalArgumentException expected) {
            // Expected strict rejection.
        }
    }

    public static void main(String[] args) {
        String qgo = "com.anagan.qgo/com.anagan.qgo.service.AppChangeDetectionService";
        String shortQgo = "com.anagan.qgo/.service.AppChangeDetectionService";
        String shortSelf = AccessibilityPolicy.SHORT_COMPONENT;
        String self = AccessibilityPolicy.COMPONENT;

        // Append and preservation rules.
        expect(AccessibilityPolicy.append(qgo).equals(qgo + ":" + self), "QGO preserved");
        expect(AccessibilityPolicy.append("null").equals(self), "unset string");
        expect(AccessibilityPolicy.append("").equals(self), "empty string");
        expect(AccessibilityPolicy.append(null).equals(self), "null string");
        expect(AccessibilityPolicy.append(shortSelf).equals(shortSelf), "no alias duplicate");
        expect(AccessibilityPolicy.append(self).equals(self), "idempotent");
        expect(AccessibilityPolicy.append(shortQgo).startsWith(shortQgo + ":"), "raw write spelling preserved");

        // Strict parsing against injection and malformed separators.
        for (String bad : new String[]{
                "foo/bar;reboot", "foo/$(id)", "foo/bar:'x'", "foo/bar\nreboot",
                "foo/.Bar:", ":foo/.Bar", "foo/.Bar::baz/.Qux", "noslash", "a/b/c"
        }) {
            expectThrows(() -> AccessibilityPolicy.append(bad), "unsafe accepted: " + bad);
        }
        expectThrows(() -> AccessibilityPolicy.user("0;reboot"), "bad user semicolon");
        expectThrows(() -> AccessibilityPolicy.user("-1"), "negative user");
        expectThrows(() -> AccessibilityPolicy.user(""), "empty user");
        expectThrows(() -> AccessibilityPolicy.user(null), "null user");
        expectThrows(() -> AccessibilityPolicy.user("1234567"), "oversized user");
        expect(AccessibilityPolicy.user("10\n").equals("10"), "user trim");

        // Canonical equivalence and self detection.
        expect(AccessibilityPolicy.preserves(AccessibilityPolicy.parse(shortQgo), AccessibilityPolicy.parse(qgo)),
                "normalized QGO retained");
        expect(AccessibilityPolicy.preserves(AccessibilityPolicy.parse(qgo), AccessibilityPolicy.parse(shortQgo)),
                "reverse alias equivalence");
        expect(!AccessibilityPolicy.preserves(AccessibilityPolicy.parse(qgo), AccessibilityPolicy.parse(self)),
                "removed QGO must fail");
        expect(AccessibilityPolicy.containsSelf(AccessibilityPolicy.parse(self)), "contains full self");
        expect(AccessibilityPolicy.containsSelf(AccessibilityPolicy.parse(shortSelf)), "contains short self");
        expect(AccessibilityPolicy.containsSelf(AccessibilityPolicy.parse(qgo + ":" + shortSelf)),
                "contains self among others");
        expect(!AccessibilityPolicy.containsSelf(AccessibilityPolicy.parse(qgo)), "does not contain self");
        expect(AccessibilityPolicy.preservesWithoutSelf(
                AccessibilityPolicy.parse(shortQgo + ":" + shortSelf), AccessibilityPolicy.parse(qgo)),
                "preserves other service after removing self");
        expect(!AccessibilityPolicy.preservesWithoutSelf(
                AccessibilityPolicy.parse(qgo + ":" + self), AccessibilityPolicy.parse("")),
                "detects dropped unrelated service");

        // Remove rules (never drop unrelated services, handle both aliases).
        expect(AccessibilityPolicy.remove(self).equals(""), "remove sole full self");
        expect(AccessibilityPolicy.remove(shortSelf).equals(""), "remove sole short self");
        expect(AccessibilityPolicy.remove(qgo + ":" + self).equals(qgo), "remove trailing full self");
        expect(AccessibilityPolicy.remove(shortSelf + ":" + shortQgo).equals(shortQgo), "remove leading short self");
        expect(AccessibilityPolicy.remove(shortQgo + ":" + shortSelf + ":" + self).equals(shortQgo),
                "remove both aliases");
        expect(AccessibilityPolicy.remove(qgo).equals(qgo), "leave unrelated service untouched");
        expect(AccessibilityPolicy.remove("null").equals(""), "remove from null string");
        expect(AccessibilityPolicy.remove("").equals(""), "remove from empty string");
        expect(AccessibilityPolicy.hasOtherServices(qgo), "detects other service");
        expect(!AccessibilityPolicy.hasOtherServices(self), "self only is not other service");
        expect(!AccessibilityPolicy.hasOtherServices("null"), "null has no other service");

        // Global accessibility_enabled validation.
        expect(AccessibilityPolicy.isEnabledFlag("1"), "enabled 1");
        expect(AccessibilityPolicy.isEnabledFlag(" 1\n"), "enabled 1 trimmed");
        expect(!AccessibilityPolicy.isEnabledFlag("0"), "enabled 0");
        expect(!AccessibilityPolicy.isEnabledFlag("null"), "enabled null");
        expect(!AccessibilityPolicy.isEnabledFlag(""), "enabled empty");
        expect(!AccessibilityPolicy.isEnabledFlag(null), "enabled java null");
        for (String bad : new String[]{"2", "true", "1;reboot", "-1"}) {
            expectThrows(() -> AccessibilityPolicy.validateEnabledFlag(bad), "bad enabled flag: " + bad);
        }

        // Preflight blocking against dormant services and conflicting magnification/touch flags.
        Map<String, String> cleanFlags = new LinkedHashMap<>();
        for (String flag : AccessibilityPolicy.CONFLICTING_SECURE_FLAGS) cleanFlags.put(flag, "0");
        expect(AccessibilityPolicy.enableBlockReason("0", "null", cleanFlags) == null, "clean off state allowed");
        expect(AccessibilityPolicy.enableBlockReason("0", self, cleanFlags) == null, "self-only dormant allowed");
        expect(AccessibilityPolicy.enableBlockReason("1", qgo, cleanFlags) == null, "active QGO with clean flags allowed");
        expect(AccessibilityPolicy.enableBlockReason("0", qgo, cleanFlags) != null,
                "dormant other service must block global flip");
        for (String flag : AccessibilityPolicy.CONFLICTING_SECURE_FLAGS) {
            Map<String, String> activeFlag = new LinkedHashMap<>(cleanFlags);
            activeFlag.put(flag, "1");
            String offReason = AccessibilityPolicy.enableBlockReason("0", "null", activeFlag);
            String onReason = AccessibilityPolicy.enableBlockReason("1", qgo, activeFlag);
            expect(offReason != null && offReason.contains(flag), "blocked while off for " + flag);
            expect(onReason != null && onReason.contains(flag), "blocked while on for " + flag);
        }
        expect(AccessibilityPolicy.enableBlockReason("null", "null", Collections.emptyMap()) == null,
                "missing flags allowed when clean");
        expectThrows(() -> AccessibilityPolicy.enableBlockReason("2", "null", cleanFlags),
                "malformed enabled flag rejected in preflight");

        // Restore policy preserves other active/inactive services and clears dangling global 1.
        expect(AccessibilityPolicy.restoreEnabledValue("1", qgo).equals("1"), "keep 1 when QGO remains");
        expect(AccessibilityPolicy.restoreEnabledValue("0", qgo).equals("0"), "keep 0 when QGO remains");
        expect(AccessibilityPolicy.restoreEnabledValue("1", "").equals("0"), "clear dangling 1 when empty");
        expect(AccessibilityPolicy.restoreEnabledValue("0", "").equals("0"), "stay 0 when empty");
        expect(AccessibilityPolicy.restoreEnabledValue("null", "").equals("0"), "null becomes 0 when empty");
        expect(AccessibilityPolicy.restoreEnabledValue("1", qgo + ":" + shortQgo).equals("1"),
                "keep 1 for multiple remaining");

        // Safe command builder and shell quoting.
        expect(AccessibilityPolicy.settingsWriteCommand("0", AccessibilityPolicy.KEY_SERVICES, qgo)
                .equals("settings --user 0 put secure enabled_accessibility_services '" + qgo + "'"),
                "put services command");
        expect(AccessibilityPolicy.settingsWriteCommand("10\n", AccessibilityPolicy.KEY_ENABLED, "0")
                .equals("settings --user 10 put secure accessibility_enabled '0'"),
                "put enabled command");
        expect(AccessibilityPolicy.settingsWriteCommand("0", AccessibilityPolicy.KEY_SERVICES, "null")
                .equals("settings --user 0 delete secure enabled_accessibility_services"),
                "delete null string");
        expect(AccessibilityPolicy.settingsWriteCommand("0", AccessibilityPolicy.KEY_SERVICES, null)
                .equals("settings --user 0 delete secure enabled_accessibility_services"),
                "delete java null");
        expect(AccessibilityPolicy.clearServicesCommand("0")
                .equals("settings --user 0 delete secure enabled_accessibility_services"),
                "clear helper uses delete");
        expect(AccessibilityPolicy.quote("a'b").equals("'a'\\''b'"), "single quote escaping");
        expectThrows(() -> AccessibilityPolicy.settingsWriteCommand("0", "accessibility_display_magnification_enabled", "0"),
                "disallow unapproved setting key");
        expectThrows(() -> AccessibilityPolicy.settingsWriteCommand("0;id", AccessibilityPolicy.KEY_ENABLED, "0"),
                "disallow injected user in command");

        System.out.println("Accessibility policy: " + checks + " checks passed");
    }
}
