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
        expectBadge(UiState.rootBadge("granted"), "Granted", UiState.Tone.OK, "root granted");
        expectBadge(UiState.rootBadge("denied"), "Missing", UiState.Tone.WARN, "root denied");
        expectBadge(UiState.rootBadge(""), "Check", UiState.Tone.NEUTRAL, "root empty");
        expectBadge(UiState.rootBadge(null), "Check", UiState.Tone.NEUTRAL, "root null");

        expectBadge(UiState.powerBadge(true, true, true), "Remove old app", UiState.Tone.WARN, "power legacy");
        expectBadge(UiState.powerBadge(true, true, false), "On", UiState.Tone.OK, "power enabled");
        expectBadge(UiState.powerBadge(true, false, false), "Out of sync", UiState.Tone.WARN, "power pref only");
        expectBadge(UiState.powerBadge(false, true, false), "Out of sync", UiState.Tone.WARN, "power flag only");
        expectBadge(UiState.powerBadge(false, false, false), "Off", UiState.Tone.NEUTRAL, "power off");

        expectBadge(UiState.accessibilityBadge(true, false, false), "On", UiState.Tone.OK, "a11y active");
        expectBadge(UiState.accessibilityBadge(false, true, false), "Pending", UiState.Tone.WARN, "a11y snapshot");
        expectBadge(UiState.accessibilityBadge(false, false, true), "Pending", UiState.Tone.WARN, "a11y system");
        expectBadge(UiState.accessibilityBadge(false, false, false), "Off", UiState.Tone.NEUTRAL, "a11y off");

        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.VERIFIED, "52433670036000520"),
                "Verified", UiState.Tone.OK, "build verified");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.COMPATIBLE, "99999"),
                "Compatible", UiState.Tone.OK, "build compatible");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.UNSUPPORTED, "12345"),
                "Unsupported", UiState.Tone.WARN, "build unsupported");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.UNSUPPORTED, ""),
                "Unsupported", UiState.Tone.WARN, "build empty");
        expectBadge(UiState.buildBadge(PowerPolicy.SupportTier.UNSUPPORTED, null),
                "Unsupported", UiState.Tone.WARN, "build null");

        expect("Volume shortcuts are ready.".equals(UiState.volumeHint(true, true)), "volume hint active+on");
        expect("Access is on, but both switches are off.".equals(UiState.volumeHint(true, false)), "volume hint active+off");
        expect("Enable access below for these switches to work.".equals(UiState.volumeHint(false, true)), "volume hint inactive+on");
        expect("Enable access below to use volume keys.".equals(UiState.volumeHint(false, false)), "volume hint inactive+off");

        expect("Double Power + Volume active".equals(UiState.modeSummary(true, true, true)), "mode all");
        expect("Double Power active".equals(UiState.modeSummary(true, false, true)), "mode power only (volume disconnected)");
        expect("Double Power active".equals(UiState.modeSummary(true, true, false)), "mode power only (volume toggle off)");
        expect("Volume shortcuts active".equals(UiState.modeSummary(false, true, true)), "mode volume only");
        expect("Manual mode".equals(UiState.modeSummary(false, false, false)), "mode manual only");

        System.out.println("UiState: " + checks + " checks passed");
    }
}
