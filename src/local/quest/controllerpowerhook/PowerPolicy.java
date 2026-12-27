package local.quest.controllerpowerhook;

import java.util.Locale;

/** Multi-build Quest support tiers and fail-closed decisions, free of Android APIs. */
public final class PowerPolicy {
    public enum SupportTier { VERIFIED, COMPATIBLE, UNSUPPORTED }

    public static final String BUILD = "52433670036000520";
    public static final int MIN_SDK = 32;
    public static final int MAX_SDK = 35;
    public static final int MAX_CONSECUTIVE_ERRORS = 3;

    private PowerPolicy() { }

    public static boolean isQuestDevice(String model, String manufacturer, String brand) {
        String m = model == null ? "" : model.trim().toLowerCase(Locale.US);
        String mf = manufacturer == null ? "" : manufacturer.trim().toLowerCase(Locale.US);
        String b = brand == null ? "" : brand.trim().toLowerCase(Locale.US);
        if (m.contains("quest")) return true;
        return "oculus".equals(mf) || "meta".equals(mf) || "oculus".equals(b) || "meta".equals(b);
    }

    public static SupportTier tier(int sdk, String incremental, String model, String manufacturer, String brand) {
        if (sdk == 34 && BUILD.equals(incremental) && "Quest 3".equals(model)) {
            return SupportTier.VERIFIED;
        }
        if (sdk >= MIN_SDK && sdk <= MAX_SDK && isQuestDevice(model, manufacturer, brand)) {
            return SupportTier.COMPATIBLE;
        }
        return SupportTier.UNSUPPORTED;
    }

    public static boolean supported(int sdk, String incremental, String model, String manufacturer, String brand) {
        return tier(sdk, incremental, model, manufacturer, brand) != SupportTier.UNSUPPORTED;
    }

    public static boolean supported(int sdk, String incremental, String model) {
        return supported(sdk, incremental, model, "", "");
    }

    public static String blocked(boolean enabled, boolean earlyHandler,
                                 boolean camera, int doubleAction) {
        if (!enabled) return "disabled";
        if (earlyHandler) return "OEM early system-key handler";
        if (camera) return "camera double-power gesture";
        if (doubleAction != 0) return "existing double-power action";
        return null;
    }

    public static boolean shouldRescue(int count, boolean beganAsleep, boolean interactive) {
        return count == 2 && !beganAsleep && interactive;
    }
}
