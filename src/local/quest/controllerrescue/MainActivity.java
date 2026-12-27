package local.quest.controllerrescue;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import local.quest.controllerpowerhook.PowerPolicy;

/** Manual Quest 3 controller rescue UI with clear permissions and shortcut mode choices. */
public class MainActivity extends Activity {
    private static final String LEGACY_PACKAGE = "local.quest.controllerpowerhook";
    private static final String POWER_GLOBAL_KEY = "controller_rescue_double_power";

    private static final int BACKGROUND = Color.rgb(14, 20, 18);        // #0E1412
    private static final int CARD = Color.rgb(23, 34, 29);              // #17221D
    private static final int CARD_BORDER = Color.rgb(38, 56, 48);       // #263830
    private static final int ELEVATED = Color.rgb(31, 46, 39);          // #1F2E27
    private static final int MINT = Color.rgb(167, 243, 194);           // #A7F3C2
    private static final int TEXT_PRIMARY = Color.rgb(236, 247, 240);   // #ECF7F0
    private static final int TEXT_SECONDARY = Color.rgb(158, 176, 166); // #9EB0A6
    private static final int DIVIDER = Color.rgb(36, 52, 45);           // #24342D

    private static final int BADGE_OK_BG = Color.rgb(25, 56, 39);       // #193827
    private static final int BADGE_OK_TEXT = Color.rgb(124, 232, 165);  // #7CE8A5
    private static final int BADGE_WARN_BG = Color.rgb(58, 42, 21);     // #3A2A15
    private static final int BADGE_WARN_TEXT = Color.rgb(245, 196, 105);// #F5C469
    private static final int BADGE_NEUTRAL_BG = Color.rgb(35, 47, 42);  // #232F2A
    private static final int BADGE_NEUTRAL_TEXT = Color.rgb(169, 186, 176); // #A9BAB0

    private static final int DANGER_BG = Color.rgb(59, 30, 30);         // #3B1E1E
    private static final int DANGER_BORDER = Color.rgb(110, 50, 50);    // #6E3232
    private static final int DANGER_TEXT = Color.rgb(255, 180, 180);    // #FFB4B4

    private final android.os.Handler refreshHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable cooldownTick = this::tickCooldown;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener =
            (prefs, key) -> runOnUiThread(this::refresh);

    private boolean visible;
    private boolean powerBusy;
    private boolean legacyInstalled;

    private TextView modeSummaryView;
    private TextView testBadge;
    private TextView statusView;
    private Button quickDisableBtn;

    private TextView rootBadgeView;
    private TextView powerBadgeView;
    private TextView accessibilityBadgeView;
    private TextView buildBadgeView;

    private TextView legacyWarningView;
    private Switch powerSwitch;
    private Switch volUpSwitch;
    private Switch volDownSwitch;
    private TextView volumeHintView;
    private Button enableVolumeBtn;
    private Button disableVolumeBtn;
    private Switch testSwitch;

