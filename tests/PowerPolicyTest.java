import local.quest.controllerpowerhook.PowerPolicy;

public final class PowerPolicyTest {
    private static int checks;
    private static void expect(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        expect(PowerPolicy.tier(34, PowerPolicy.BUILD, "Quest 3", "Oculus", "oculus") == PowerPolicy.SupportTier.VERIFIED,
                "verified target");
        expect(PowerPolicy.supported(34, PowerPolicy.BUILD, "Quest 3"), "3-arg verified");
        expect(PowerPolicy.tier(34, "99999999999999999", "Quest 3", "Oculus", "oculus") == PowerPolicy.SupportTier.COMPATIBLE,
                "other Quest 3 build compatible");
        expect(PowerPolicy.tier(34, "111", "Quest 3S", "Meta", "oculus") == PowerPolicy.SupportTier.COMPATIBLE,
                "Quest 3S compatible");
        expect(PowerPolicy.tier(32, "111", "Quest 2", "Oculus", "oculus") == PowerPolicy.SupportTier.COMPATIBLE,
                "Quest 2 API 32 compatible");
        expect(PowerPolicy.tier(35, "222", "Quest Pro", "Oculus", "meta") == PowerPolicy.SupportTier.COMPATIBLE,
                "Quest Pro API 35 compatible");
        expect(PowerPolicy.tier(34, "333", "eureka", "Oculus", "oculus") == PowerPolicy.SupportTier.COMPATIBLE,
                "Oculus manufacturer fallback");
        expect(PowerPolicy.tier(31, PowerPolicy.BUILD, "Quest 3", "Oculus", "oculus") == PowerPolicy.SupportTier.UNSUPPORTED,
                "reject SDK below 32");
        expect(PowerPolicy.tier(36, PowerPolicy.BUILD, "Quest 3", "Oculus", "oculus") == PowerPolicy.SupportTier.UNSUPPORTED,
                "reject SDK above 35");
        expect(PowerPolicy.tier(34, "other", "Pixel 9", "Google", "google") == PowerPolicy.SupportTier.UNSUPPORTED,
                "reject Pixel phone");
        expect(PowerPolicy.tier(34, "other", "SM-S918B", "Samsung", "samsung") == PowerPolicy.SupportTier.UNSUPPORTED,
                "reject Samsung phone");
        expect(PowerPolicy.tier(34, null, null, null, null) == PowerPolicy.SupportTier.UNSUPPORTED,
                "reject nulls");
        expect(!PowerPolicy.supported(34, PowerPolicy.BUILD, "SM-S918B"), "3-arg non-Quest rejected");
        for (int mask = 0; mask < 16; mask++) {
            boolean enabled = (mask & 1) != 0;
            boolean early = (mask & 2) != 0;
            boolean camera = (mask & 4) != 0;
            int originalDouble = (mask & 8) != 0 ? 1 : 0;
            boolean permitted = PowerPolicy.blocked(enabled, early, camera, originalDouble) == null;
            expect(permitted == (mask == 1), "only enabled without conflicts may alter power: " + mask);
        }
        for (int count = 0; count <= 6; count++) {
            for (int state = 0; state < 4; state++) {
                boolean beganAsleep = (state & 1) != 0;
                boolean interactive = (state & 2) != 0;
                expect(PowerPolicy.shouldRescue(count, beganAsleep, interactive)
                        == (count == 2 && state == 2), "preserve all other native power actions");
            }
        }
        System.out.println("Power policy: " + checks + " checks passed");
    }
}
