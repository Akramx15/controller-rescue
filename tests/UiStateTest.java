package local.quest.controllerrescue;

import local.quest.controllerpowerhook.PowerPolicy;

public class UiStateTest {
    private static int checks;

    private static void expect(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expectBadge(UiState.Badge badge, String label, UiState.Tone tone, String context) {
        expect(label.equals(badge.label), context + " label: got " + badge.label);
        expect(tone == badge.tone, context + " tone: got " + badge.tone);
    }

    public static void main(String[] args) {
        expectBadge(UiState.rootBadge("granted"), "Verified", UiState.Tone.OK, "root granted");
        expectBadge(UiState.rootBadge("denied"), "Not granted", UiState.Tone.WARN, "root denied");
        expectBadge(UiState.rootBadge(""), "Tap Check", UiState.Tone.NEUTRAL, "root empty");
        expectBadge(UiState.rootBadge(null), "Tap Check", UiState.Tone.NEUTRAL, "root null");

        expectBadge(UiState.powerBadge(true, true, true), "Remove old companion", UiState.Tone.WARN, "power legacy");
        expectBadge(UiState.powerBadge(true, true, false), "Enabled", UiState.Tone.OK, "power enabled");
        expectBadge(UiState.powerBadge(true, false, false), "Out of sync", UiState.Tone.WARN, "power pref only");
        expectBadge(UiState.powerBadge(false, true, false), "Out of sync", UiState.Tone.WARN, "power flag only");
        expectBadge(UiState.powerBadge(false, false, false), "Off", UiState.Tone.NEUTRAL, "power off");

        expectBadge(UiState.accessibilityBadge(true, false, false), "Active", UiState.Tone.WARN, "a11y active");
        expectBadge(UiState.accessibilityBadge(false, true, false), "Saved / Pending", UiState.Tone.WARN, "a11y snapshot");
        expectBadge(UiState.accessibilityBadge(false, false, true), "Saved / Pending", UiState.Tone.WARN, "a11y system");
        expectBadge(UiState.accessibilityBadge(false, false, false), "Off (Safe)", UiState.Tone.OK, "a11y safe");

        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.VERIFIED, "52433670036000520"),
                "Verified · 52433670036000520", UiState.Tone.OK, "build verified");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.COMPATIBLE, "99999"),
                "Compatible · 99999", UiState.Tone.OK, "build compatible");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.UNSUPPORTED, "12345"),
                "Unsupported · 12345", UiState.Tone.WARN, "build unsupported");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.UNSUPPORTED, ""),
                "Unsupported · unknown", UiState.Tone.WARN, "build empty");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.UNSUPPORTED, null),
                "Unsupported · unknown", UiState.Tone.WARN, "build null");

        expect(UiState.volumeHint(true, true).contains("Active"), "volume hint active+on");
        expect(UiState.volumeHint(true, false).contains("both volume toggles are off"), "volume hint active+off");
        expect(UiState.volumeHint(false, true).contains("Enable volume access below"), "volume hint inactive+on");
        expect(UiState.volumeHint(false, false).contains("Enable volume access below"), "volume hint inactive+off");

        expect("Manual button + Double Power (LSPosed) + Volume keys"
                .equals(UiState.modeSummary(true, true, true)), "mode all");
        expect("Manual button + Double Power (LSPosed)"
                .equals(UiState.modeSummary(true, false, true)), "mode power only (volume disconnected)");
        expect("Manual button + Double Power (LSPosed)"
                .equals(UiState.modeSummary(true, true, false)), "mode power only (volume toggle off)");
        expect("Manual button + Volume keys (Accessibility)"
                .equals(UiState.modeSummary(false, true, true)), "mode volume only");
        expect("Manual button only (root)"
                .equals(UiState.modeSummary(false, false, false)), "mode manual only");

        System.out.println("UiState: " + checks + " checks passed");
    }
}
