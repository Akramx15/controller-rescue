package local.quest.controllerrescue;

public class UiStatusTest {
    private static int checks;

    private static void expect(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        expect(UiStatus.friendly("Enabling volume access").contains("Enabling"), "enabling message");
        expect(UiStatus.friendly("Disabling volume access").contains("Disabling"), "disabling message");
        expect(UiStatus.friendly("Volume access disabled; previous accessibility state restored")
                .contains("restored"), "disabled restored message");
        expect(UiStatus.friendly("Volume access already disabled").contains("already disabled"),
                "already disabled message");
        expect(UiStatus.friendly("Volume access blocked: Dormant accessibility services are saved")
                .contains("Double Power"), "dormant blocked hint");
        expect(UiStatus.friendly("Volume access blocked: Conflicting accessibility setting is active (touch_exploration_enabled)")
                .contains("magnification or touch-exploration"), "conflicting flag blocked hint");
        expect(UiStatus.friendly("Volume access blocked: custom")
                .contains("Double Power"), "generic blocked hint");
        expect(UiStatus.friendly("Volume access rolled back: Volume service did not bind within 6 seconds.")
                .contains("rolled back"), "rolled back hint");
        expect(UiStatus.friendly("Volume access rollback incomplete: failed")
                .contains("Disable volume access"), "rollback incomplete hint");
        expect(UiStatus.friendly("Volume access disable incomplete: failed")
                .contains("ADB recovery"), "disable incomplete hint");
        expect(UiStatus.remaining(120000, 0).equals("Try again in 2:00."), "cooldown format");
        expect(UiStatus.cooldownDeadline("Cooldown until 5000", 0) == 5000L, "cooldown parse");
        System.out.println("UiStatus: " + checks + " checks passed");
    }
}
