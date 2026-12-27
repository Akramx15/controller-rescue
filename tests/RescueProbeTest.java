package local.quest.controllerrescue;

public class RescueProbeTest {
    private static int checks;

    private static void expect(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        String okProbe = "---CR_UID---\r\n0\r\n"
                + "---CR_FWLOCK---\r\n0\r\n"
                + "---CR_SVC---\r\nrunning\r\n"
                + "---CR_POWER---\r\nFoo: bar\r\n  State: HEADSET_MOUNTED\r\n"
                + "---CR_OVR---\r\nControllerGlue:\r\n"
                + "  Paired device: L ExternalStatus: CONNECTED_ACTIVE\r\n"
                + "  Paired device: R ExternalStatus: CONNECTED_ACTIVE\r\n";
        RescueProbe.Snapshot snap = RescueProbe.parseProbe(okProbe);
        expect(snap.isRoot, "uid 0 is root");
        expect(!snap.fwUpdateActive, "fw lock inactive");
        expect("running".equals(snap.sensorServiceState), "service running");
        expect("HEADSET_MOUNTED".equals(snap.powerState), "power state parsed");
        expect(snap.headsetMounted, "mounted flag");
        expect(snap.hasControllerGlue, "controller glue present");
        expect(snap.pairedControllers == 2, "2 paired controllers");
        expect(snap.connectedControllers == 2, "2 active controllers");
        expect(RescueProbe.recoveryTarget(snap) == 2, "recovery target 2 for 2 paired");
        expect(RescueProbe.preflightBlockReason(true, snap) == null, "valid preflight passes");
        expect(RescueProbe.isRecovered(snap), "recovered when running+glue+2");

        expect(RescueProbe.preflightBlockReason(false, snap).contains("not a supported Quest headset"),
                "unsupported device blocked");

        RescueProbe.Snapshot noRoot = RescueProbe.parseProbe(okProbe.replace("\r\n0\r\n---CR_FWLOCK---", "\r\n2000\r\n---CR_FWLOCK---"));
        expect(!noRoot.isRoot, "uid 2000 not root");
        expect(RescueProbe.preflightBlockReason(true, noRoot).contains("Root unavailable"),
                "non-root blocked");

        RescueProbe.Snapshot fwBusy = RescueProbe.parseProbe(okProbe.replace("---CR_FWLOCK---\r\n0\r\n", "---CR_FWLOCK---\r\n1\r\n"));
        expect(fwBusy.fwUpdateActive, "fw lock active");
        expect(RescueProbe.preflightBlockReason(true, fwBusy).contains("SyncBoss firmware update"),
                "fw update lock blocks preflight");

        RescueProbe.Snapshot asleep = RescueProbe.parseProbe(okProbe.replace("HEADSET_MOUNTED", "STANDBY"));
        expect(!asleep.headsetMounted, "standby not mounted");
        expect(RescueProbe.preflightBlockReason(true, asleep).contains("awake and mounted"),
                "asleep blocked");

        RescueProbe.Snapshot stopped = RescueProbe.parseProbe(okProbe.replace("running", "stopped"));
        expect("stopped".equals(stopped.sensorServiceState), "service stopped");
        expect(RescueProbe.preflightBlockReason(true, stopped).contains("is not running"),
                "stopped service blocked");

        RescueProbe.Snapshot noGlue = RescueProbe.parseProbe(okProbe.replace("ControllerGlue", "OtherService"));
        expect(!noGlue.hasControllerGlue, "glue missing");
        expect(RescueProbe.preflightBlockReason(true, noGlue).contains("Controller stack (OVRRemoteService"),
                "missing glue blocked");

        String singlePaired = "---CR_UID---\n0\n---CR_FWLOCK---\n0\n---CR_SVC---\nrunning\n"
                + "---CR_POWER---\nState: HEADSET_MOUNTED\n---CR_OVR---\nControllerGlue\n"
                + "  Paired device: R ExternalStatus: CONNECTED_ACTIVE\n";
        RescueProbe.Snapshot oneSnap = RescueProbe.parseProbe(singlePaired);
        expect(oneSnap.pairedControllers == 1, "1 paired controller");
        expect(oneSnap.connectedControllers == 1, "1 connected controller");
        expect(RescueProbe.recoveryTarget(oneSnap) == 1, "recovery target 1 when only 1 paired");
        expect(RescueProbe.isRecovered(oneSnap, 1), "1-controller target recovered");
        expect(!RescueProbe.isRecovered(oneSnap, 2), "2-controller target not recovered with 1");

        String verifyOne = "---CR_SVC---\nrunning\n---CR_OVR---\nControllerGlue\n"
                + "Paired device: L ExternalStatus: CONNECTED_ACTIVE\n"
                + "Paired device: R ExternalStatus: DISCONNECTED\n";
        RescueProbe.Snapshot v1 = RescueProbe.parseVerify(verifyOne);
        expect(v1.pairedControllers == 2, "verify 2 paired");
        expect(v1.connectedControllers == 1, "verify 1 controller");
        expect(!RescueProbe.isRecovered(v1), "1 controller not recovered");

        String verifyTwo = verifyOne.replace("DISCONNECTED", "CONNECTED_ACTIVE");
        RescueProbe.Snapshot v2 = RescueProbe.parseVerify(verifyTwo);
        expect(v2.connectedControllers == 2, "verify 2 controllers");
        expect(RescueProbe.isRecovered(v2), "2 controllers recovered");

        RescueProbe.Snapshot empty = RescueProbe.parseProbe("");
        expect(!empty.isRoot, "empty not root");
        expect(!empty.fwUpdateActive, "empty fw lock false");
        expect("".equals(empty.sensorServiceState), "empty service");
        expect("unknown".equals(empty.powerState), "empty power state unknown");
        expect(!empty.headsetMounted, "empty not mounted");
        expect(!empty.hasControllerGlue, "empty no glue");
        expect(empty.pairedControllers == 0, "empty 0 paired");
        expect(empty.connectedControllers == 0, "empty 0 controllers");
        expect(RescueProbe.recoveryTarget(empty) == 2, "default recovery target 2 for 0 paired");

        RescueProbe.Snapshot nullSnap = RescueProbe.parseVerify(null);
        expect(!RescueProbe.isRecovered(nullSnap), "null verify not recovered");
        expect(RescueProbe.recoveryTarget(null) == 2, "default recovery target 2 for null");

        expect(RescueProbe.PROBE_CMD.indexOf("---CR_UID---") < RescueProbe.PROBE_CMD.indexOf("---CR_FWLOCK---"),
                "UID before FWLOCK");
        expect(RescueProbe.PROBE_CMD.indexOf("---CR_FWLOCK---") < RescueProbe.PROBE_CMD.indexOf("---CR_OVR---"),
                "OVR placed last in probe");
        expect(RescueProbe.VERIFY_CMD.indexOf("---CR_SVC---") < RescueProbe.VERIFY_CMD.indexOf("---CR_OVR---"),
                "OVR placed last in verify");
        expect(RescueProbe.PROBE_CMD.endsWith("; true"), "PROBE_CMD ends with ; true");
        expect(RescueProbe.VERIFY_CMD.endsWith("; true"), "VERIFY_CMD ends with ; true");

        System.out.println("RescueProbe: " + checks + " checks passed");
    }
}
