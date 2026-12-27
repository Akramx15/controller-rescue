package local.quest.controllerrescue;

/** Batched root-probe command builder and parser, free of Android APIs for JVM testing. */
final class RescueProbe {
    static final String SENSOR_SERVICE = "vendor.oculus.sensors-hal-1-0";
    static final String FW_INIT_LOCK = "/data/local/tmp/fw-init-syncboss.lck";

    private static final String MARK_UID = "---CR_UID---";
    private static final String MARK_FWLOCK = "---CR_FWLOCK---";
    private static final String MARK_SVC = "---CR_SVC---";
    private static final String MARK_POWER = "---CR_POWER---";
    private static final String MARK_OVR = "---CR_OVR---";

    // OVRRemoteService is last so large dumps cannot truncate earlier markers.
    // Trailing "; true" prevents a non-zero dumpsys exit from masking a valid root probe.
    static final String PROBE_CMD =
            "echo " + MARK_UID + "; id -u; "
            + "echo " + MARK_FWLOCK + "; if [ -f " + FW_INIT_LOCK + " ]; then echo 1; else echo 0; fi; "
            + "echo " + MARK_SVC + "; getprop init.svc." + SENSOR_SERVICE + "; "
            + "echo " + MARK_POWER + "; dumpsys vrpowermanager; "
            + "echo " + MARK_OVR + "; dumpsys OVRRemoteService; true";

    static final String VERIFY_CMD =
            "echo " + MARK_SVC + "; getprop init.svc." + SENSOR_SERVICE + "; "
            + "echo " + MARK_OVR + "; dumpsys OVRRemoteService; true";

    static final class Snapshot {
        final boolean isRoot;
        final boolean fwUpdateActive;
        final String sensorServiceState;
        final String powerState;
        final boolean headsetMounted;
        final boolean hasControllerGlue;
        final int pairedControllers;
        final int connectedControllers;

        Snapshot(boolean isRoot, boolean fwUpdateActive, String sensorServiceState,
                 String powerState, boolean headsetMounted, boolean hasControllerGlue,
                 int pairedControllers, int connectedControllers) {
            this.isRoot = isRoot;
            this.fwUpdateActive = fwUpdateActive;
            this.sensorServiceState = sensorServiceState;
            this.powerState = powerState;
            this.headsetMounted = headsetMounted;
            this.hasControllerGlue = hasControllerGlue;
            this.pairedControllers = pairedControllers;
            this.connectedControllers = connectedControllers;
        }
    }

    private RescueProbe() { }

    static Snapshot parseProbe(String stdout) {
        String text = stdout == null ? "" : stdout;
        String uid = firstNonEmptyLine(section(text, MARK_UID, MARK_FWLOCK));
        boolean fwLock = "1".equals(firstNonEmptyLine(section(text, MARK_FWLOCK, MARK_SVC)));
        String svc = firstNonEmptyLine(section(text, MARK_SVC, MARK_POWER));
        String power = section(text, MARK_POWER, MARK_OVR);
        String ovr = section(text, MARK_OVR, null);

        String powerState = "unknown";
        for (String line : power.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("State:")) {
                powerState = trimmed.substring(6).trim();
            }
        }
        boolean hasGlue = ovr.contains("ControllerGlue");
        int paired = countPairedControllers(ovr);
        int connected = countActiveControllers(ovr);
        return new Snapshot(
                "0".equals(uid),
                fwLock,
                svc,
                powerState,
                "HEADSET_MOUNTED".equals(powerState),
                hasGlue,
                paired,
                connected);
    }

    static Snapshot parseVerify(String stdout) {
        String text = stdout == null ? "" : stdout;
        String svc = firstNonEmptyLine(section(text, MARK_SVC, MARK_OVR));
        String ovr = section(text, MARK_OVR, null);
        boolean hasGlue = ovr.contains("ControllerGlue");
        int paired = countPairedControllers(ovr);
        int connected = countActiveControllers(ovr);
        return new Snapshot(true, false, svc, "unknown", false, hasGlue, paired, connected);
    }

    static String preflightBlockReason(boolean supportedDevice, Snapshot snap) {
        if (!supportedDevice) {
            return "Repair stopped: this device/OS is not a supported Quest headset.";
        }
        if (snap == null || !snap.isRoot) {
            return "Root unavailable or not granted. The same HAL repair requires root. Manual computer fallback: adb reboot (not run by this app).";
        }
        if (snap.fwUpdateActive) {
            return "Repair stopped: SyncBoss firmware update is in progress (fw-init-syncboss.lck); do not interrupt.";
        }
        if (!snap.headsetMounted) {
            return "Repair stopped: headset must be awake and mounted; sleep or unknown state is not treated as a fault.";
        }
        if (!"running".equals(snap.sensorServiceState)) {
            return "Sensor service (" + SENSOR_SERVICE + ") is not running; repair stopped without restarting it.";
        }
        if (!snap.hasControllerGlue) {
            return "Controller stack (OVRRemoteService / ControllerGlue) was not detected on this build; repair stopped safely.";
        }
        return null;
    }

    static int recoveryTarget(Snapshot before) {
        if (before != null && before.pairedControllers == 1) return 1;
        return 2;
    }

    static boolean isRecovered(Snapshot snap, int target) {
        return snap != null
                && "running".equals(snap.sensorServiceState)
                && snap.hasControllerGlue
                && snap.connectedControllers >= Math.max(1, target);
    }

    static boolean isRecovered(Snapshot snap) {
        return isRecovered(snap, 2);
    }

    private static int countPairedControllers(String ovr) {
        int count = 0;
        for (String line : ovr.split("\\r?\\n")) {
            if (line.contains("Paired device:")) {
                count++;
            }
        }
        return count;
    }

    private static int countActiveControllers(String ovr) {
        int count = 0;
        for (String line : ovr.split("\\r?\\n")) {
            if (line.contains("Paired device:") && line.contains("ExternalStatus: CONNECTED_ACTIVE")) {
                count++;
            }
        }
        return count;
    }

    private static String section(String text, String startMarker, String endMarker) {
        int start = text.indexOf(startMarker);
        if (start < 0) return "";
        int contentStart = start + startMarker.length();
        int end = endMarker == null ? text.length() : text.indexOf(endMarker, contentStart);
        if (end < 0) end = text.length();
        return text.substring(contentStart, end);
    }

    private static String firstNonEmptyLine(String block) {
        for (String line : block.split("\\r?\\n")) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) return trimmed;
        }
        return "";
    }
}
