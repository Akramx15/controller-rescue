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
        expect(UiStatus.friendly("Repair stopped: this device/OS is not a supported Quest headset.")
                .contains("not supported"), "unsupported device friendly message");
        expect(UiStatus.friendly("Sensor service (vendor.oculus.sensors-hal-1-0) is not running; repair stopped without restarting it.")
                .contains("Sensor service is not running"), "missing sensor service friendly message");
        expect(UiStatus.friendly("Controller stack (OVRRemoteService / ControllerGlue) was not detected on this build; repair stopped safely.")
                .contains("Controller service not detected"), "missing controller stack friendly message");
        expect(UiStatus.friendly("Repair stopped: SyncBoss firmware update is in progress (fw-init-syncboss.lck); do not interrupt.")
                .contains("SyncBoss firmware update"), "fw update lock friendly message");
        expect(UiStatus.friendly("Sensor service running; paired controller reports connected. This is a snapshot.")
                .equals("Controller connected."), "single paired controller connected message");
        System.out.println("UiStatus: " + checks + " checks passed");
    }
}
