package local.quest.controllerrescue;

import local.quest.controllerpowerhook.PowerPolicy;

/** Pure UI badge and hint logic kept free of Android APIs for JVM unit testing. */
final class UiState {
    enum Tone { OK, WARN, NEUTRAL }

    static final class Badge {
        final String label;
        final Tone tone;

        Badge(String label, Tone tone) {
            this.label = label;
            this.tone = tone;
        }
    }

    private UiState() { }

    static Badge rootBadge(String rootState) {
        if ("granted".equals(rootState)) return new Badge("Verified", Tone.OK);
        if ("denied".equals(rootState)) return new Badge("Not granted", Tone.WARN);
        return new Badge("Tap Check", Tone.NEUTRAL);
    }

    static Badge powerBadge(boolean enabledPref, boolean globalFlag, boolean legacyInstalled) {
        if (legacyInstalled) return new Badge("Remove old companion", Tone.WARN);
        if (enabledPref && globalFlag) return new Badge("Enabled", Tone.OK);
        if (enabledPref || globalFlag) return new Badge("Out of sync", Tone.WARN);
        return new Badge("Off", Tone.NEUTRAL);
    }

    static Badge accessibilityBadge(boolean serviceConnected, boolean hasSnapshot, boolean systemEnabledWithSelf) {
        if (serviceConnected) return new Badge("Active", Tone.WARN);
        if (hasSnapshot || systemEnabledWithSelf) return new Badge("Saved / Pending", Tone.WARN);
        return new Badge("Off (Safe)", Tone.OK);
    }

    static Badge buildBadge(PowerPolicy.SupportTier tier, String incremental) {
        String id = incremental == null || incremental.trim().isEmpty() ? "unknown" : incremental.trim();
        if (tier == PowerPolicy.SupportTier.VERIFIED) return new Badge("Verified · " + id, Tone.OK);
        if (tier == PowerPolicy.SupportTier.COMPATIBLE) return new Badge("Compatible · " + id, Tone.OK);
        return new Badge("Unsupported · " + id, Tone.WARN);
    }

    static String volumeHint(boolean serviceConnected, boolean anyVolumeToggleOn) {
        if (serviceConnected) {
            return anyVolumeToggleOn
                    ? "Active — double-press works while headset is awake."
                    : "Access is active, but both volume toggles are off. Disable access if unused.";
        }
        return anyVolumeToggleOn
                ? "Toggle is on, but volume access is off. Enable volume access below to use these keys."
                : "Enable volume access below to use these keys.";
    }

    static String modeSummary(boolean powerOn, boolean volumeConnected, boolean anyVolumeToggleOn) {
        boolean volumeActive = volumeConnected && anyVolumeToggleOn;
        if (powerOn && volumeActive) {
            return "Manual button + Double Power (LSPosed) + Volume keys";
        }
        if (powerOn) {
            return "Manual button + Double Power (LSPosed)";
        }
        if (volumeActive) {
            return "Manual button + Volume keys (Accessibility)";
        }
        return "Manual button only (root)";
    }
}