    private SharedPreferences prefs() { return getSharedPreferences("prefs", 0); }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        Rescue.recoverInterrupted(this);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BACKGROUND);
        scroll.setFillViewport(true);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(16), dp(24), dp(16), dp(28));
        scroll.addView(outer, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        int screenWidth = getResources().getDisplayMetrics().widthPixels;
        int contentWidth = Math.min(Math.max(screenWidth - dp(32), dp(280)), dp(640));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        outer.addView(page, new LinearLayout.LayoutParams(
                contentWidth, LinearLayout.LayoutParams.WRAP_CONTENT));

        buildHeader(page);
        buildHeroCard(page);
        buildPermissionsCard(page);

        TextView modesHeading = text("CHOOSE YOUR SHORTCUT", 12, TEXT_SECONDARY, Gravity.START);
        modesHeading.setTypeface(null, Typeface.BOLD);
        modesHeading.setLetterSpacing(0.08f);
        modesHeading.setPadding(dp(4), 0, dp(4), 0);
        add(page, modesHeading, 20);

        buildPowerCard(page);
        buildVolumeCard(page);
        buildTestingCard(page);

        setContentView(scroll);
        refresh();
    }

    private void buildHeader(LinearLayout page) {
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = text("Controller Rescue", 24, MINT, Gravity.START);
        title.setTypeface(null, Typeface.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView versionPill = pill("v" + appVersion(), UiState.Tone.NEUTRAL);
        titleRow.addView(versionPill, wrapParams());
        add(page, titleRow, 0);

        TextView subtitle = text("Quest 3 controller sensor recovery without re-pairing", 14, TEXT_SECONDARY, Gravity.START);
        add(page, subtitle, 4);

        LinearLayout metaRow = new LinearLayout(this);
        metaRow.setOrientation(LinearLayout.HORIZONTAL);
        metaRow.setGravity(Gravity.CENTER_VERTICAL);

        modeSummaryView = text("", 13, TEXT_PRIMARY, Gravity.START);
        modeSummaryView.setTypeface(null, Typeface.BOLD);
        metaRow.addView(modeSummaryView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        testBadge = pill("Shortcut test mode · No repair", UiState.Tone.WARN);
        LinearLayout.LayoutParams testParams = wrapParams();
        testParams.leftMargin = dp(8);
        metaRow.addView(testBadge, testParams);
        add(page, metaRow, 10);
    }

    private void buildHeroCard(LinearLayout page) {
        LinearLayout card = cardContainer();

        Button restore = button("Bring controllers back", true);
        restore.setOnClickListener(view -> RecoveryService.request(this, "manual"));
        add(card, restore, 0);

        statusView = text("Ready when you need me.", 15, MINT, Gravity.CENTER);
        statusView.setPadding(dp(16), dp(14), dp(16), dp(14));
        statusView.setBackground(roundRect(ELEVATED, 14, CARD_BORDER));
        add(card, statusView, 14);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER);

        Button check = button("Check connection & root", false);
        check.setOnClickListener(view -> Rescue.checkStatus(this));
        LinearLayout.LayoutParams checkParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        checkParams.rightMargin = dp(6);
        actions.addView(check, checkParams);

        Button adbHelp = button("ADB recovery help", false);
        adbHelp.setOnClickListener(view -> showAdbHelp());
        LinearLayout.LayoutParams helpParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        helpParams.leftMargin = dp(6);
        actions.addView(adbHelp, helpParams);
        add(card, actions, 12);

        quickDisableBtn = dangerButton("Disable volume access now");
        quickDisableBtn.setOnClickListener(view -> {
            quickDisableBtn.setEnabled(false);
            AccessibilitySetup.disable(this, () -> {
                quickDisableBtn.setEnabled(true);
                refresh();
            });
        });
        add(card, quickDisableBtn, 12);

        add(page, card, 16);
    }

    private void buildPermissionsCard(LinearLayout page) {
        LinearLayout card = cardContainer();

        TextView heading = text("Permissions & Status", 17, TEXT_PRIMARY, Gravity.START);
        heading.setTypeface(null, Typeface.BOLD);
        add(card, heading, 0);

        TextView note = text(
                "Manual recovery needs Root only. Shortcuts are optional — pick LSPosed OR Accessibility below.",
                13, TEXT_SECONDARY, Gravity.START);
        add(card, note, 4);

        rootBadgeView = pill("Tap Check", UiState.Tone.NEUTRAL);
        powerBadgeView = pill("Off", UiState.Tone.NEUTRAL);
        accessibilityBadgeView = pill("Off (Safe)", UiState.Tone.OK);
        buildBadgeView = pill("Checking", UiState.Tone.NEUTRAL);

        add(card, statusRow("Root access (Required)", "Sensor HAL restart & live diagnostics", rootBadgeView), 14);
        add(card, divider(), 10);
        add(card, statusRow("LSPosed / Vector (Optional)", "Double Power shortcut · zero Accessibility", powerBadgeView), 10);
        add(card, divider(), 10);
        add(card, statusRow("Android Accessibility (Optional)", "Volume shortcuts · Horizon OS caution", accessibilityBadgeView), 10);
        add(card, divider(), 10);
        String modelLabel = (Build.MODEL == null || Build.MODEL.trim().isEmpty()) ? "Unknown device" : Build.MODEL.trim();
        PowerPolicy.SupportTier tier = PowerPolicy.tier(Build.VERSION.SDK_INT, Build.VERSION.INCREMENTAL,
                Build.MODEL, Build.MANUFACTURER, Build.BRAND);
        String buildSub = modelLabel + " · Android " + Build.VERSION.RELEASE
                + (tier == PowerPolicy.SupportTier.COMPATIBLE ? " · runtime checks" : "");
        add(card, statusRow("Headset build", buildSub, buildBadgeView), 10);

        add(page, card, 16);
    }

    private void buildPowerCard(LinearLayout page) {
        LinearLayout card = cardContainer();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text("Double Power · LSPosed / Vector", 17, TEXT_PRIMARY, Gravity.START);
        heading.setTypeface(null, Typeface.BOLD);
        top.addView(heading, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView rec = pill("RECOMMENDED", UiState.Tone.OK);
        LinearLayout.LayoutParams recParams = wrapParams();
        recParams.leftMargin = dp(8);
        top.addView(rec, recParams);
        add(card, top, 0);

        TextView desc = text(
                "Two quick Power presses while awake trigger recovery. Never enables Android Accessibility.",
                13, TEXT_SECONDARY, Gravity.START);
        add(card, desc, 6);

        legacyWarningView = text(
                "Old Controller Rescue · Power package detected. Uninstall it and reboot before enabling.",
                13, BADGE_WARN_TEXT, Gravity.START);
        legacyWarningView.setPadding(dp(12), dp(10), dp(12), dp(10));
        legacyWarningView.setBackground(roundRect(BADGE_WARN_BG, 12, Color.rgb(122, 89, 34)));
        add(card, legacyWarningView, 10);

        powerSwitch = styledSwitch("Double Power");
        bindPowerToggle(powerSwitch);
        add(card, powerSwitch, 10);

        TextView steps = text(
                "Setup: 1) Enable Controller Rescue in LSPosed/Vector for System Framework (system/0)  "
                        + "2) Full reboot (re-apply temp root if used)  3) Turn switch on & test",
                12, TEXT_SECONDARY, Gravity.START);
        steps.setPadding(dp(12), dp(10), dp(12), dp(10));
        steps.setBackground(roundRect(ELEVATED, 12, 0));
        add(card, steps, 8);

        add(page, card, 10);
    }

    private void buildVolumeCard(LinearLayout page) {
        LinearLayout card = cardContainer();

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView heading = text("Volume Keys · Accessibility", 17, TEXT_PRIMARY, Gravity.START);
        heading.setTypeface(null, Typeface.BOLD);
        top.addView(heading, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView caution = pill("CAUTION · QUEST 3", UiState.Tone.WARN);
        LinearLayout.LayoutParams cParams = wrapParams();
        cParams.leftMargin = dp(8);
        top.addView(caution, cParams);
        add(card, top, 0);

        TextView desc = text(
                "Works without LSPosed, but turns on Android Accessibility key filtering. "
                        + "On Quest 3 Horizon OS (such as build 52433670036000520) this can enlarge or offset panels (Issue #1). "
                        + "Prefer Double Power if you have LSPosed/Vector.",
                13, TEXT_SECONDARY, Gravity.START);
        add(card, desc, 6);

        volUpSwitch = styledSwitch("Double Volume Up");
        bindPrefSwitch(volUpSwitch, "shortcut");
        add(card, volUpSwitch, 10);

        volDownSwitch = styledSwitch("Double Volume Down");
        bindPrefSwitch(volDownSwitch, "shortcutDown");
        add(card, volDownSwitch, 4);

        volumeHintView = text("", 12, BADGE_WARN_TEXT, Gravity.START);
        volumeHintView.setPadding(dp(12), dp(9), dp(12), dp(9));
        volumeHintView.setBackground(roundRect(ELEVATED, 12, 0));
        add(card, volumeHintView, 8);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        enableVolumeBtn = button("Enable volume access", false);
        enableVolumeBtn.setOnClickListener(view -> confirmEnableAccessibility(enableVolumeBtn));
        LinearLayout.LayoutParams enParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        enParams.rightMargin = dp(6);
        btnRow.addView(enableVolumeBtn, enParams);

        disableVolumeBtn = button("Disable volume access", false);
        disableVolumeBtn.setOnClickListener(view -> {
            disableVolumeBtn.setEnabled(false);
            AccessibilitySetup.disable(this, () -> {
                disableVolumeBtn.setEnabled(true);
                refresh();
            });
        });
        LinearLayout.LayoutParams disParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        disParams.leftMargin = dp(6);
        btnRow.addView(disableVolumeBtn, disParams);
        add(card, btnRow, 12);

        add(page, card, 12);
    }

    private void buildTestingCard(LinearLayout page) {
        LinearLayout card = cardContainer();

        testSwitch = styledSwitch("Test shortcuts (no repair)");
        testSwitch.setOnCheckedChangeListener((view, enabled) -> {
            prefs().edit().putBoolean("test", enabled).commit();
            refresh();
        });
        add(card, testSwitch, 0);

        TextView testDesc = text(
                "Detects Double Power or Volume shortcuts safely without restarting the sensor service.",
                13, TEXT_SECONDARY, Gravity.START);
        add(card, testDesc, 4);

        TextView privacy = text(
                "Root required · No internet permission · No analytics · Local logs only (last 10 runs).",
                12, TEXT_SECONDARY, Gravity.CENTER);
        add(card, privacy, 14);

        add(page, card, 12);
    }

    private LinearLayout statusRow(String title, String subtitle, TextView badge) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        TextView titleView = text(title, 14, TEXT_PRIMARY, Gravity.START);
        titleView.setTypeface(null, Typeface.BOLD);
        labels.addView(titleView);
        TextView subView = text(subtitle, 12, TEXT_SECONDARY, Gravity.START);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subParams.topMargin = dp(2);
        labels.addView(subView, subParams);

        row.addView(labels, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams badgeParams = wrapParams();
        badgeParams.leftMargin = dp(10);
        row.addView(badge, badgeParams);
        return row;
    }

    private void bindPrefSwitch(Switch toggle, String key) {
        toggle.setOnCheckedChangeListener((view, enabled) -> {
            prefs().edit().putBoolean(key, enabled).apply();
            refresh();
        });
    }

    private void bindPowerToggle(Switch toggle) {
        toggle.setOnCheckedChangeListener((view, enabled) -> {
            powerBusy = true;
            toggle.setEnabled(false);
            PowerSettings.set(this, enabled, () -> {
                powerBusy = false;
                toggle.setEnabled(true);
                refresh();
            });
        });
    }

    private void syncSwitch(Switch toggle, boolean checked, Runnable rebind) {
        if (toggle == null || toggle.isChecked() == checked) return;
        toggle.setOnCheckedChangeListener(null);
        toggle.setChecked(checked);
        rebind.run();
    }

    private void confirmEnableAccessibility(Button trigger) {
        new AlertDialog.Builder(this)
                .setTitle("Horizon OS accessibility warning")
                .setMessage("Volume shortcuts turn on Android Accessibility (accessibility_enabled=1) with key-event filtering.\n\n"
                        + "On Quest 3 Horizon OS (such as build 52433670036000520), enabling Accessibility Services has been reported to enlarge or offset OS panels and block pointer input. Double Power (LSPosed) avoids Accessibility.\n\n"
                        + "Setup keeps existing services, refuses to turn on dormant services or magnification flags, and rolls back if binding fails. If panels still break, recover over ADB:\n"
                        + "adb shell settings put secure accessibility_enabled 0\n"
                        + "adb shell settings delete secure enabled_accessibility_services")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Enable anyway", (dialog, which) -> {
                    trigger.setEnabled(false);
                    AccessibilitySetup.enable(this, () -> {
                        trigger.setEnabled(true);
                        refresh();
                    });
                })
                .show();
    }

    private void showAdbHelp() {
        TextView body = text(
                "If Horizon OS panels become enlarged or offset after enabling Accessibility:\n\n"
                        + "1. Disable global accessibility (stops key filter immediately):\n"
                        + "adb shell settings --user 0 put secure accessibility_enabled 0\n\n"
                        + "2. Clear saved services (only if you do not use another accessibility app):\n"
                        + "adb shell settings --user 0 delete secure enabled_accessibility_services\n\n"
                        + "3. Reset scaling if panels stay enlarged, then reboot:\n"
                        + "adb shell settings --user 0 put secure accessibility_display_magnification_enabled 0\n"
                        + "adb shell settings --user 0 put secure touch_exploration_enabled 0\n"
                        + "adb shell settings put system font_scale 1.0\n"
                        + "adb reboot\n\n"
                        + "Replace 0 with the output of: adb shell am get-current-user",
                13, TEXT_PRIMARY, Gravity.START);
        body.setTextIsSelectable(true);
        body.setPadding(dp(24), dp(12), dp(24), dp(8));
        new AlertDialog.Builder(this)
                .setTitle("Quest 3 ADB recovery help")
                .setView(body)
                .setPositiveButton("Done", null)
                .show();
    }

    private void tickCooldown() {
        SharedPreferences p = prefs();
        String raw = p.getString("status", "");
        long deadline = UiStatus.cooldownDeadline(raw, p.getLong("last", 0));
        long now = System.currentTimeMillis();
        if (deadline > now) {
            if (statusView != null) statusView.setText(UiStatus.remaining(deadline, now));
            if (visible) refreshHandler.postDelayed(cooldownTick, 1000);
        } else {
            refresh();
        }
    }

    private void refresh() {
        refreshHandler.removeCallbacks(cooldownTick);
        SharedPreferences p = prefs();
        String raw = p.getString("status", "");
        long deadline = UiStatus.cooldownDeadline(raw, p.getLong("last", 0));
        long now = System.currentTimeMillis();
        if (statusView != null) {
            statusView.setText(deadline > 0 ? UiStatus.remaining(deadline, now) : UiStatus.friendly(raw));
        }
        if (visible && deadline > now) refreshHandler.postDelayed(cooldownTick, 1000);

        boolean testOn = p.getBoolean("test", false);
        if (testBadge != null) testBadge.setVisibility(testOn ? View.VISIBLE : View.GONE);

        boolean powerPref = p.getBoolean("powerShortcut", false);
        boolean powerGlobal = readPowerGlobalFlag();
        boolean legacy = legacyInstalled;
        boolean volUpOn = p.getBoolean("shortcut", false);
        boolean volDownOn = p.getBoolean("shortcutDown", false);
        boolean anyVolOn = volUpOn || volDownOn;
        boolean a11yConnected = VolumeService.connected;
        boolean hasSnapshot = AccessibilitySetup.hasSnapshot(this);
        boolean a11yActive = AccessibilitySetup.isActive(this);
        boolean systemEnabledWithSelf = readSystemAccessibilityHasSelf();
        String rootState = p.getString("rootState", "");
        PowerPolicy.SupportTier tier = PowerPolicy.tier(Build.VERSION.SDK_INT, Build.VERSION.INCREMENTAL,
                Build.MODEL, Build.MANUFACTURER, Build.BRAND);

        if (modeSummaryView != null) {
            modeSummaryView.setText(UiState.modeSummary(powerPref && powerGlobal && !legacy,
                    a11yConnected, anyVolOn));
        }

        applyBadge(rootBadgeView, UiState.rootBadge(rootState));
        applyBadge(powerBadgeView, UiState.powerBadge(powerPref, powerGlobal, legacy));
        applyBadge(accessibilityBadgeView, UiState.accessibilityBadge(a11yConnected, hasSnapshot, systemEnabledWithSelf));
        applyBadge(buildBadgeView, UiState.buildBadge(tier, Build.VERSION.INCREMENTAL));

        if (legacyWarningView != null) legacyWarningView.setVisibility(legacy ? View.VISIBLE : View.GONE);
        if (quickDisableBtn != null) quickDisableBtn.setVisibility(a11yActive ? View.VISIBLE : View.GONE);

        if (!powerBusy) {
            syncSwitch(powerSwitch, powerPref, () -> bindPowerToggle(powerSwitch));
        }
        syncSwitch(volUpSwitch, volUpOn, () -> bindPrefSwitch(volUpSwitch, "shortcut"));
        syncSwitch(volDownSwitch, volDownOn, () -> bindPrefSwitch(volDownSwitch, "shortcutDown"));
        syncSwitch(testSwitch, testOn, () -> testSwitch.setOnCheckedChangeListener((view, enabled) -> {
            prefs().edit().putBoolean("test", enabled).commit();
            refresh();
        }));

        if (volumeHintView != null) {
            volumeHintView.setText(UiState.volumeHint(a11yConnected, anyVolOn));
            volumeHintView.setTextColor(a11yConnected && anyVolOn ? BADGE_OK_TEXT : BADGE_WARN_TEXT);
        }
        if (disableVolumeBtn != null) {
            styleButton(disableVolumeBtn, a11yActive ? DANGER_BG : ELEVATED,
                    a11yActive ? DANGER_BORDER : CARD_BORDER, a11yActive ? DANGER_TEXT : MINT);
        }
    }

    private boolean readPowerGlobalFlag() {
        try {
            return Settings.Global.getInt(getContentResolver(), POWER_GLOBAL_KEY, 0) == 1;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean readSystemAccessibilityHasSelf() {
        try {
            int enabled = Settings.Secure.getInt(getContentResolver(), AccessibilityPolicy.KEY_ENABLED, 0);
            if (enabled != 1) return false;
            String list = Settings.Secure.getString(getContentResolver(), AccessibilityPolicy.KEY_SERVICES);
            return AccessibilityPolicy.containsSelf(AccessibilityPolicy.parse(list));
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private boolean isLegacyCompanionInstalled() {
        try {
            getPackageManager().getPackageInfo(LEGACY_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException absent) {
            return false;
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private String appVersion() {
        try {
            String name = getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            return (name == null || name.trim().isEmpty()) ? "0.4.2" : name.trim();
        } catch (Exception ignored) {
            return "0.4.2";
        }
    }

    private LinearLayout cardContainer() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(18), dp(20), dp(18));
        card.setBackground(roundRect(CARD, 20, CARD_BORDER));
        return card;
    }

    private View divider() {
        View line = new View(this);
        line.setBackgroundColor(DIVIDER);
        line.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
        return line;
    }

    private TextView text(String label, int size, int color, int gravity) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(gravity);
        return view;
    }

    private TextView pill(String label, UiState.Tone tone) {
        TextView view = new TextView(this);
        view.setTextSize(11);
        view.setTypeface(null, Typeface.BOLD);
        view.setPadding(dp(10), dp(5), dp(10), dp(5));
        view.setGravity(Gravity.CENTER);
        applyBadge(view, new UiState.Badge(label, tone));
        return view;
    }

    private void applyBadge(TextView view, UiState.Badge badge) {
        if (view == null || badge == null) return;
        view.setText(badge.label);
        int bg;
        int fg;
        if (badge.tone == UiState.Tone.OK) {
            bg = BADGE_OK_BG;
            fg = BADGE_OK_TEXT;
        } else if (badge.tone == UiState.Tone.WARN) {
            bg = BADGE_WARN_BG;
            fg = BADGE_WARN_TEXT;
        } else {
            bg = BADGE_NEUTRAL_BG;
            fg = BADGE_NEUTRAL_TEXT;
        }
        view.setTextColor(fg);
        view.setBackground(roundRect(bg, 999, 0));
    }

    private Switch styledSwitch(String label) {
        Switch toggle = new Switch(this);
        toggle.setText(label);
        toggle.setTextSize(15);
        toggle.setTextColor(TEXT_PRIMARY);
        toggle.setMinHeight(dp(48));
        toggle.setPadding(dp(2), dp(6), dp(2), dp(6));
        int[][] states = { new int[]{ android.R.attr.state_checked }, new int[]{} };
        toggle.setThumbTintList(new ColorStateList(states, new int[]{ MINT, Color.rgb(180, 194, 186) }));
        toggle.setTrackTintList(new ColorStateList(states, new int[]{ Color.rgb(52, 112, 78), Color.rgb(48, 62, 56) }));
        return toggle;
    }

    private Button button(String label, boolean primary) {
        Button view = new Button(this);
        view.setText(label);
        view.setTextSize(primary ? 18 : 13);
        view.setTypeface(null, primary ? Typeface.BOLD : Typeface.NORMAL);
        view.setAllCaps(false);
        view.setMinHeight(dp(primary ? 64 : 48));
        view.setPadding(dp(14), dp(10), dp(14), dp(10));
        styleButton(view, primary ? MINT : ELEVATED, primary ? 0 : CARD_BORDER, primary ? BACKGROUND : TEXT_PRIMARY);
        return view;
    }

    private Button dangerButton(String label) {
        Button view = new Button(this);
        view.setText(label);
        view.setTextSize(14);
        view.setTypeface(null, Typeface.BOLD);
        view.setAllCaps(false);
        view.setMinHeight(dp(48));
        view.setPadding(dp(14), dp(10), dp(14), dp(10));
        styleButton(view, DANGER_BG, DANGER_BORDER, DANGER_TEXT);
        return view;
    }

    private void styleButton(Button view, int bg, int border, int textColor) {
        view.setTextColor(textColor);
        view.setBackground(roundRect(bg, 16, border));
    }

    private GradientDrawable roundRect(int fill, int radiusDp, int strokeColor) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) shape.setStroke(Math.max(1, dp(1)), strokeColor);
        return shape;
    }

    private LinearLayout.LayoutParams wrapParams() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private void add(LinearLayout parent, View child, int topMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(topMarginDp);
        parent.addView(child, params);
    }

    @Override public void onStart() {
        super.onStart();
        visible = true;
        legacyInstalled = isLegacyCompanionInstalled();
        prefs().registerOnSharedPreferenceChangeListener(listener);
        refresh();
    }

    @Override public void onStop() {
        visible = false;
        refreshHandler.removeCallbacks(cooldownTick);
        prefs().unregisterOnSharedPreferenceChangeListener(listener);
        super.onStop();
    }
}
