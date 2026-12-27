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
        if (tier == PowerPolicy.SupportTier.VERIFIED) return new Badge("Verified", Tone.OK);
        if (tier == PowerPolicy.SupportTier.COMPATIBLE) return new Badge("Compatible", Tone.OK);
        return new Badge("Unsupported", Tone.WARN);
    }

    static String volumeHint(boolean serviceConnected, boolean anyVolumeToggleOn) {
        if (serviceConnected) {
            return anyVolumeToggleOn
                    ? "Active — double-press works while awake."
                    : "Access is on, but both volume toggles are off.";
        }
        return anyVolumeToggleOn
                ? "Turn on volume access below for these keys to work."
                : "Turn on volume access below to use volume keys.";
    }

    static String modeSummary(boolean powerOn, boolean volumeConnected, boolean anyVolumeToggleOn) {
        boolean volumeActive = volumeConnected && anyVolumeToggleOn;
        if (powerOn && volumeActive) {
            return "Active: Double Power + Volume keys";
        }
        if (powerOn) {
            return "Active: Double Power (LSPosed)";
        }
        if (volumeActive) {
            return "Active: Volume keys (Accessibility)";
        }
        return "Manual recovery (root)";
    }
}
