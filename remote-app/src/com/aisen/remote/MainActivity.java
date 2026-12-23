package com.aisen.remote;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.ConsumerIrManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final String PREFS = "aisen_remote";
    private static final String KEY_HOST = "tv_host";
    private static final String KEY_MODE = "mode_ir";
    private static final int REQ_SPEECH = 1001;

    private ConsumerIrManager ir;
    private final AdbClient adb = new AdbClient();
    private final ExecutorService connExec = Executors.newSingleThreadExecutor();
    private final ExecutorService cmdExec = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;

    private EditText hostInput;
    private EditText textInput;
    private TextView statusView;
    private Button connectBtn;
    private Button modeBtn;
    private LinearLayout numpadBox;

    private boolean forceIr = false;
    private volatile boolean connecting = false;
    private String pendingSharedText = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);
        forceIr = prefs.getBoolean(KEY_MODE, false);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#111318"));
        scroll.setFillViewport(true);

        final int padH = dp(12);
        final int padTop = dp(14);
        final int padBot = dp(24);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(padH, padTop, padH, padBot);
        scroll.addView(root, new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int l = 0, t = 0, r = 0, b = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets ins = insets.getInsets(
                    WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout()
                    | WindowInsets.Type.ime());
                l = ins.left;
                t = ins.top;
                r = ins.right;
                b = ins.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft();
                t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight();
                b = insets.getSystemWindowInsetBottom();
            }
            root.setPadding(padH + l, padTop + t, padH + r, padBot + b);
            return insets;
        });

        LinearLayout connRow = row();
        hostInput = edit("Auto-discover TV (optional IP)", prefs.getString(KEY_HOST, ""));
        hostInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        connRow.addView(hostInput, weighted(2.15f));
        connectBtn = btn("Auto", "#2563EB", v -> onConnectButton());
        connRow.addView(connectBtn, weighted(0.95f));
        modeBtn = btn("", "#334155", v -> {
            forceIr = !forceIr;
            prefs.edit().putBoolean(KEY_MODE, forceIr).apply();
            refreshModeLabel();
        });
        connRow.addView(modeBtn, weighted(0.95f));
        root.addView(connRow);

        statusView = new TextView(this);
        statusView.setTextColor(Color.parseColor("#94A3B8"));
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusView.setPadding(dp(4), dp(4), dp(4), dp(8));
        root.addView(statusView);

        LinearLayout topRow = row();
        topRow.addView(btn("PWR (IR)", "#B91C1C", v -> sendIr(IrNec.HEADER_MAIN, 0x000a, "IR Power")), weighted(1.1f));
        topRow.addView(btn("SOURCE", "#1D4ED8", v -> runSourcePicker()), weighted(1f));
        topRow.addView(btn("HDMI 1", "#1E293B", v -> runAdbScancode(791, "HDMI 1")), weighted(1f));
        topRow.addView(btn("HDMI 2", "#1E293B", v -> runAdbScancode(792, "HDMI 2")), weighted(1f));
        topRow.addView(btn("AV 1", "#1E293B", v -> runAdbScancode(787, "AV 1")), weighted(0.8f));
        root.addView(topRow);

        root.addView(sectionLabel("Keyboard / Voice (ADB) & Digits 0-9 (IR or ADB)"));
        LinearLayout kbRow = row();
        textInput = edit("Type, paste, or digits...", "");
        textInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        textInput.setOnEditorActionListener((tv, actionId, ev) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendTypedText();
                return true;
            }
            return false;
        });
        kbRow.addView(textInput, weighted(2.0f));
        kbRow.addView(btn("Mic", "#7C3AED", v -> startVoiceCapture()), weighted(0.62f));
        kbRow.addView(btn("Send", "#059669", v -> sendTypedText()), weighted(0.72f));
        kbRow.addView(btn("YT", "#991B1B", v -> sendSmartTubeSearch()), weighted(0.55f));
        kbRow.addView(btn("Ent", "#1D4ED8", v -> runShell("input keyevent 66 >/dev/null 2>&1", "Enter")), weighted(0.58f));
        kbRow.addView(btn("Del", "#334155", v -> runAdbScancode(14, "Backspace")), weighted(0.58f));
        root.addView(kbRow);

        root.addView(sectionLabel("Navigation (ADB fast / IR fallback)"));
        LinearLayout navTop = row();
        navTop.addView(btn("BACK", "#334155", v -> sendHybrid(158, 0x0040, "Back")), weighted(1f));
        navTop.addView(btn("UP", "#1E293B", v -> sendHybrid(103, 0x000b, "Up")), weighted(1.2f));
        navTop.addView(btn("HOME", "#334155", v -> sendHybrid(102, 0x001a, "Home")), weighted(1f));
        root.addView(navTop);

        LinearLayout navMid = row();
        navMid.addView(btn("LEFT", "#1E293B", v -> sendHybrid(105, 0x0010, "Left")), weighted(1f));
        navMid.addView(btn("OK", "#2563EB", v -> sendHybrid(28, 0x000d, "OK")), weighted(1.2f));
        navMid.addView(btn("RIGHT", "#1E293B", v -> sendHybrid(106, 0x0011, "Right")), weighted(1f));
        root.addView(navMid);

        LinearLayout navBot = row();
        navBot.addView(btn("MENU", "#334155", v -> sendHybrid(139, 0x0042, "Menu")), weighted(1f));
        navBot.addView(btn("DOWN", "#1E293B", v -> sendHybrid(108, 0x000e, "Down")), weighted(1.2f));
        navBot.addView(btn("INFO", "#334155", v -> sendHybrid(358, 0x0018, "Info")), weighted(1f));
        root.addView(navBot);

        LinearLayout vcRow = row();
        vcRow.addView(btn("VOL -", "#1E293B", v -> sendHybrid(114, 0x001c, "Vol-")), weighted(1f));
        vcRow.addView(btn("MUTE", "#475569", v -> sendHybrid(113, 0x000f, "Mute")), weighted(0.9f));
        vcRow.addView(btn("VOL +", "#1E293B", v -> sendHybrid(115, 0x0015, "Vol+")), weighted(1f));
        vcRow.addView(btn("CH -", "#1E293B", v -> sendHybrid(403, 0x001e, "Ch-")), weighted(0.85f));
        vcRow.addView(btn("CH +", "#1E293B", v -> sendHybrid(402, 0x001f, "Ch+")), weighted(0.85f));
        root.addView(vcRow);

        LinearLayout medRow = row();
        medRow.addView(btn("REW", "#1E293B", v -> sendHybrid(168, 0x0057, "Rewind")), weighted(1f));
        medRow.addView(btn("PLAY", "#1E293B", v -> sendHybrid(207, 0x0013, "Play")), weighted(1f));
        medRow.addView(btn("PAUSE", "#1E293B", v -> sendHybrid(119, 0x001b, "Pause")), weighted(1f));
        medRow.addView(btn("STOP", "#1E293B", v -> sendHybrid(128, 0x0014, "Stop")), weighted(1f));
        medRow.addView(btn("FF", "#1E293B", v -> sendHybrid(208, 0x0054, "FF")), weighted(1f));
        medRow.addView(btn("MOUSE", "#334155", v -> sendHybrid(1093, 0x0000, "IR Mouse")), weighted(1f));
        root.addView(medRow);

        root.addView(sectionLabel("Quick Launch (ADB)"));
        LinearLayout appRow = row();
        appRow.addView(btn("SmartTube", "#7F1D1D", v -> launch("org.smarttube.stable/com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity", "SmartTube")), weighted(1.1f));
        appRow.addView(btn("NOVA", "#1E3A8A", v -> launch("org.courville.nova/.browser.BrowserActivityVideo", "NOVA")), weighted(0.9f));
        appRow.addView(btn("Files", "#065F46", v -> launch("me.zhanghai.android.files/.filelist.FileListActivity", "Files")), weighted(0.8f));
        appRow.addView(btn("Settings", "#334155", v -> launch("com.cvte.settings/.Settings", "Settings")), weighted(1f));
        appRow.addView(btn("TV Set", "#334155", v -> launch("com.cvte.tv.setting/.TvSettingActivity", "TV Settings")), weighted(0.9f));
        root.addView(appRow);

        root.addView(sectionLabel("Safe Utilities (No Reset/Aging Keys)"));
        LinearLayout utilRow = row();
        utilRow.addView(btn("Numpad", "#334155", v -> {
            numpadBox.setVisibility(numpadBox.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        }), weighted(1f));
        utilRow.addView(btn("Wi-Fi", "#1E293B", v -> {
            if (!forceIr && adb.isConnected()) {
                launch("com.cvte.settings/.net.wifi.activity.WiFiActivity", "Wi-Fi");
            } else {
                sendIr(IrNec.HEADER_MAIN, 0x0049, "IR Wi-Fi");
            }
        }), weighted(0.85f));
        utilRow.addView(btn("FacMenu", "#334155", v -> {
            if (!forceIr && adb.isConnected()) {
                runShell("am startservice -n com.cvte.fac.menu/.app.TvMenuWindowManagerService -e com.cvte.fac.menu.commmand com.cvte.fac.menu.commmand.factory_menu >/dev/null 2>&1 &", "Factory Menu");
            } else {
                sendIr(IrNec.HEADER_FAC, 0x0018, "IR Factory Menu");
            }
        }), weighted(1f));
        utilRow.addView(btn("SW Info", "#1E293B", v -> sendIr(IrNec.HEADER_FAC, 0x000e, "IR SW Info")), weighted(0.95f));
        utilRow.addView(btn("Scan", "#1E293B", v -> autoConnect(true)), weighted(0.8f));
        root.addView(utilRow);

        numpadBox = new LinearLayout(this);
        numpadBox.setOrientation(LinearLayout.VERTICAL);
        numpadBox.setVisibility(View.GONE);
        int[][] numDefs = {
            {1, 2, 0x0001}, {2, 3, 0x0002}, {3, 4, 0x0003}, {4, 5, 0x0004}, {5, 6, 0x0005},
            {6, 7, 0x0006}, {7, 8, 0x0007}, {8, 9, 0x0008}, {9, 10, 0x0009}, {0, 11, 0x0045}
        };
        for (int r = 0; r < 2; r++) {
            LinearLayout nr = row();
            for (int c = 0; c < 5; c++) {
                final int[] d = numDefs[r * 5 + c];
                nr.addView(btn(String.valueOf(d[0]), "#1E293B", v -> sendHybrid(d[1], d[2], "Num " + d[0])), weighted(1f));
            }
            numpadBox.addView(nr);
        }
        root.addView(numpadBox);

        setContentView(scroll);
        refreshModeLabel();
        handleIncomingIntent(getIntent());
        autoConnect(false);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
        if (pendingSharedText != null && adb.isConnected()) {
            flushPendingShare();
        } else if (pendingSharedText != null && !connecting) {
            autoConnect(false);
        }
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            String shared = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (shared != null && !shared.trim().isEmpty()) {
                pendingSharedText = extractUrlOrText(shared.trim());
                textInput.setText(pendingSharedText);
            }
        }
    }

    private String extractUrlOrText(String raw) {
        for (String tok : raw.split("\\s+")) {
            if (tok.startsWith("http://") || tok.startsWith("https://")) {
                return tok;
            }
        }
        return raw;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        adb.close();
        connExec.shutdownNow();
        cmdExec.shutdownNow();
    }

    private void onConnectButton() {
        if (adb.isConnected()) {
            connExec.execute(() -> {
                adb.close();
                ui.post(() -> {
                    connectBtn.setText("Auto");
                    setStatus("ADB disconnected | IR ready");
                });
            });
            return;
        }
        autoConnect(false);
    }

    private void autoConnect(boolean forceScan) {
        if (connecting) return;
        connecting = true;
        final String typed = hostInput.getText().toString().trim();
        final String cached = prefs.getString(KEY_HOST, "").trim();
        ui.post(() -> {
            connectBtn.setText("...");
            setStatus(forceScan ? "Scanning LAN for TV..." : "Connecting to TV...");
        });

        connExec.execute(() -> {
            try {
                String target = null;
                int port = 5555;
                if (!forceScan) {
                    String firstTry = !typed.isEmpty() ? typed : cached;
                    if (!firstTry.isEmpty()) {
                        String h = firstTry;
                        int p = 5555;
                        int colon = firstTry.lastIndexOf(':');
                        if (colon > 0) {
                            h = firstTry.substring(0, colon);
                            try {
                                p = Integer.parseInt(firstTry.substring(colon + 1));
                            } catch (NumberFormatException ignored) {
                                p = 5555;
                            }
                        }
                        try {
                            adb.connect(h, p, this::onAdbLost);
                            target = h;
                            port = p;
                        } catch (Exception ignored) {
                            target = null;
                        }
                    }
                }

                if (target == null) {
                    ui.post(() -> setStatus("Scanning Wi-Fi LAN for CloudTV518..."));
                    String found = AdbClient.discoverTvHost(5555);
                    if (found == null) {
                        ui.post(() -> {
                            connectBtn.setText("Auto");
                            setStatus("TV not found on LAN (IR ready — power on TV or tap Scan)");
                        });
                        return;
                    }
                    adb.connect(found, 5555, this::onAdbLost);
                    target = found;
                    port = 5555;
                }

                final String saved = (port == 5555) ? target : (target + ":" + port);
                prefs.edit().putString(KEY_HOST, saved).apply();
                ui.post(() -> {
                    hostInput.setText(saved);
                    connectBtn.setText("Disconn");
                    setStatus("ADB " + (adb.isRoot() ? "root" : "shell") + " @ " + saved + " | IR: " + (ir != null && ir.hasIrEmitter() ? "OK" : "N/A"));
                    flushPendingShare();
                });
            } catch (Exception e) {
                ui.post(() -> {
                    connectBtn.setText("Auto");
                    setStatus("ADB failed: " + e.getMessage() + " (IR ready)");
                });
            } finally {
                connecting = false;
            }
        });
    }

    private void onAdbLost(String reason) {
        ui.post(() -> {
            connectBtn.setText("Auto");
            setStatus("ADB lost (" + reason + ") | IR ready");
        });
    }

    private void flushPendingShare() {
        final String share = pendingSharedText;
        if (share == null || !adb.isConnected()) return;
        pendingSharedText = null;
        cmdExec.execute(() -> {
            try {
                adb.openSmartTubeQueryOrUrl(share);
                ui.post(() -> setStatus("Sent to SmartTube: " + share));
            } catch (Exception e) {
                ui.post(() -> setStatus("Share err: " + e.getMessage()));
            }
        });
    }

    private void startVoiceCapture() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak search or text for TV");
        try {
            startActivityForResult(intent, REQ_SPEECH);
        } catch (ActivityNotFoundException e) {
            setStatus("No offline STT installed — install FUTO Voice Input (FOSS)");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> res = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (res != null && !res.isEmpty()) {
                String spoken = res.get(0).trim();
                textInput.setText(spoken);
                textInput.setSelection(spoken.length());
                if (adb.isConnected() && !forceIr) {
                    cmdExec.execute(() -> {
                        try {
                            adb.sendText(spoken);
                            ui.post(() -> setStatus("Voice typed (tap YT for SmartTube): " + spoken));
                        } catch (Exception e) {
                            ui.post(() -> setStatus("Voice text err: " + e.getMessage()));
                        }
                    });
                } else {
                    setStatus("Captured voice: " + spoken + " (connect ADB to send)");
                }
            }
        }
    }

    private void sendHybrid(int scancode, int irCmd, String label) {
        if (!forceIr && adb.isConnected()) {
            runAdbScancode(scancode, label);
        } else {
            sendIr(IrNec.HEADER_MAIN, irCmd, "IR " + label);
        }
    }

    private void sendIr(int header, int cmd, String label) {
        if (IrNec.send(ir, header, cmd)) {
            setStatus("Sent " + label + " (0x" + Integer.toHexString(header) + "/0x" + Integer.toHexString(cmd) + ")");
        } else {
            setStatus("IR blaster unavailable");
        }
    }

    private void sendIrDigits(String digits) {
        if (ir == null || !ir.hasIrEmitter()) {
            setStatus("IR blaster unavailable");
            return;
        }
        setStatus("Sending IR digits: " + digits);
        cmdExec.execute(() -> {
            for (int i = 0; i < digits.length(); i++) {
                int d = digits.charAt(i) - '0';
                if (d >= 0 && d <= 9) {
                    IrNec.send(ir, IrNec.HEADER_MAIN, IrNec.DIGIT_CMDS[d]);
                    if (i + 1 < digits.length()) {
                        try {
                            Thread.sleep(180);
                        } catch (InterruptedException ie) {
                            Thread.currentThread().interrupt();
                            return;
                        }
                    }
                }
            }
            ui.post(() -> {
                textInput.setText("");
                setStatus("Sent IR digits: " + digits);
            });
        });
    }

    private void runAdbScancode(int scancode, String label) {
        if (!adb.isConnected()) {
            setStatus("Tap Auto/Scan for ADB (" + label + ")");
            return;
        }
        cmdExec.execute(() -> {
            try {
                adb.sendScancode(scancode);
                ui.post(() -> setStatus("ADB: " + label));
            } catch (Exception e) {
                ui.post(() -> setStatus("ADB err: " + e.getMessage()));
            }
        });
    }

    private void runShell(String cmd, String label) {
        if (!adb.isConnected()) {
            setStatus("Tap Auto/Scan for ADB (" + label + ")");
            return;
        }
        cmdExec.execute(() -> {
            try {
                adb.sendShellLine(cmd);
                ui.post(() -> setStatus("ADB: " + label));
            } catch (Exception e) {
                ui.post(() -> setStatus("ADB err: " + e.getMessage()));
            }
        });
    }

    private void launch(String component, String label) {
        runShell("am start -n " + component + " >/dev/null 2>&1 &", "Launch " + label);
    }

    private void runSourcePicker() {
        if (!forceIr && adb.isConnected()) {
            launch("com.cvte.tv.globalui/.InputSourceActivity", "Source Picker");
        } else {
            sendIr(IrNec.HEADER_FAC, 0x0040, "IR Source KP1");
        }
    }

    private void sendTypedText() {
        String s = textInput.getText().toString();
        if (s.isEmpty()) return;
        if (forceIr || !adb.isConnected()) {
            String digits = s.trim();
            if (digits.matches("[0-9]+")) {
                sendIrDigits(digits);
            } else {
                setStatus("Digits 0-9 work via IR; connect ADB for letters");
            }
            return;
        }
        cmdExec.execute(() -> {
            try {
                adb.sendText(s);
                ui.post(() -> {
                    textInput.setText("");
                    setStatus("ADB text sent (" + s.length() + " chars)");
                });
            } catch (Exception e) {
                ui.post(() -> setStatus("ADB text err: " + e.getMessage()));
            }
        });
    }

    private void sendSmartTubeSearch() {
        String s = textInput.getText().toString().trim();
        if (s.isEmpty()) {
            launch("org.smarttube.stable/com.liskovsoft.smartyoutubetv2.tv.ui.main.SplashActivity", "SmartTube");
            return;
        }
        if (!adb.isConnected()) {
            setStatus("Tap Auto/Scan for SmartTube search");
            return;
        }
        cmdExec.execute(() -> {
            try {
                adb.openSmartTubeQueryOrUrl(s);
                ui.post(() -> {
                    textInput.setText("");
                    setStatus("SmartTube: " + s);
                });
            } catch (Exception e) {
                ui.post(() -> setStatus("SmartTube err: " + e.getMessage()));
            }
        });
    }

    private void refreshModeLabel() {
        modeBtn.setText(forceIr ? "Mode:IR" : "Mode:ADB");
        modeBtn.setBackground(rounded(forceIr ? "#B45309" : "#0F766E"));
    }

    private void setStatus(String s) {
        statusView.setText(s);
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setPadding(0, dp(3), 0, dp(3));
        return l;
    }

    private LinearLayout.LayoutParams weighted(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), w);
        lp.setMargins(dp(3), 0, dp(3), 0);
        return lp;
    }

    private TextView sectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#64748B"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(4), dp(8), dp(4), dp(2));
        return tv;
    }

    private EditText edit(String hint, String value) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(value);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#64748B"));
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        et.setSingleLine(true);
        et.setPadding(dp(10), dp(6), dp(10), dp(6));
        et.setBackground(rounded("#1E293B"));
        return et;
    }

    private Button btn(String label, String hex, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setBackground(rounded(hex));
        b.setOnClickListener(onClick);
        return b;
    }

    private GradientDrawable rounded(String hex) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor(hex));
        d.setCornerRadius(dp(8));
        return d;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
