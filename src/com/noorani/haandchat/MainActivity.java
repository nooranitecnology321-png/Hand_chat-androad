package com.noorani.haandchat;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * HAAND CHAT v2.2 — original WhatsApp-style chat UI (not a copy of WhatsApp assets).
 * Real online chat, groups, photo/voice/file messages and 1-to-1 WebRTC
 * voice/video calls (Firestore signaling) through the user's own Firebase
 * project (Auth + Firestore REST, free Spark plan). No fake users, messages,
 * statuses or calls. Group calls and killed-app push are labelled honestly
 * as later versions (push needs FCM + a server).
 */
public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private String lang = L.PS;
    private boolean dark = false;
    private Core.Config cfg;
    private FirebaseApi api;

    private String screen = "setup";   // setup | auth | guide | main | chat | newchat | newgroup | call | incoming
    private String guideReturn = "setup";
    private String tab = "chats";      // chats | status | calls | profile
    private boolean authSignup = true;   // new users land on Create account
    private boolean authByPhone = false; // email vs mobile-number account
    private boolean authBusy = false;
    private boolean actionBusy = false;
    private boolean resumed = false;
    private final java.util.Map<String, String> draftsByChat = new HashMap<>();
    private long lastReadMarkAt = 0;
    private String searchQuery = "";

    private List<Map<String, Object>> chats = new ArrayList<>();
    private List<Map<String, Object>> statuses = new ArrayList<>();
    private List<Map<String, Object>> messages = new ArrayList<>();
    private Map<String, Object> myProfile;
    private Map<String, Object> openChat;
    private boolean chatsLoaded = false, statusLoaded = false;
    private boolean busyChats = false, busyStatus = false, busyMessages = false;

    private LinearLayout chatsListBox, statusListBox, messagesBox, callsListBox;
    private ScrollView messagesScroll;
    private EditText messageInput;
    private boolean emojiOpen = false;
    private String draftText = "";
    private TextView chatSubtitleView;

    // v2 state
    private final Map<String, Integer> unreadCounts = new HashMap<>();
    private final Set<String> markedReadIds = new HashSet<>();
    private final Map<String, Bitmap> imageCache = new HashMap<>();
    private List<Map<String, Object>> callLog = new ArrayList<>();
    private boolean callsLoaded = false, busyCalls = false;
    private Map<String, Object> otherProfile;
    private long lastTypingSentAt = 0;

    // call state
    private Map<String, Object> activeCall;
    private Map<String, Object> incomingCall;
    private boolean iAmCaller = false, callVideo = false, callConnected = false;
    private boolean callMuted = false, callCameraOff = false, callSpeaker = false;
    private boolean answerApplied = false, calleeStarted = false, callEnding = false;
    private final Set<String> seenIceIds = new HashSet<>();
    private WebView callWebView;
    private TextView callStatusView, callTimerView;
    private Button muteBtn, cameraBtn, speakerBtn;
    private long callRingStartedAt = 0, callConnectedAt = 0;
    private Ringtone ringtone;
    private Vibrator vibrator;

    // voice recording / playback
    private MediaRecorder recorder;
    private File recordFile;
    private long recordStartedAt = 0;
    private boolean recording = false;
    private Button recordBtn;
    private MediaPlayer player;
    private String playingMsgId = "";

    private static final int REQ_PERMS = 41;
    private static final int REQ_NOTIF = 44;
    private static final int REQ_IMAGE = 42;
    private static final int REQ_FILE = 43;
    private Runnable pendingAfterPerms;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService exec = Executors.newCachedThreadPool();
    private Runnable poller;
    private Runnable globalPoller;   // presence heartbeat, all screens
    private Runnable incomingPoller; // incoming-call check, all screens
    private Runnable callPoller;     // active-call signaling
    private Runnable callTimerTick;

    // ---------------- lifecycle ----------------
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        prefs = getSharedPreferences("haandchat", MODE_PRIVATE);
        lang = prefs.getString("lang", L.PS);
        dark = prefs.getBoolean("dark", false);
        authByPhone = prefs.getBoolean("auth_by_phone", false);
        loadConfig();
        ensureApi();
        if (cfg == null || !cfg.isUsable()) screen = "setup";
        else if (api == null || !api.signedIn()) screen = "auth";
        else screen = "main";
        render();
        if ("main".equals(screen)) { loadChats(false); loadMyProfile(); }
        requestNotificationPermission();
        startGlobalPolling();
        if (api != null && api.signedIn()) {
            NotifyService.start(this);
            setPresenceAsync(true);
        }
        handleIntent(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        if (intent == null || api == null || !api.signedIn()) return;
        String callId = intent.getStringExtra("incomingCallId");
        String chatId = intent.getStringExtra("openChatId");
        if (callId != null && !callId.isEmpty() && activeCall == null) {
            exec.execute(() -> {
                try {
                    Map<String, Object> call = api.getCall(callId);
                    handler.post(() -> {
                        if (call != null && Core.CALL_RINGING.equals(Core.s(call, "status"))
                                && !Core.callTimedOut(call, System.currentTimeMillis()))
                            showIncomingCall(call);
                    });
                } catch (Exception ignored) { }
            });
        } else if (chatId != null && !chatId.isEmpty()) {
            exec.execute(() -> {
                try {
                    Map<String, Object> chat = api.getChat(chatId);
                    handler.post(() -> { if (chat != null) openChatScreen(chat); });
                } catch (Exception ignored) { }
            });
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        if ("chat".equals(screen) && openChat != null)
            prefs.edit().putString("foreground_chat_id", Core.s(openChat, "_id")).apply();
        if (api != null && api.signedIn()) {
            NotifyService.start(this);
            setPresenceAsync(true);
            startGlobalPolling();
        }
    }

    @Override protected void onPause() {
        resumed = false;
        saveDraft();
        prefs.edit().remove("foreground_chat_id").apply();
        if (api != null && api.signedIn() && activeCall == null) setPresenceAsync(false);
        super.onPause();
    }

    @Override protected void onDestroy() {
        stopPolling();
        if (globalPoller != null) handler.removeCallbacks(globalPoller);
        if (incomingPoller != null) handler.removeCallbacks(incomingPoller);
        stopCallPolling();
        stopRinging();
        releasePlayer();
        if (recording) stopRecording(false);
        exec.shutdownNow();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if ("call".equals(screen)) {
            endCall(Core.CALL_ENDED, true);
        } else if ("incoming".equals(screen)) {
            rejectIncomingCall();
        } else if ("chat".equals(screen) || "newchat".equals(screen) || "newgroup".equals(screen)) {
            saveDraft();
            prefs.edit().remove("foreground_chat_id").apply();
            screen = "main"; tab = "chats"; render(); loadChats(true);
        } else if ("guide".equals(screen)) {
            screen = guideReturn; render();
        } else if ("setup".equals(screen) && cfg != null && cfg.isUsable()) {
            screen = (api != null && api.signedIn()) ? "main" : "auth"; render();
        } else {
            super.onBackPressed();
        }
    }

    // ---------------- prefs / config / session ----------------
    private void loadConfig() {
        // Embedded default is the app's own project: a saved config for a
        // different project from an older version falls back to it (unless
        // explicitly saved in advanced settings). See Core.chooseConfig.
        String savedJson = prefs.getString("cfg_json", "");
        cfg = Core.chooseConfig(savedJson, DefaultConfig.JSON,
                prefs.getBoolean("cfg_explicit", false));
        // A session from another project can never work with this config:
        // drop it so the user lands on the account screen, not an error.
        if (cfg != null) {
            String sessionProject = prefs.getString("session_project", "");
            Core.Config savedCfg = Core.parseConfig(savedJson);
            boolean stale = (!sessionProject.isEmpty()
                    && !sessionProject.equals(cfg.projectId))
                    || (sessionProject.isEmpty() && savedCfg != null
                        && !savedCfg.projectId.equals(cfg.projectId)
                        && !prefs.getString("uid", "").isEmpty());
            if (stale) {
                prefs.edit().remove("idToken").remove("refreshToken")
                        .remove("uid").remove("email")
                        .remove("session_project").apply();
            }
        }
    }

    private void saveDraft() {
        if ("chat".equals(screen) && openChat != null && messageInput != null) {
            draftsByChat.put(Core.s(openChat, "_id"),
                    messageInput.getText().toString());
        }
    }

    private void ensureApi() {
        if (cfg == null || !cfg.isUsable()) { api = null; return; }
        api = new FirebaseApi(cfg);
        api.setSession(prefs.getString("idToken", ""), prefs.getString("refreshToken", ""),
                prefs.getString("uid", ""), prefs.getString("email", ""));
        api.setTokenListener((idToken, refreshToken, uid, email) ->
                prefs.edit().putString("idToken", idToken)
                        .putString("refreshToken", refreshToken)
                        .putString("uid", uid).putString("email", email)
                        .putString("session_project", cfg == null ? "" : cfg.projectId)
                        .apply());
    }

    private void clearSession() {
        NotifyService.stop(this);
        prefs.edit().remove("idToken").remove("refreshToken")
                .remove("uid").remove("email").remove("session_project").apply();
        chats.clear(); statuses.clear(); messages.clear();
        myProfile = null; openChat = null;
        chatsLoaded = false; statusLoaded = false;
        ensureApi();
    }

    private String myName() {
        if (myProfile != null && !Core.s(myProfile, "name").isEmpty())
            return Core.s(myProfile, "name");
        String n = prefs.getString("myName", "");
        if (n != null && !n.isEmpty()) return n;
        String e = api == null ? "" : api.email();
        String phone = Core.phoneFromAuthEmail(e);
        if (!phone.isEmpty()) return phone;
        int at = e.indexOf('@');
        return at > 0 ? e.substring(0, at) : e;
    }

    /** What to show as my identity: phone number for phone accounts, else email. */
    private String myIdentity() {
        if (myProfile != null && !Core.s(myProfile, "phone").isEmpty())
            return Core.s(myProfile, "phone");
        String e = api == null ? "" : api.email();
        String phone = Core.phoneFromAuthEmail(e);
        return phone.isEmpty() ? e : phone;
    }

    private String t(String key) { return L.t(lang, key); }

    // ---------------- theme ----------------
    private int col(String name) {
        if (!dark) {
            switch (name) {
                case "bg": return Color.parseColor("#ECE5DD");
                case "surface": return Color.WHITE;
                case "header": return Color.parseColor("#075E54");
                case "accent": return Color.parseColor("#128C7E");
                case "accent2": return Color.parseColor("#25D366");
                case "mine": return Color.parseColor("#DCF8C6");
                case "text": return Color.parseColor("#111B21");
                case "sub": return Color.parseColor("#667781");
                case "border": return Color.parseColor("#D9D9D9");
                case "input": return Color.WHITE;
            }
        } else {
            switch (name) {
                case "bg": return Color.parseColor("#0B141A");
                case "surface": return Color.parseColor("#1F2C34");
                case "header": return Color.parseColor("#1F2C34");
                case "accent": return Color.parseColor("#00A884");
                case "accent2": return Color.parseColor("#25D366");
                case "mine": return Color.parseColor("#005C4B");
                case "text": return Color.parseColor("#E9EDEF");
                case "sub": return Color.parseColor("#8696A0");
                case "border": return Color.parseColor("#2A3942");
                case "input": return Color.parseColor("#2A3942");
            }
        }
        return Color.BLACK;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable rounded(int fill, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }
    private LinearLayout.LayoutParams lpM(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private TextView tv(String text, int sizeSp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text);
        v.setTextSize(sizeSp);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }

    private Button btn(String text, int fill, int fg) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(fg);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setBackground(rounded(fill, 24));
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        return b;
    }

    private Button primaryBtn(String text) { return btn(text, col("accent"), Color.WHITE); }
    private Button ghostBtn(String text) { return btn(text, col("surface"), col("accent")); }

    private EditText input(String hint, boolean multiline, boolean password, boolean email) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(col("sub"));
        e.setTextColor(col("text"));
        e.setTextSize(16);
        e.setBackground(rounded(col("input"), 24));
        e.setPadding(dp(16), dp(12), dp(16), dp(12));
        int type = InputType.TYPE_CLASS_TEXT;
        if (multiline) type |= InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        if (password) type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
        if (email) type = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS;
        e.setInputType(type);
        if (multiline) { e.setMinLines(3); e.setGravity(Gravity.TOP | Gravity.START); }
        return e;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(col("surface"), 16));
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        return c;
    }

    private TextView avatar(String name, int sizeDp) {
        TextView a = new TextView(this);
        String n = name == null ? "" : name.trim();
        a.setText(n.isEmpty() ? "?" : n.substring(0, 1).toUpperCase(Locale.US));
        a.setTextColor(Color.WHITE);
        a.setTextSize(sizeDp / 2.2f);
        a.setTypeface(Typeface.DEFAULT_BOLD);
        a.setGravity(Gravity.CENTER);
        int[] palette = {0xFF128C7E, 0xFF075E54, 0xFF34B7F1, 0xFF7C4DFF,
                0xFFFF8A65, 0xFF26A69A, 0xFF5C6BC0, 0xFFEC407A};
        int idx = Math.abs(n.hashCode()) % palette.length;
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(palette[idx]);
        a.setBackground(d);
        a.setLayoutParams(lp(dp(sizeDp), dp(sizeDp)));
        return a;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(col("border"));
        v.setLayoutParams(lpM(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)), 72, 0, 0, 0));
        return v;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void copyText(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            toast(t("copied"));
        }
    }

    private void confirm(String message, Runnable onYes) {
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton(t("yes"), (d, w) -> onYes.run())
                .setNegativeButton(t("cancel"), null)
                .show();
    }

    private void showError(String key) { showError(key, ""); }

    private void showError(String key, String code) {
        if ("err_session".equals(key)) {
            clearSession();
            authSignup = false;
            screen = "auth";
            render();
        }
        String msg = t(key);
        // Never a mystery failure: show the server code for vague errors.
        if (code != null && !code.isEmpty()
                && ("err_generic".equals(key) || "err_server".equals(key)
                    || "err_rules".equals(key) || "err_not_found".equals(key)
                    || "err_bad_config".equals(key))) {
            msg += "\n(" + code + ")";
        }
        toast(msg);
    }

    // ---------------- async ----------------
    private interface BgTask { void run() throws Exception; }

    private void async(boolean showLoading, BgTask task, Runnable onOk) {
        if (showLoading) toast(t("loading"));
        exec.execute(() -> {
            try {
                task.run();
                handler.post(onOk);
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> { actionBusy = false; showError(e.key, e.code); });
            } catch (Exception e) {
                handler.post(() -> showError("err_generic"));
            }
        });
    }

    private void startPolling() {
        stopPolling();
        poller = () -> {
            if ("chat".equals(screen) && openChat != null) {
                loadMessages(true);
                refreshChatMeta();
                handler.postDelayed(poller, 5000);
            } else if ("main".equals(screen) && "chats".equals(tab)) {
                loadChats(true);
                handler.postDelayed(poller, 15000);
            } else if ("main".equals(screen) && "status".equals(tab)) {
                loadStatuses(true);
                handler.postDelayed(poller, 20000);
            } else if ("main".equals(screen) && "calls".equals(tab)) {
                loadCallLog(true);
                handler.postDelayed(poller, 20000);
            }
        };
        long first = "chat".equals(screen) ? 5000 : 15000;
        handler.postDelayed(poller, first);
    }

    private void stopPolling() {
        if (poller != null) handler.removeCallbacks(poller);
    }

    /** Incoming-call check + presence heartbeat, whichever screen is showing. */
    private void startGlobalPolling() {
        if (globalPoller != null) handler.removeCallbacks(globalPoller);
        globalPoller = () -> {
            if (api != null && api.signedIn()) {
                if (activeCall == null && incomingCall == null
                        && !"call".equals(screen) && !"incoming".equals(screen)) {
                    checkIncomingCalls();
                }
                if (resumed) setPresenceAsync(true);
            }
            handler.postDelayed(globalPoller, 30000);
        };
        // First incoming-call check sooner than the 30s heartbeat cadence:
        handler.postDelayed(() -> {
            if (api != null && api.signedIn() && activeCall == null && incomingCall == null)
                checkIncomingCalls();
        }, 1500);
        handler.postDelayed(globalPoller, 30000);
        // Faster incoming-call cadence while the app is open:
        if (incomingPoller != null) handler.removeCallbacks(incomingPoller);
        incomingPoller = new Runnable() {
            @Override public void run() {
                if (api != null && api.signedIn() && activeCall == null
                        && incomingCall == null && !"call".equals(screen)
                        && !"incoming".equals(screen)) {
                    checkIncomingCalls();
                }
                handler.postDelayed(this, 4000);
            }
        };
        handler.postDelayed(incomingPoller, 4000);
    }

    private void setPresenceAsync(boolean online) {
        if (api == null || !api.signedIn()) return;
        exec.execute(() -> {
            try { api.setPresence(online); } catch (Exception ignored) { }
        });
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    private String pendingDeniedKey = "err_call_perm";

    /** Run action now if perms granted, else request and run after grant. */
    private void withPermissions(String[] perms, Runnable action) {
        withPermissions(perms, action, "err_call_perm");
    }

    private void withPermissions(String[] perms, Runnable action, String deniedKey) {
        pendingDeniedKey = deniedKey;
        boolean all = true;
        for (String p : perms) {
            if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) all = false;
        }
        if (all) { action.run(); return; }
        pendingAfterPerms = action;
        requestPermissions(perms, REQ_PERMS);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                                     int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMS || pendingAfterPerms == null) return;
        boolean all = grantResults.length > 0;
        for (int r : grantResults) if (r != PackageManager.PERMISSION_GRANTED) all = false;
        Runnable action = pendingAfterPerms;
        pendingAfterPerms = null;
        if (all) action.run();
        else toast(t(pendingDeniedKey));
    }

    // ---------------- root render ----------------
    private void render() {
        stopPolling();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(col("bg"));
        root.setLayoutDirection(L.isRtl(lang) ? View.LAYOUT_DIRECTION_RTL
                : View.LAYOUT_DIRECTION_LTR);
        switch (screen) {
            case "setup": root.addView(setupView()); break;
            case "auth": root.addView(authView()); break;
            case "guide": root.addView(guideView()); break;
            case "chat": root.addView(chatView()); break;
            case "newchat": root.addView(newChatView()); break;
            case "newgroup": root.addView(newGroupView()); break;
            case "call": root.addView(callView()); break;
            case "incoming": root.addView(incomingCallView()); break;
            default: root.addView(mainView()); break;
        }
        setContentView(root);
        startPolling();
    }

    private LinearLayout header(String title, String subtitle, Runnable onBack,
                                Runnable onRefresh) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackgroundColor(col("header"));
        h.setPadding(dp(8), dp(10), dp(8), dp(10));
        if (onBack != null) {
            Button back = btn(L.isRtl(lang) ? "→" : "←", Color.TRANSPARENT, Color.WHITE);
            back.setTextSize(20);
            back.setContentDescription(t("back"));
            back.setOnClickListener(v -> onBack.run());
            h.addView(back, lp(dp(48), dp(48)));
        }
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(tv(title, 19, Color.WHITE, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            chatSubtitleView = tv(subtitle, 12, Color.parseColor("#CFE8E2"), false);
            texts.addView(chatSubtitleView);
        } else {
            chatSubtitleView = tv("", 12, Color.parseColor("#CFE8E2"), false);
            texts.addView(chatSubtitleView);
        }
        h.addView(texts, lp(0, ViewGroup.LayoutParams.WRAP_CONTENT));
        ((LinearLayout.LayoutParams) texts.getLayoutParams()).weight = 1;
        if (onRefresh != null) {
            Button r = btn("⟳", Color.TRANSPARENT, Color.WHITE);
            r.setTextSize(20);
            r.setContentDescription(t("refresh"));
            r.setOnClickListener(v -> onRefresh.run());
            h.addView(r, lp(dp(48), dp(48)));
        }
        return h;
    }

    private ScrollView scrollOf(View content) {
        ScrollView s = new ScrollView(this);
        s.addView(content);
        s.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) s.getLayoutParams()).weight = 1;
        return s;
    }

    private LinearLayout column(int pad) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
        return c;
    }

    private String rulesText() {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                getAssets().open("firestore.rules.txt"), StandardCharsets.UTF_8))) {
            StringBuilder b = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) b.append(line).append('\n');
            return b.toString();
        } catch (Exception e) {
            return "rules_version = '2'; // see firestore.rules in source";
        }
    }


    // ---------------- setup / auth / guide ----------------
    private View setupView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(header(t("app_name"), t("tagline"), null, null));
        LinearLayout c = column(16);
        TextView title = tv("💬 " + t("setup_title"), 22, col("text"), true);
        c.addView(title);
        TextView body = tv(t("setup_body"), 15, col("sub"), false);
        body.setPadding(0, dp(10), 0, dp(14));
        c.addView(body);
        EditText cfgInput = input(t("config_hint"), true, false, false);
        cfgInput.setMinLines(7);
        cfgInput.setTextSize(13);
        // Never display the embedded/saved config values; paste only to change.
        c.addView(cfgInput, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        Button save = primaryBtn(t("save"));
        save.setOnClickListener(v -> {
            Core.Config parsed = Core.parseConfig(cfgInput.getText().toString());
            if (parsed == null) { toast(t("err_config_parse")); return; }
            boolean projectChanged = cfg != null && !cfg.projectId.equals(parsed.projectId);
            cfg = parsed;
            prefs.edit().putString("cfg_json", Json.write(cfg.toMap()))
                    .putBoolean("cfg_explicit", true).apply();
            if (projectChanged) clearSession(); else ensureApi();
            toast(t("saved"));
            screen = (api != null && api.signedIn()) ? "main" : "auth";
            render();
            if ("main".equals(screen)) {
                loadChats(false); loadMyProfile();
                NotifyService.start(this); setPresenceAsync(true);
            }
        });
        c.addView(save, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 0, 0, 10));
        if (Core.parseConfig(DefaultConfig.JSON) != null) {
            Button restore = ghostBtn(t("restore_default"));
            restore.setOnClickListener(v -> {
                Core.Config def = Core.parseConfig(DefaultConfig.JSON);
                boolean projectChanged = cfg != null && !cfg.projectId.equals(def.projectId);
                prefs.edit().remove("cfg_json").remove("cfg_explicit").apply();
                cfg = def;
                if (projectChanged) clearSession(); else ensureApi();
                toast(t("saved"));
                screen = (api != null && api.signedIn()) ? "main" : "auth";
                render();
                if ("main".equals(screen)) {
                    loadChats(false); loadMyProfile();
                    NotifyService.start(this); setPresenceAsync(true);
                }
            });
            c.addView(restore, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 0, 0, 10));
        }
        Button guide = ghostBtn(t("guide"));
        guide.setOnClickListener(v -> { guideReturn = "setup"; screen = "guide"; render(); });
        c.addView(guide, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 0, 0, 10));
        c.addView(languageRow());
        root.addView(scrollOf(c));
        return root;
    }

    private LinearLayout languageRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        String[][] langs = {{L.PS, "پښتو"}, {L.FA, "دري"}, {L.EN, "English"}};
        for (String[] pair : langs) {
            boolean active = pair[0].equals(lang);
            Button b = btn(pair[1], active ? col("accent") : col("surface"),
                    active ? Color.WHITE : col("accent"));
            b.setOnClickListener(v -> {
                lang = pair[0];
                prefs.edit().putString("lang", lang).apply();
                render();
            });
            LinearLayout.LayoutParams p = lp(0, dp(48));
            p.weight = 1;
            p.setMargins(dp(4), dp(4), dp(4), dp(4));
            row.addView(b, p);
        }
        return row;
    }

    private View authView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(header(t("app_name"), t("tagline"), null, null));
        LinearLayout c = column(16);
        c.addView(tv(t("welcome"), 24, col("text"), true));
        // Create-account / Log-in tabs: both visible, no hidden toggle.
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        Button signupTab = btn(t("signup"),
                authSignup ? col("accent") : col("surface"),
                authSignup ? Color.WHITE : col("accent"));
        signupTab.setOnClickListener(v -> { authSignup = true; render(); });
        Button loginTab = btn(t("login"),
                !authSignup ? col("accent") : col("surface"),
                !authSignup ? Color.WHITE : col("accent"));
        loginTab.setOnClickListener(v -> { authSignup = false; render(); });
        LinearLayout.LayoutParams mp1 = lp(0, dp(52)); mp1.weight = 1;
        mp1.setMargins(0, dp(12), dp(6), dp(10));
        LinearLayout.LayoutParams mp2 = lp(0, dp(52)); mp2.weight = 1;
        mp2.setMargins(dp(6), dp(12), 0, dp(10));
        modeRow.addView(signupTab, mp1);
        modeRow.addView(loginTab, mp2);
        c.addView(modeRow);
        // Email / mobile-number tabs.
        LinearLayout idRow = new LinearLayout(this);
        idRow.setOrientation(LinearLayout.HORIZONTAL);
        Button emailTab = btn(t("auth_by_email"),
                !authByPhone ? col("accent") : col("surface"),
                !authByPhone ? Color.WHITE : col("accent"));
        emailTab.setOnClickListener(v -> {
            authByPhone = false;
            prefs.edit().putBoolean("auth_by_phone", false).apply();
            render();
        });
        Button phoneTab = btn(t("auth_by_phone"),
                authByPhone ? col("accent") : col("surface"),
                authByPhone ? Color.WHITE : col("accent"));
        phoneTab.setOnClickListener(v -> {
            authByPhone = true;
            prefs.edit().putBoolean("auth_by_phone", true).apply();
            render();
        });
        LinearLayout.LayoutParams ip1 = lp(0, dp(50)); ip1.weight = 1;
        ip1.setMargins(0, 0, dp(6), dp(12));
        LinearLayout.LayoutParams ip2 = lp(0, dp(50)); ip2.weight = 1;
        ip2.setMargins(dp(6), 0, 0, dp(12));
        idRow.addView(emailTab, ip1);
        idRow.addView(phoneTab, ip2);
        c.addView(idRow);

        LinearLayout form = card();
        EditText nameIn = input(t("name_hint"), false, false, false);
        if (authSignup) form.addView(nameIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        EditText idIn = input(t(authByPhone ? "phone_hint" : "email_hint"),
                false, false, !authByPhone);
        if (authByPhone) idIn.setInputType(InputType.TYPE_CLASS_PHONE);
        form.addView(idIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        EditText passIn = input(t("password_hint"), false, true, false);
        form.addView(passIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        Button showPass = ghostBtn(t("show_password"));
        final boolean[] passShown = {false};
        showPass.setOnClickListener(v -> {
            passShown[0] = !passShown[0];
            int sel = passIn.getSelectionStart();
            passIn.setInputType(InputType.TYPE_CLASS_TEXT
                    | (passShown[0] ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            passIn.setSelection(Math.max(0, Math.min(sel, passIn.length())));
            showPass.setText(t(passShown[0] ? "hide_password" : "show_password"));
        });
        form.addView(showPass, lpM(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        if (authByPhone) {
            TextView note = tv(t("phone_note"), 13, col("sub"), false);
            note.setPadding(0, 0, 0, dp(12));
            form.addView(note);
        }
        Button submit = primaryBtn(authSignup ? t("signup") : t("login"));
        submit.setOnClickListener(v -> submitAuth(nameIn, idIn, passIn));
        form.addView(submit, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        c.addView(form);
        Button guide = ghostBtn(t("guide"));
        guide.setOnClickListener(v -> { guideReturn = "auth"; screen = "guide"; render(); });
        c.addView(guide, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 12, 0, 10));
        Button change = ghostBtn(t("change_config"));
        change.setOnClickListener(v -> { screen = "setup"; render(); });
        c.addView(change, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 0, 0, 10));
        c.addView(languageRow());
        root.addView(scrollOf(c));
        return root;
    }

    private void submitAuth(EditText nameIn, EditText idIn, EditText passIn) {
        if (authBusy) return;
        if (api == null) { screen = "setup"; render(); return; }
        final boolean signup = authSignup;
        final boolean byPhone = authByPhone;
        final String name = Core.cleanName(nameIn.getText().toString());
        final String identifier = idIn.getText().toString().trim();
        String pass = passIn.getText().toString();
        while (pass.endsWith("\n") || pass.endsWith("\r"))
            pass = pass.substring(0, pass.length() - 1);
        final String password = pass;
        if (signup && name.isEmpty()) { toast(t("err_fill_fields")); return; }
        final String authEmail = Core.authEmailFor(identifier, byPhone);
        if (authEmail.isEmpty()) {
            toast(t(byPhone ? "err_bad_phone" : "err_bad_email"));
            return;
        }
        if (!Core.isValidPassword(password)) { toast(t("err_weak_password")); return; }
        final String phone = byPhone ? Core.normalizePhone(identifier) : "";
        authBusy = true;
        toast(t("loading"));
        exec.execute(() -> {
            String profileErrorKey = "";
            try {
                if (signup) {
                    try {
                        api.signUp(authEmail, password);
                    } catch (FirebaseApi.ApiException e) {
                        // Account may already exist (earlier attempt whose
                        // profile write failed, double tap, lost response):
                        // if the same password logs in, it is their account.
                        if (!"err_email_exists".equals(e.key)) throw e;
                        api.signIn(authEmail, password);
                    }
                } else {
                    api.signIn(authEmail, password);
                }
                // Profile: create/refresh, but a profile failure must never
                // strand a signed-in user on the auth screen.
                try {
                    Map<String, Object> existing = null;
                    boolean fetchFailed = false;
                    try { existing = api.myProfile(); }
                    catch (FirebaseApi.ApiException fe) { fetchFailed = true; }
                    if (signup || existing == null) {
                        String useName = !name.isEmpty() ? name
                                : (existing != null
                                    && !Core.s(existing, "name").isEmpty()
                                    ? Core.s(existing, "name") : myName());
                        String about = existing != null ? Core.s(existing, "about") : "";
                        String phoneArg = byPhone ? phone
                                : (existing != null
                                    && !Core.s(existing, "phone").isEmpty()
                                    ? null : "");
                        if (!fetchFailed || signup)
                            api.upsertProfile(useName, about, phoneArg);
                    } else {
                        api.setPresence(true);
                    }
                    myProfile = api.myProfile();
                    if (myProfile != null && !Core.s(myProfile, "name").isEmpty())
                        prefs.edit().putString("myName",
                                Core.s(myProfile, "name")).apply();
                    else if (!name.isEmpty())
                        prefs.edit().putString("myName", name).apply();
                } catch (FirebaseApi.ApiException pe) {
                    profileErrorKey = "err_profile_save";
                }
                final String warnKey = profileErrorKey;
                handler.post(() -> {
                    authBusy = false;
                    screen = "main"; tab = "chats"; render();
                    loadChats(false);
                    NotifyService.start(this); setPresenceAsync(true);
                    requestNotificationPermission();
                    if (!warnKey.isEmpty()) toast(t(warnKey));
                });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> {
                    authBusy = false;
                    String key = Core.authErrorKey(e.key, byPhone);
                    if (!signup && "err_bad_login".equals(key))
                        key = "err_bad_login_signup_hint";
                    showError(key, e.code);
                });
            } catch (Exception e) {
                handler.post(() -> {
                    authBusy = false;
                    showError("err_generic");
                });
            }
        });
    }

    private View guideView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(header(t("guide"), t("app_name"),
                () -> { screen = guideReturn; render(); }, null));
        LinearLayout c = column(16);
        TextView body = tv(t("guide_body"), 15, col("text"), false);
        body.setPadding(0, 0, 0, dp(14));
        c.addView(body);
        Button copy = primaryBtn(t("copy_rules"));
        copy.setOnClickListener(v -> copyText("Firestore Rules", rulesText()));
        c.addView(copy, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 0, 0, 12));
        LinearLayout rulesCard = card();
        TextView rules = tv(rulesText(), 11, col("sub"), false);
        rules.setTextIsSelectable(true);
        rules.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        rulesCard.addView(rules);
        c.addView(rulesCard);
        root.addView(scrollOf(c));
        return root;
    }

    // ---------------- main + bottom tabs ----------------
    private View mainView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        Runnable refresh = () -> {
            if ("status".equals(tab)) loadStatuses(false);
            else if ("calls".equals(tab)) { loadChats(false); loadCallLog(false); }
            else loadChats(false);
        };
        root.addView(header(t("app_name"), t("tagline"), null, refresh));
        View content;
        switch (tab) {
            case "status": content = statusTab(); break;
            case "calls": content = callsTab(); break;
            case "profile": content = profileTab(); break;
            default: content = chatsTab(); break;
        }
        root.addView(content);
        root.addView(bottomNav());
        return root;
    }

    private LinearLayout bottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(col("surface"));
        nav.setPadding(0, dp(4), 0, dp(6));
        String[][] tabs = {
                {"chats", "💬", t("tab_chats")},
                {"status", "◉", t("tab_status")},
                {"calls", "📞", t("tab_calls")},
                {"profile", "👤", t("tab_profile")}};
        for (String[] tb : tabs) {
            boolean active = tb[0].equals(tab);
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            TextView icon = tv(tb[1], 20, active ? col("accent") : col("sub"), false);
            icon.setGravity(Gravity.CENTER);
            TextView label = tv(tb[2], 12, active ? col("accent") : col("sub"), active);
            label.setGravity(Gravity.CENTER);
            item.addView(icon);
            item.addView(label);
            item.setContentDescription(tb[2]);
            item.setOnClickListener(v -> {
                tab = tb[0];
                render();
                if ("chats".equals(tab) && !chatsLoaded) loadChats(false);
                if ("status".equals(tab) && !statusLoaded) loadStatuses(false);
                if ("calls".equals(tab)) { if (!chatsLoaded) loadChats(false); loadCallLog(false); }
            });
            LinearLayout.LayoutParams p = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.weight = 1;
            nav.addView(item, p);
        }
        return nav;
    }

    private View chatsTab() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) c.getLayoutParams()).weight = 1;
        LinearLayout top = column(12);
        EditText search = input("🔍 " + t("search_hint"), false, false, false);
        search.setText(searchQuery);
        search.setSelection(searchQuery.length());
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            public void onTextChanged(CharSequence s, int a, int b, int d) {
                searchQuery = s.toString();
                renderChatRows();
            }
            public void afterTextChanged(Editable s) { }
        });
        top.addView(search);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button nc = primaryBtn("＋ " + t("new_chat"));
        nc.setOnClickListener(v -> { screen = "newchat"; render(); });
        Button ng = ghostBtn("👥 " + t("new_group"));
        ng.setOnClickListener(v -> { screen = "newgroup"; render(); });
        LinearLayout.LayoutParams p1 = lp(0, dp(50)); p1.weight = 1;
        p1.setMargins(0, dp(10), dp(6), 0);
        LinearLayout.LayoutParams p2 = lp(0, dp(50)); p2.weight = 1;
        p2.setMargins(dp(6), dp(10), 0, 0);
        row.addView(nc, p1);
        row.addView(ng, p2);
        top.addView(row);
        c.addView(top);
        chatsListBox = new LinearLayout(this);
        chatsListBox.setOrientation(LinearLayout.VERTICAL);
        chatsListBox.setBackgroundColor(col("surface"));
        c.addView(scrollOf(chatsListBox));
        renderChatRows();
        return c;
    }

    private void renderChatRows() {
        if (chatsListBox == null) return;
        chatsListBox.removeAllViews();
        String q = searchQuery.trim().toLowerCase(Locale.US);
        int shown = 0;
        for (Map<String, Object> chat : chats) {
            String title = Core.chatTitle(chat, api == null ? "" : api.uid(), t("group"));
            String last = Core.s(chat, "lastMessage");
            if (!q.isEmpty() && !title.toLowerCase(Locale.US).contains(q)
                    && !last.toLowerCase(Locale.US).contains(q)) continue;
            shown++;
            chatsListBox.addView(chatRow(chat, title, last));
            chatsListBox.addView(divider());
        }
        if (shown == 0) {
            TextView empty = tv(chats.isEmpty() ? t("no_chats") : t("no_results"),
                    15, col("sub"), false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(48), dp(24), dp(48));
            chatsListBox.addView(empty);
        }
    }

    private View chatRow(Map<String, Object> chat, String title, String last) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        boolean isGroup = "group".equals(Core.s(chat, "type"));
        row.addView(avatar(isGroup ? "👥" : title, 52));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(12), 0, dp(12), 0);
        TextView titleV = tv(title, 17, col("text"), true);
        titleV.setSingleLine(true);
        texts.addView(titleV);
        String preview = last.isEmpty()
                ? (isGroup ? Core.strList(chat, "members").size() + " " + t("members") : "")
                : (api != null && api.uid().equals(Core.s(chat, "lastSenderId"))
                    ? t("you") + ": " + last : last);
        TextView prevV = tv(preview, 14, col("sub"), false);
        prevV.setSingleLine(true);
        texts.addView(prevV);
        LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.weight = 1;
        row.addView(texts, tp);
        long when = Core.chatTime(chat);
        int unread = unreadCounts.containsKey(Core.s(chat, "_id"))
                ? unreadCounts.get(Core.s(chat, "_id")) : 0;
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setGravity(Gravity.END);
        if (when > 0) meta.addView(tv(formatTime(when), 12,
                unread > 0 ? col("accent") : col("sub"), unread > 0));
        if (unread > 0) {
            TextView badge = tv(String.valueOf(unread), 12, Color.WHITE, true);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(rounded(col("accent2"), 12));
            badge.setPadding(dp(8), dp(2), dp(8), dp(2));
            meta.addView(badge, lpM(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 0));
            prevV.setTextColor(col("text"));
            prevV.setTypeface(Typeface.DEFAULT_BOLD);
        }
        row.addView(meta);
        row.setOnClickListener(v -> openChatScreen(chat));
        return row;
    }

    private void openChatScreen(Map<String, Object> chat) {
        saveDraft();
        openChat = chat;
        messages = new ArrayList<>();
        otherProfile = null;
        emojiOpen = false;
        draftText = draftsByChat.getOrDefault(Core.s(chat, "_id"), "");
        prefs.edit().putString("foreground_chat_id", Core.s(chat, "_id")).apply();
        screen = "chat";
        render();
        loadMessages(false);
    }

    private View statusTab() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) c.getLayoutParams()).weight = 1;
        LinearLayout top = column(12);
        LinearLayout form = card();
        EditText statusIn = input(t("status_hint"), true, false, false);
        statusIn.setMinLines(2);
        form.addView(statusIn);
        Button post = primaryBtn(t("post_status"));
        post.setOnClickListener(v -> {
            if (actionBusy) return;
            String text = statusIn.getText().toString().trim();
            if (text.isEmpty()) { toast(t("err_message_empty")); return; }
            if (text.length() > 500) text = text.substring(0, 500);
            final String ft = text;
            actionBusy = true;
            async(true, () -> api.postStatus(myName(), ft), () -> {
                actionBusy = false;
                toast(t("saved"));
                loadStatuses(false);
            });
        });
        form.addView(post, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), 0, 10, 0, 0));
        top.addView(form);
        c.addView(top);
        statusListBox = new LinearLayout(this);
        statusListBox.setOrientation(LinearLayout.VERTICAL);
        statusListBox.setBackgroundColor(col("surface"));
        c.addView(scrollOf(statusListBox));
        renderStatusRows();
        return c;
    }

    private void renderStatusRows() {
        if (statusListBox == null) return;
        statusListBox.removeAllViews();
        if (statuses.isEmpty()) {
            TextView empty = tv(t("no_status"), 15, col("sub"), false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(40), dp(24), dp(40));
            statusListBox.addView(empty);
            return;
        }
        for (Map<String, Object> st : statuses) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            row.addView(avatar(Core.s(st, "name"), 48));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, dp(12), 0);
            texts.addView(tv(Core.s(st, "name"), 16, col("text"), true));
            texts.addView(tv(Core.s(st, "text"), 15, col("text"), false));
            texts.addView(tv(formatTime(Core.l(st, "createdAt")), 12, col("sub"), false));
            LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.weight = 1;
            row.addView(texts, tp);
            if (api != null && api.uid().equals(Core.s(st, "uid"))) {
                Button del = ghostBtn(t("delete"));
                String id = Core.s(st, "_id");
                del.setOnClickListener(v -> confirm(t("delete_status_q"), () ->
                        async(true, () -> api.deleteStatus(id), () -> loadStatuses(false))));
                row.addView(del);
            }
            statusListBox.addView(row);
            statusListBox.addView(divider());
        }
    }

    private View callsTab() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) c.getLayoutParams()).weight = 1;
        LinearLayout top = column(12);
        LinearLayout info = card();
        info.addView(tv("📞 " + t("calls_title"), 18, col("text"), true));
        TextView body = tv(t("calls_body"), 15, col("sub"), false);
        body.setPadding(0, dp(8), 0, 0);
        info.addView(body);
        top.addView(info);
        TextView friendLabel = tv(t("call_friend"), 16, col("text"), true);
        friendLabel.setPadding(0, dp(14), 0, dp(4));
        top.addView(friendLabel);
        c.addView(top);
        callsListBox = new LinearLayout(this);
        callsListBox.setOrientation(LinearLayout.VERTICAL);
        callsListBox.setBackgroundColor(col("surface"));
        c.addView(scrollOf(callsListBox));
        renderCallRows();
        return c;
    }

    private String otherUidOf(Map<String, Object> chat) {
        if (api == null) return "";
        for (String uid : Core.strList(chat, "members")) {
            if (!uid.equals(api.uid())) return uid;
        }
        return "";
    }

    private void renderCallRows() {
        if (callsListBox == null) return;
        callsListBox.removeAllViews();
        if (chats.isEmpty()) {
            LinearLayout box = column(16);
            TextView empty = tv(t("no_calls_chats"), 15, col("sub"), false);
            empty.setGravity(Gravity.CENTER);
            box.addView(empty);
            Button go = primaryBtn(t("go_chats"));
            go.setOnClickListener(v -> { tab = "chats"; render(); });
            box.addView(go, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), 0, 14, 0, 0));
            callsListBox.addView(box);
        }
        for (Map<String, Object> chat : chats) {
            String title = Core.chatTitle(chat, api == null ? "" : api.uid(), t("group"));
            boolean isGroup = "group".equals(Core.s(chat, "type"));
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            row.addView(avatar(isGroup ? "👥" : title, 48));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, dp(8), 0);
            TextView titleV = tv(title, 16, col("text"), true);
            titleV.setSingleLine(true);
            texts.addView(titleV);
            if (isGroup) texts.addView(tv(t("group_call_later"), 12, col("sub"), false));
            LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.weight = 1;
            row.addView(texts, tp);
            if (!isGroup) {
                String otherUid = otherUidOf(chat);
                Button voice = btn("📞", col("accent"), Color.WHITE);
                voice.setContentDescription(t("voice_call"));
                voice.setOnClickListener(v -> startCall(otherUid, title, false));
                row.addView(voice, lp(dp(52), dp(52)));
                Button video = btn("🎥", col("surface"), col("accent"));
                video.setContentDescription(t("video_call"));
                video.setOnClickListener(v -> startCall(otherUid, title, true));
                LinearLayout.LayoutParams vp = lp(dp(52), dp(52));
                vp.setMargins(dp(6), 0, 0, 0);
                row.addView(video, vp);
            }
            row.setOnClickListener(v -> openChatScreen(chat));
            callsListBox.addView(row);
            callsListBox.addView(divider());
        }
        // Call history
        TextView logLabel = tv(t("call_log"), 16, col("text"), true);
        logLabel.setPadding(dp(14), dp(16), dp(14), dp(6));
        callsListBox.addView(logLabel);
        if (callLog.isEmpty()) {
            TextView empty = tv(callsLoaded ? t("no_call_log") : t("loading"),
                    14, col("sub"), false);
            empty.setPadding(dp(14), dp(8), dp(14), dp(20));
            callsListBox.addView(empty);
            return;
        }
        for (Map<String, Object> call : callLog) {
            String name = Core.otherCallName(call, api == null ? "" : api.uid());
            boolean video = "video".equals(Core.s(call, "type"));
            String dirKey = Core.callDirectionKey(call, api == null ? "" : api.uid());
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(10), dp(14), dp(10));
            row.addView(avatar(name, 48));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(dp(12), 0, dp(8), 0);
            texts.addView(tv(name, 16,
                    "call_missed".equals(dirKey) ? Color.parseColor("#D32F2F") : col("text"), true));
            String sub = (video ? "🎥 " : "📞 ") + t(dirKey)
                    + " • " + formatTime(Core.l(call, "createdAt"));
            long dur = Core.l(call, "durationSec");
            if (dur > 0) sub += " • " + Core.formatDuration(dur);
            texts.addView(tv(sub, 13, col("sub"), false));
            LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.weight = 1;
            row.addView(texts, tp);
            String otherUid = Core.otherCallParty(call, api == null ? "" : api.uid());
            Button again = btn(video ? "🎥" : "📞", col("surface"), col("accent"));
            again.setContentDescription(t(video ? "video_call" : "voice_call"));
            again.setOnClickListener(v -> startCall(otherUid, name, video));
            row.addView(again, lp(dp(52), dp(52)));
            callsListBox.addView(row);
            callsListBox.addView(divider());
        }
    }

    private void loadCallLog(boolean silent) {
        if (api == null || !api.signedIn() || busyCalls) return;
        busyCalls = true;
        exec.execute(() -> {
            try {
                List<Map<String, Object>> rows = api.listMyCalls();
                handler.post(() -> {
                    busyCalls = false;
                    callLog = rows;
                    callsLoaded = true;
                    renderCallRows();
                });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> {
                    busyCalls = false;
                    if (!silent) showError(e.key);
                });
            }
        });
    }

    private View profileTab() {
        LinearLayout c = column(16);
        c.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) c.getLayoutParams()).weight = 1;
        if (api == null || !api.signedIn()) {
            c.addView(tv(t("not_signed_in"), 16, col("text"), false));
            Button login = primaryBtn(t("login"));
            login.setOnClickListener(v -> { screen = cfg == null ? "setup" : "auth"; render(); });
            c.addView(login, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(52), 0, 14, 0, 0));
            return scrollOf(c);
        }
        LinearLayout head = card();
        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        headRow.addView(avatar(myName(), 64));
        LinearLayout headTexts = new LinearLayout(this);
        headTexts.setOrientation(LinearLayout.VERTICAL);
        headTexts.setPadding(dp(14), 0, 0, 0);
        headTexts.addView(tv(myName(), 20, col("text"), true));
        headTexts.addView(tv(myIdentity(), 14, col("sub"), false));
        String about = myProfile == null ? "" : Core.s(myProfile, "about");
        if (!about.isEmpty()) headTexts.addView(tv(about, 14, col("sub"), false));
        headRow.addView(headTexts);
        head.addView(headRow);
        c.addView(head);

        LinearLayout edit = card();
        EditText nameIn = input(t("name_hint"), false, false, false);
        nameIn.setText(myName());
        edit.addView(nameIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        EditText aboutIn = input(t("about_hint"), false, false, false);
        aboutIn.setText(about);
        edit.addView(aboutIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        EditText phoneIn = input(t("phone_optional_hint"), false, false, false);
        phoneIn.setInputType(InputType.TYPE_CLASS_PHONE);
        String myPhone = myProfile == null ? "" : Core.s(myProfile, "phone");
        if (myPhone.isEmpty()) myPhone = Core.phoneFromAuthEmail(api.email());
        phoneIn.setText(myPhone);
        edit.addView(phoneIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        Button saveP = primaryBtn(t("save_profile"));
        saveP.setOnClickListener(v -> {
            String name = Core.cleanName(nameIn.getText().toString());
            String ab = aboutIn.getText().toString().trim();
            String phoneRaw = phoneIn.getText().toString().trim();
            if (name.isEmpty()) { toast(t("err_fill_fields")); return; }
            if (!phoneRaw.isEmpty() && !Core.isValidPhone(phoneRaw)) {
                toast(t("err_bad_phone")); return;
            }
            final String phoneArg = phoneRaw.isEmpty() ? "" : Core.normalizePhone(phoneRaw);
            async(true, () -> {
                api.upsertProfile(name, ab, phoneArg);
                myProfile = api.myProfile();
                prefs.edit().putString("myName", name).apply();
            }, () -> { toast(t("saved")); render(); });
        });
        edit.addView(saveP, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)));
        c.addView(edit, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 12, 0, 0));

        LinearLayout ids = card();
        ids.addView(tv(t("my_uid"), 14, col("sub"), true));
        TextView uidV = tv(api.uid(), 13, col("text"), false);
        uidV.setTextIsSelectable(true);
        uidV.setPadding(0, dp(6), 0, dp(10));
        ids.addView(uidV);
        LinearLayout idRow = new LinearLayout(this);
        idRow.setOrientation(LinearLayout.HORIZONTAL);
        Button copyUid = ghostBtn(t("copy_uid"));
        copyUid.setOnClickListener(v -> copyText("UID", api.uid()));
        boolean phoneAccount = Core.isPhoneAuthEmail(api.email());
        Button copyEmail = ghostBtn(t(phoneAccount ? "copy_phone" : "copy_email"));
        copyEmail.setOnClickListener(v -> copyText("Identity", myIdentity()));
        LinearLayout.LayoutParams ip1 = lp(0, dp(48)); ip1.weight = 1;
        ip1.setMargins(0, 0, dp(6), 0);
        LinearLayout.LayoutParams ip2 = lp(0, dp(48)); ip2.weight = 1;
        ip2.setMargins(dp(6), 0, 0, 0);
        idRow.addView(copyUid, ip1);
        idRow.addView(copyEmail, ip2);
        ids.addView(idRow);
        c.addView(ids, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 12, 0, 0));

        TextView langLabel = tv(t("language"), 15, col("text"), true);
        langLabel.setPadding(0, dp(16), 0, dp(4));
        c.addView(langLabel);
        c.addView(languageRow());
        TextView themeLabel = tv(t("theme"), 15, col("text"), true);
        themeLabel.setPadding(0, dp(12), 0, dp(4));
        c.addView(themeLabel);
        LinearLayout themeRow = new LinearLayout(this);
        themeRow.setOrientation(LinearLayout.HORIZONTAL);
        Button light = btn(t("theme_light"), !dark ? col("accent") : col("surface"),
                !dark ? Color.WHITE : col("accent"));
        light.setOnClickListener(v -> {
            dark = false; prefs.edit().putBoolean("dark", false).apply(); render();
        });
        Button darkB = btn(t("theme_dark"), dark ? col("accent") : col("surface"),
                dark ? Color.WHITE : col("accent"));
        darkB.setOnClickListener(v -> {
            dark = true; prefs.edit().putBoolean("dark", true).apply(); render();
        });
        LinearLayout.LayoutParams th1 = lp(0, dp(48)); th1.weight = 1;
        th1.setMargins(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams th2 = lp(0, dp(48)); th2.weight = 1;
        th2.setMargins(dp(4), dp(4), dp(4), dp(4));
        themeRow.addView(light, th1);
        themeRow.addView(darkB, th2);
        c.addView(themeRow);

        Button guide = ghostBtn(t("guide"));
        guide.setOnClickListener(v -> { guideReturn = "main"; screen = "guide"; render(); });
        c.addView(guide, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), 0, 14, 0, 0));
        Button change = ghostBtn(t("change_config"));
        change.setOnClickListener(v -> { screen = "setup"; render(); });
        c.addView(change, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), 0, 10, 0, 0));
        Button out = btn(t("sign_out"), Color.parseColor("#D32F2F"), Color.WHITE);
        out.setOnClickListener(v -> confirm(t("sign_out_q"), () -> {
            setPresenceAsync(false);
            clearSession();
            screen = "auth";
            render();
        }));
        c.addView(out, lpM(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), 0, 10, 0, 0));
        TextView notifNote = tv(t("notif_note"), 12, col("sub"), false);
        notifNote.setPadding(0, dp(14), 0, 0);
        c.addView(notifNote);
        TextView ver = tv(t("app_name") + " • " + t("version"), 12, col("sub"), false);
        ver.setGravity(Gravity.CENTER);
        ver.setPadding(0, dp(16), 0, dp(8));
        c.addView(ver);
        return scrollOf(c);
    }

    // ---------------- loaders ----------------
    private void loadMyProfile() {
        if (api == null || !api.signedIn()) return;
        exec.execute(() -> {
            try {
                Map<String, Object> p = api.myProfile();
                if (p == null) {
                    String phone = Core.phoneFromAuthEmail(api.email());
                    api.upsertProfile(myName(), "", phone.isEmpty() ? "" : phone);
                    p = api.myProfile();
                }
                final Map<String, Object> profile = p;
                handler.post(() -> {
                    Map<String, Object> p2 = profile;
                    if (p2 != null) {
                        myProfile = p2;
                        prefs.edit().putString("myName", Core.s(p2, "name")).apply();
                        if ("main".equals(screen) && "profile".equals(tab)) render();
                    }
                });
            } catch (Exception ignored) { }
        });
    }

    private void loadChats(boolean silent) {
        if (api == null || !api.signedIn() || busyChats) return;
        busyChats = true;
        exec.execute(() -> {
            try {
                List<Map<String, Object>> rows = api.listMyChats();
                Map<String, Integer> counts = new HashMap<>();
                for (Map<String, Object> chat : rows) {
                    String chatId = Core.s(chat, "_id");
                    long readAt = Core.nestedLong(chat, "readAt", api.uid());
                    if (!api.uid().equals(Core.s(chat, "lastSenderId"))
                            && Core.chatTime(chat) > readAt) {
                        try { counts.put(chatId, api.countUnread(chatId, readAt)); }
                        catch (Exception ignored) { counts.put(chatId, 1); }
                    } else {
                        counts.put(chatId, 0);
                    }
                }
                handler.post(() -> {
                    busyChats = false;
                    chats = rows;
                    unreadCounts.clear();
                    unreadCounts.putAll(counts);
                    chatsLoaded = true;
                    renderChatRows();
                    renderCallRows();
                });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> {
                    busyChats = false;
                    if (!silent) showError(e.key);
                });
            }
        });
    }

    private void loadStatuses(boolean silent) {
        if (api == null || !api.signedIn() || busyStatus) return;
        busyStatus = true;
        exec.execute(() -> {
            try {
                List<Map<String, Object>> rows = api.listStatuses();
                handler.post(() -> {
                    busyStatus = false;
                    statuses = rows;
                    statusLoaded = true;
                    renderStatusRows();
                });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> {
                    busyStatus = false;
                    if (!silent) showError(e.key);
                });
            }
        });
    }

    private void loadMessages(boolean silent) {
        if (api == null || !api.signedIn() || openChat == null || busyMessages) return;
        busyMessages = true;
        final String chatId = Core.s(openChat, "_id");
        exec.execute(() -> {
            try {
                List<Map<String, Object>> rows = api.listMessages(chatId);
                handler.post(() -> {
                    busyMessages = false;
                    if (openChat != null && chatId.equals(Core.s(openChat, "_id"))) {
                        messages = rows;
                        renderMessages();
                        markOpenChatRead(chatId, rows);
                    }
                });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> {
                    busyMessages = false;
                    if (!silent) showError(e.key);
                });
            }
        });
    }

    // ---------------- new chat / group ----------------
    private View newChatView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(header(t("new_chat_title"), t("app_name"),
                () -> { screen = "main"; tab = "chats"; render(); }, null));
        LinearLayout c = column(16);
        TextView body = tv(t("new_chat_body"), 15, col("sub"), false);
        body.setPadding(0, 0, 0, dp(14));
        c.addView(body);
        EditText friendIn = input(t("friend_hint"), false, false, false);
        c.addView(friendIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        Button start = primaryBtn(t("start_chat"));
        start.setOnClickListener(v -> {
            if (actionBusy) return;
            String id = friendIn.getText().toString().trim();
            if (id.isEmpty()) { toast(t("err_fill_fields")); return; }
            actionBusy = true;
            final Map<String, Object>[] holder = new Map[1];
            async(true, () -> {
                Map<String, Object> other = api.findUser(id);
                if (other == null) throw new FirebaseApi.ApiException("err_user_not_found", 404);
                if (api.uid().equals(Core.s(other, "uid")))
                    throw new FirebaseApi.ApiException("err_self_chat", 400);
                Map<String, Object> me = ensureMyProfile();
                holder[0] = api.openPrivateChat(me, other);
            }, () -> {
                actionBusy = false;
                loadChats(true);
                openChatScreen(holder[0]);
            });
        });
        c.addView(start, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        root.addView(scrollOf(c));
        return root;
    }

    private View newGroupView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(header(t("new_group_title"), t("app_name"),
                () -> { screen = "main"; tab = "chats"; render(); }, null));
        LinearLayout c = column(16);
        EditText nameIn = input(t("group_name_hint"), false, false, false);
        c.addView(nameIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        EditText membersIn = input(t("group_members_hint"), true, false, false);
        membersIn.setMinLines(3);
        c.addView(membersIn, lpM(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        Button create = primaryBtn(t("create_group"));
        create.setOnClickListener(v -> {
            if (actionBusy) return;
            String name = nameIn.getText().toString().trim();
            List<String> ids = Core.parseMembers(membersIn.getText().toString());
            if (name.isEmpty() || ids.isEmpty()) { toast(t("err_group_members")); return; }
            actionBusy = true;
            final Map<String, Object>[] holder = new Map[1];
            async(true, () -> {
                List<Map<String, Object>> others = new ArrayList<>();
                for (String id : ids) {
                    Map<String, Object> u = api.findUser(id);
                    if (u == null) throw new FirebaseApi.ApiException("err_user_not_found", 404);
                    if (!api.uid().equals(Core.s(u, "uid"))) others.add(u);
                }
                if (others.isEmpty())
                    throw new FirebaseApi.ApiException("err_group_members", 400);
                holder[0] = api.createGroup(name, ensureMyProfile(), others);
            }, () -> {
                actionBusy = false;
                loadChats(true);
                openChatScreen(holder[0]);
            });
        });
        c.addView(create, lp(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        root.addView(scrollOf(c));
        return root;
    }

    /** Fetch my profile, creating it first if this account has none yet. */
    private Map<String, Object> ensureMyProfile() throws FirebaseApi.ApiException {
        Map<String, Object> me = api.myProfile();
        if (me == null) {
            String phone = Core.phoneFromAuthEmail(api.email());
            api.upsertProfile(myName(), "", phone.isEmpty() ? "" : phone);
            me = api.myProfile();
        }
        if (me != null) myProfile = me;
        return me;
    }

    // ---------------- chat detail ----------------
    private View chatView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        String title = openChat == null ? t("tab_chats")
                : Core.chatTitle(openChat, api == null ? "" : api.uid(), t("group"));
        boolean isGroup = openChat != null && "group".equals(Core.s(openChat, "type"));
        String subtitle = isGroup
                ? Core.strList(openChat, "members").size() + " " + t("members") : "";
        // Custom header: back, title/subtitle (presence/typing), call buttons, refresh.
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.HORIZONTAL);
        h.setGravity(Gravity.CENTER_VERTICAL);
        h.setBackgroundColor(col("header"));
        h.setPadding(dp(8), dp(10), dp(8), dp(10));
        Button back = btn(L.isRtl(lang) ? "→" : "←", Color.TRANSPARENT, Color.WHITE);
        back.setTextSize(20);
        back.setContentDescription(t("back"));
        back.setOnClickListener(v -> {
            saveDraft();
            prefs.edit().remove("foreground_chat_id").apply();
            screen = "main"; tab = "chats"; render(); loadChats(true);
        });
        h.addView(back, lp(dp(48), dp(48)));
        h.addView(avatar(isGroup ? "👥" : title, 42));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(dp(10), 0, dp(6), 0);
        TextView titleV = tv(title, 18, Color.WHITE, true);
        titleV.setSingleLine(true);
        texts.addView(titleV);
        chatSubtitleView = tv(subtitle, 12, Color.parseColor("#CFE8E2"), false);
        chatSubtitleView.setSingleLine(true);
        texts.addView(chatSubtitleView);
        LinearLayout.LayoutParams tp = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        tp.weight = 1;
        h.addView(texts, tp);
        if (openChat != null) {
            String otherUid = otherUidOf(openChat);
            Button voice = btn("📞", Color.TRANSPARENT, Color.WHITE);
            voice.setTextSize(19);
            voice.setContentDescription(t("voice_call"));
            voice.setOnClickListener(v -> {
                if (isGroup) toast(t("group_call_later"));
                else startCall(otherUid, title, false);
            });
            h.addView(voice, lp(dp(48), dp(48)));
            Button video = btn("🎥", Color.TRANSPARENT, Color.WHITE);
            video.setTextSize(19);
            video.setContentDescription(t("video_call"));
            video.setOnClickListener(v -> {
                if (isGroup) toast(t("group_call_later"));
                else startCall(otherUid, title, true);
            });
            h.addView(video, lp(dp(48), dp(48)));
        }
        Button refresh = btn("⟳", Color.TRANSPARENT, Color.WHITE);
        refresh.setTextSize(20);
        refresh.setContentDescription(t("refresh"));
        refresh.setOnClickListener(v -> { loadMessages(false); refreshChatMeta(); });
        h.addView(refresh, lp(dp(48), dp(48)));
        root.addView(h);

        messagesBox = new LinearLayout(this);
        messagesBox.setOrientation(LinearLayout.VERTICAL);
        messagesBox.setPadding(dp(10), dp(10), dp(10), dp(10));
        messagesScroll = new ScrollView(this);
        messagesScroll.addView(messagesBox);
        messagesScroll.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, 0));
        ((LinearLayout.LayoutParams) messagesScroll.getLayoutParams()).weight = 1;
        root.addView(messagesScroll);
        renderMessages();

        if (emojiOpen) root.addView(emojiRow());
        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(8), dp(6), dp(8), dp(8));
        Button emoji = btn(t("emoji"), col("surface"), col("text"));
        emoji.setTextSize(18);
        emoji.setOnClickListener(v -> {
            draftText = messageInput == null ? "" : messageInput.getText().toString();
            emojiOpen = !emojiOpen;
            render();
        });
        composer.addView(emoji, lp(dp(48), dp(52)));
        Button attach = btn("📎", col("surface"), col("text"));
        attach.setTextSize(18);
        attach.setContentDescription(t("attach"));
        attach.setOnClickListener(v -> showAttachDialog());
        LinearLayout.LayoutParams ap = lp(dp(48), dp(52));
        ap.setMargins(dp(4), 0, 0, 0);
        composer.addView(attach, ap);
        messageInput = input(t("message_hint"), true, false, false);
        if (!draftText.isEmpty()) {
            messageInput.setText(draftText);
            messageInput.setSelection(draftText.length());
        }
        messageInput.setMinLines(1);
        messageInput.setMaxLines(4);
        messageInput.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s2, int a, int b, int d) { }
            public void onTextChanged(CharSequence s2, int a, int b, int d) {
                maybeSendTyping();
            }
            public void afterTextChanged(Editable s2) { }
        });
        LinearLayout.LayoutParams ip = lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
        ip.weight = 1;
        ip.setMargins(dp(6), 0, dp(6), 0);
        composer.addView(messageInput, ip);
        recordBtn = btn(recording ? "⏹️" : "🎤",
                recording ? Color.parseColor("#D32F2F") : col("surface"),
                recording ? Color.WHITE : col("text"));
        recordBtn.setTextSize(18);
        recordBtn.setContentDescription(t("voice_msg"));
        recordBtn.setOnClickListener(v -> {
            if (recording) stopRecording(true);
            else startRecording();
        });
        composer.addView(recordBtn, lp(dp(48), dp(52)));
        Button send = btn("➤", col("accent"), Color.WHITE);
        send.setTextSize(18);
        send.setContentDescription(t("send"));
        send.setOnClickListener(v -> sendCurrentMessage());
        LinearLayout.LayoutParams sp = lp(dp(52), dp(52));
        sp.setMargins(dp(4), 0, 0, 0);
        composer.addView(send, sp);
        root.addView(composer);
        refreshChatMeta();
        return root;
    }

    private void maybeSendTyping() {
        if (openChat == null || api == null || !api.signedIn()) return;
        long now = System.currentTimeMillis();
        if (now - lastTypingSentAt < 2500) return;
        lastTypingSentAt = now;
        final String chatId = Core.s(openChat, "_id");
        exec.execute(() -> {
            try { api.setTyping(chatId); } catch (Exception ignored) { }
        });
    }

    /** Presence/typing subtitle + fresh chat doc. */
    private void refreshChatMeta() {
        if (api == null || !api.signedIn() || openChat == null) return;
        final String chatId = Core.s(openChat, "_id");
        final String otherUid = otherUidOf(openChat);
        final boolean isGroup = "group".equals(Core.s(openChat, "type"));
        exec.execute(() -> {
            try {
                Map<String, Object> chat = api.getChat(chatId);
                Map<String, Object> other = otherUid.isEmpty() ? null : api.getUser(otherUid);
                handler.post(() -> {
                    if (!"chat".equals(screen) || openChat == null
                            || !chatId.equals(Core.s(openChat, "_id"))) return;
                    if (chat != null) openChat = chat;
                    if (other != null) otherProfile = other;
                    if (chatSubtitleView == null) return;
                    long now = System.currentTimeMillis();
                    String sub;
                    if (isGroup) {
                        String typingName = "";
                        for (String uid : Core.strList(openChat, "members")) {
                            if (!uid.equals(api.uid()) && Core.isTyping(openChat, uid, now)) {
                                typingName = memberName(openChat, uid);
                                break;
                            }
                        }
                        sub = typingName.isEmpty()
                                ? Core.strList(openChat, "members").size() + " " + t("members")
                                : typingName + " " + t("typing");
                    } else if (Core.isTyping(openChat, otherUid, now)) {
                        sub = t("typing");
                    } else if (Core.isOnline(otherProfile, now)) {
                        sub = "● " + t("online");
                    } else if (otherProfile != null && Core.l(otherProfile, "lastSeen") > 0) {
                        sub = t("last_seen") + " " + formatTime(Core.l(otherProfile, "lastSeen"));
                    } else {
                        sub = "";
                    }
                    chatSubtitleView.setText(sub);
                });
            } catch (Exception ignored) { }
        });
    }

    private String memberName(Map<String, Object> chat, String uid) {
        Object mt = chat == null ? null : chat.get("memberTitles");
        if (mt instanceof Map) {
            Object n = ((Map<?, ?>) mt).get(uid);
            if (n != null && !String.valueOf(n).isEmpty()) return String.valueOf(n);
        }
        return uid;
    }

    /** Mark incoming messages read + chat readAt (unread badge / ticks). */
    private void markOpenChatRead(String chatId, List<Map<String, Object>> rows) {
        if (api == null || !api.signedIn()) return;
        boolean anyNew = false;
        for (Map<String, Object> msg : rows) {
            if (Core.needsReadMark(msg, api.uid())
                    && !markedReadIds.contains(Core.s(msg, "_id"))) { anyNew = true; break; }
        }
        long nowMs = System.currentTimeMillis();
        if (!anyNew && nowMs - lastReadMarkAt < 30000) return;
        lastReadMarkAt = nowMs;
        exec.execute(() -> {
            int marked = 0;
            for (Map<String, Object> msg : rows) {
                String id = Core.s(msg, "_id");
                if (Core.needsReadMark(msg, api.uid()) && !markedReadIds.contains(id)
                        && marked < 50) {
                    try {
                        api.markMessageRead(chatId, msg);
                        markedReadIds.add(id);
                        marked++;
                    } catch (Exception ignored) { }
                }
            }
            try { api.setChatRead(chatId, System.currentTimeMillis()); }
            catch (Exception ignored) { }
            handler.post(() -> {
                unreadCounts.put(chatId, 0);
            });
        });
    }

    private LinearLayout emojiRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setBackgroundColor(col("surface"));
        row.setPadding(dp(6), dp(6), dp(6), dp(6));
        String[] emojis = {"😀", "😂", "❤️", "👍", "🤲", "👋", "😢", "🔥"};
        for (String e : emojis) {
            Button b = btn(e, Color.TRANSPARENT, col("text"));
            b.setTextSize(20);
            b.setOnClickListener(v -> {
                if (messageInput != null) {
                    int pos = Math.max(0, messageInput.getSelectionStart());
                    messageInput.getText().insert(pos, e);
                    messageInput.requestFocus();
                }
            });
            row.addView(b, lp(dp(44), dp(44)));
        }
        return row;
    }

    private void sendCurrentMessage() {
        if (openChat == null || messageInput == null) return;
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty()) { toast(t("err_message_empty")); return; }
        if (text.length() > 4000) text = text.substring(0, 4000);
        final String ft = text;
        final String chatId = Core.s(openChat, "_id");
        draftText = "";
        draftsByChat.remove(chatId);
        messageInput.setText("");
        final Map<String, Object>[] holder = new Map[1];
        exec.execute(() -> {
            try {
                holder[0] = api.sendMessage(chatId, myName(), ft, "text");
                handler.post(() -> {
                    if (holder[0] != null) {
                        addMessageUnique(holder[0]);
                        renderMessages();
                    }
                    loadMessages(true);
                });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> {
                    if (messageInput != null) messageInput.setText(ft);
                    showError(e.key);
                });
            }
        });
    }

    private void addMessageUnique(Map<String, Object> msg) {
        String id = Core.s(msg, "_id");
        for (Map<String, Object> m : messages) {
            if (id.equals(Core.s(m, "_id"))) return;
        }
        messages.add(msg);
        Core.sortByCreatedAsc(messages);
    }

    private void renderMessages() {
        if (messagesBox == null) return;
        boolean nearBottom = true;
        if (messagesScroll != null && messagesScroll.getChildCount() > 0) {
            View child = messagesScroll.getChildAt(0);
            nearBottom = messagesScroll.getScrollY() + messagesScroll.getHeight()
                    >= child.getHeight() - dp(240);
        }
        final boolean scrollDown = nearBottom;
        messagesBox.removeAllViews();
        if (messages.isEmpty()) {
            TextView empty = tv(t("no_messages"), 15, col("sub"), false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(48), dp(24), dp(48));
            messagesBox.addView(empty);
            return;
        }
        boolean isGroup = openChat != null && "group".equals(Core.s(openChat, "type"));
        int maxW = (int) (getResources().getDisplayMetrics().widthPixels * 0.72);
        for (Map<String, Object> msg : messages) {
            boolean mine = api != null && api.uid().equals(Core.s(msg, "senderId"));
            String type = Core.s(msg, "type");
            if (type.isEmpty()) type = "text";
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.HORIZONTAL);
            wrap.setGravity(mine ? Gravity.END : Gravity.START);
            LinearLayout bubble = new LinearLayout(this);
            bubble.setOrientation(LinearLayout.VERTICAL);
            bubble.setBackground(rounded(mine ? col("mine") : col("surface"), 14));
            bubble.setPadding(dp(12), dp(8), dp(12), dp(6));
            if (isGroup && !mine) {
                bubble.addView(tv(Core.s(msg, "senderName"), 13, col("accent"), true));
            }
            if ("image".equals(type)) {
                Bitmap bmp = decodeImageCached(msg);
                if (bmp != null) {
                    ImageView iv = new ImageView(this);
                    iv.setImageBitmap(bmp);
                    iv.setAdjustViewBounds(true);
                    iv.setMaxWidth(maxW);
                    iv.setContentDescription(t("photo"));
                    iv.setOnClickListener(v -> showImageFull(bmp));
                    bubble.addView(iv, lp(maxW, ViewGroup.LayoutParams.WRAP_CONTENT));
                } else {
                    bubble.addView(tv(t("preview_photo"), 16, col("text"), false));
                }
                String cap = Core.s(msg, "text");
                if (!cap.isEmpty()) {
                    TextView capV = tv(cap, 15, col("text"), false);
                    capV.setMaxWidth(maxW);
                    bubble.addView(capV);
                }
            } else if ("voice".equals(type)) {
                long dur = Core.l(msg, "durationSec");
                boolean playing = Core.s(msg, "_id").equals(playingMsgId);
                Button play = btn((playing ? t("pause") : t("play"))
                                + "  🎤 " + Core.formatDuration(dur),
                        mine ? col("accent") : col("surface"),
                        mine ? Color.WHITE : col("accent"));
                play.setOnClickListener(v -> toggleVoicePlayback(msg));
                bubble.addView(play);
            } else if ("file".equals(type)) {
                String name = Core.s(msg, "text");
                long sizeKb = Math.max(1, Core.l(msg, "size") / 1024);
                TextView fv = tv("📎 " + name + "\n" + sizeKb + " KB", 15, col("text"), false);
                fv.setMaxWidth(maxW);
                bubble.addView(fv);
                Button save = ghostBtn(t("save"));
                save.setOnClickListener(v -> saveFileMessage(msg));
                bubble.addView(save, lpM(ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 0));
            } else {
                TextView body = tv(Core.s(msg, "text"), 16, col("text"), false);
                body.setMaxWidth(maxW);
                bubble.addView(body);
            }
            String timeText = formatTime(Core.l(msg, "createdAt"));
            if (mine) {
                int tick = Core.tickState(msg, api == null ? "" : api.uid());
                timeText += tick == 2 ? "  ✓✓" : "  ✓";
            }
            TextView time = tv(timeText, 11,
                    mine && Core.tickState(msg, api == null ? "" : api.uid()) == 2
                            ? Color.parseColor("#34B7F1") : col("sub"), false);
            time.setGravity(Gravity.END);
            bubble.addView(time);
            LinearLayout.LayoutParams bp = lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.setMargins(dp(4), dp(3), dp(4), dp(3));
            wrap.addView(bubble, bp);
            messagesBox.addView(wrap);
        }
        if (messagesScroll != null && scrollDown)
            messagesScroll.post(() -> messagesScroll.fullScroll(View.FOCUS_DOWN));
    }

    private Bitmap decodeImageCached(Map<String, Object> msg) {
        String id = Core.s(msg, "_id");
        Bitmap cached = imageCache.get(id);
        if (cached != null) return cached;
        try {
            byte[] bytes = Base64.decode(Core.s(msg, "data"), Base64.DEFAULT);
            Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if (bmp != null && imageCache.size() < 40) imageCache.put(id, bmp);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    private void showImageFull(Bitmap bmp) {
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(bmp);
        iv.setAdjustViewBounds(true);
        new AlertDialog.Builder(this).setView(iv)
                .setPositiveButton(t("back"), null).show();
    }

    // ---------------- v2: attach photo / file ----------------
    private void showAttachDialog() {
        new AlertDialog.Builder(this)
                .setTitle(t("attach"))
                .setItems(new String[]{t("send_photo"), t("send_file")}, (d, which) -> {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType(which == 0 ? "image/*" : "*/*");
                    startActivityForResult(i, which == 0 ? REQ_IMAGE : REQ_FILE);
                })
                .setNegativeButton(t("cancel"), null)
                .show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        if (openChat == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_IMAGE) sendPhoto(uri);
        else if (requestCode == REQ_FILE) sendFile(uri);
    }

    private byte[] readAll(InputStream in, int cap) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > cap) return null;
        }
        return out.toByteArray();
    }

    private void sendPhoto(Uri uri) {
        final String chatId = Core.s(openChat, "_id");
        toast(t("loading"));
        exec.execute(() -> {
            try {
                Bitmap bmp;
                BitmapFactory.Options bounds = new BitmapFactory.Options();
                bounds.inJustDecodeBounds = true;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    BitmapFactory.decodeStream(in, null, bounds);
                }
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 1;
                while (Math.max(bounds.outWidth, bounds.outHeight)
                        / (opts.inSampleSize * 2) >= 1024) {
                    opts.inSampleSize *= 2;
                }
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    bmp = BitmapFactory.decodeStream(in, null, opts);
                }
                if (bmp == null) throw new FirebaseApi.ApiException("err_media", 400);
                int maxDim = 1024;
                int w = bmp.getWidth(), h = bmp.getHeight();
                if (Math.max(w, h) > maxDim) {
                    float scale = (float) maxDim / Math.max(w, h);
                    bmp = Bitmap.createScaledBitmap(bmp,
                            Math.max(1, Math.round(w * scale)),
                            Math.max(1, Math.round(h * scale)), true);
                }
                byte[] jpeg = null;
                for (int q = 80; q >= 30; q -= 10) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    bmp.compress(Bitmap.CompressFormat.JPEG, q, bos);
                    jpeg = bos.toByteArray();
                    if (jpeg.length <= 450000) break;
                }
                if (jpeg == null || jpeg.length > Core.MAX_MEDIA_RAW)
                    throw new FirebaseApi.ApiException("err_too_big", 400);
                String b64 = Base64.encodeToString(jpeg, Base64.NO_WRAP);
                Map<String, Object> saved = api.sendMediaMessage(chatId, myName(), "image",
                        "", b64, "image/jpeg", 0, t("preview_photo"));
                handler.post(() -> { addMessageUnique(saved); renderMessages(); loadMessages(true); });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> showError(e.key));
            } catch (Exception e) {
                handler.post(() -> showError("err_media"));
            }
        });
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0 && c.getString(idx) != null) return c.getString(idx);
            }
        } catch (Exception ignored) { }
        String seg = uri.getLastPathSegment();
        return seg == null || seg.isEmpty() ? "file" : seg;
    }

    private void sendFile(Uri uri) {
        final String chatId = Core.s(openChat, "_id");
        toast(t("loading"));
        exec.execute(() -> {
            try {
                byte[] bytes;
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    bytes = readAll(in, Core.MAX_MEDIA_RAW);
                }
                if (bytes == null) throw new FirebaseApi.ApiException("err_too_big", 400);
                if (bytes.length == 0) throw new FirebaseApi.ApiException("err_media", 400);
                String name = displayName(uri);
                if (name.length() > 200) name = name.substring(0, 200);
                String mime = getContentResolver().getType(uri);
                String b64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
                Map<String, Object> saved = api.sendMediaMessage(chatId, myName(), "file",
                        name, b64, mime == null ? "application/octet-stream" : mime, 0,
                        t("preview_file") + " " + name);
                handler.post(() -> { addMessageUnique(saved); renderMessages(); loadMessages(true); });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> showError(e.key));
            } catch (Exception e) {
                handler.post(() -> showError("err_media"));
            }
        });
    }

    private void saveFileMessage(Map<String, Object> msg) {
        exec.execute(() -> {
            try {
                byte[] bytes = Base64.decode(Core.s(msg, "data"), Base64.DEFAULT);
                String name = Core.s(msg, "text");
                if (name.isEmpty()) name = "haand-file";
                name = name.replaceAll("[/\\\\]", "_").replaceAll("^\\.+", "_");
                if (name.trim().isEmpty()) name = "haand-file";
                if (Build.VERSION.SDK_INT >= 29) {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
                    String mime = Core.s(msg, "mime");
                    if (!mime.isEmpty()) cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    Uri out = getContentResolver().insert(
                            MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (out == null) throw new Exception("no uri");
                    try (java.io.OutputStream os = getContentResolver().openOutputStream(out)) {
                        os.write(bytes);
                    }
                } else {
                    File dir = getExternalFilesDir(null);
                    try (FileOutputStream fos = new FileOutputStream(new File(dir, name))) {
                        fos.write(bytes);
                    }
                }
                handler.post(() -> toast(t("saved")));
            } catch (Exception e) {
                handler.post(() -> showError("err_media"));
            }
        });
    }

    // ---------------- v2: voice messages ----------------
    private void startRecording() {
        saveDraft();
        draftText = draftsByChat.getOrDefault(
                openChat == null ? "" : Core.s(openChat, "_id"), "");
        withPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, () -> {
            try {
                recordFile = new File(getCacheDir(), "voice-" + System.currentTimeMillis() + ".m4a");
                recorder = new MediaRecorder();
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                recorder.setAudioEncodingBitRate(24000);
                recorder.setAudioSamplingRate(16000);
                recorder.setAudioChannels(1);
                recorder.setMaxDuration(Core.MAX_VOICE_SEC * 1000);
                recorder.setOutputFile(recordFile.getAbsolutePath());
                recorder.setOnInfoListener((mr, what, extra) -> {
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED)
                        handler.post(() -> stopRecording(true));
                });
                recorder.prepare();
                recorder.start();
                recording = true;
                recordStartedAt = System.currentTimeMillis();
                toast(t("recording"));
                render();
            } catch (Exception e) {
                recording = false;
                toast(t("err_mic_perm"));
            }
        }, "err_mic_perm");
    }

    private void stopRecording(boolean send) {
        if (!recording) return;
        recording = false;
        long durSec = Math.max(1, (System.currentTimeMillis() - recordStartedAt) / 1000);
        try {
            if (recorder != null) { recorder.stop(); }
        } catch (Exception ignored) {
            send = false; // too short / failed: do not send a broken file
        }
        try {
            if (recorder != null) { recorder.release(); recorder = null; }
        } catch (Exception ignored) { }
        saveDraft();
        draftText = draftsByChat.getOrDefault(
                openChat == null ? "" : Core.s(openChat, "_id"), "");
        if ("chat".equals(screen)) render();
        if (!send || recordFile == null || !recordFile.exists() || openChat == null) return;
        final String chatId = Core.s(openChat, "_id");
        final File file = recordFile;
        exec.execute(() -> {
            try {
                byte[] bytes;
                try (InputStream in = new FileInputStream(file)) {
                    bytes = readAll(in, Core.MAX_MEDIA_RAW);
                }
                if (bytes == null) throw new FirebaseApi.ApiException("err_too_big", 400);
                if (bytes.length == 0) throw new FirebaseApi.ApiException("err_media", 400);
                String b64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
                Map<String, Object> saved = api.sendMediaMessage(chatId, myName(), "voice",
                        "", b64, "audio/mp4", durSec, t("preview_voice"));
                handler.post(() -> { addMessageUnique(saved); renderMessages(); loadMessages(true); });
            } catch (FirebaseApi.ApiException e) {
                handler.post(() -> showError(e.key));
            } catch (Exception e) {
                handler.post(() -> showError("err_media"));
            }
        });
    }

    private void toggleVoicePlayback(Map<String, Object> msg) {
        String id = Core.s(msg, "_id");
        if (id.equals(playingMsgId) && player != null) {
            if (player.isPlaying()) player.pause();
            else player.start();
            renderMessages();
            return;
        }
        releasePlayer();
        try {
            byte[] bytes = Base64.decode(Core.s(msg, "data"), Base64.DEFAULT);
            File f = new File(getCacheDir(), "play-" + id + ".m4a");
            try (FileOutputStream fos = new FileOutputStream(f)) { fos.write(bytes); }
            player = new MediaPlayer();
            player.setDataSource(f.getAbsolutePath());
            player.setOnCompletionListener(mp -> {
                playingMsgId = "";
                releasePlayer();
                if ("chat".equals(screen)) renderMessages();
            });
            player.prepare();
            player.start();
            playingMsgId = id;
            renderMessages();
        } catch (Exception e) {
            playingMsgId = "";
            toast(t("err_media"));
        }
    }

    private void releasePlayer() {
        try {
            if (player != null) { player.stop(); player.release(); }
        } catch (Exception ignored) { }
        player = null;
    }

    // ---------------- v2: calls ----------------
    private void checkIncomingCalls() {
        if (api == null || !api.signedIn()) return;
        exec.execute(() -> {
            try {
                List<Map<String, Object>> ringing = api.listIncomingCalls();
                if (!ringing.isEmpty()) {
                    Map<String, Object> call = ringing.get(0);
                    handler.post(() -> {
                        if (activeCall == null && incomingCall == null)
                            showIncomingCall(call);
                    });
                }
            } catch (Exception ignored) { }
        });
    }

    private void showIncomingCall(Map<String, Object> call) {
        incomingCall = call;
        prefs.edit().putString("incoming_call_id", Core.s(call, "_id")).apply();
        screen = "incoming";
        render();
        startRinging();
        // Auto-expire the ringing screen if the caller gives up.
        handler.postDelayed(() -> {
            if (incomingCall != null
                    && Core.s(incomingCall, "_id").equals(Core.s(call, "_id"))
                    && Core.callTimedOut(call, System.currentTimeMillis())) {
                stopRinging();
                incomingCall = null;
                prefs.edit().remove("incoming_call_id").apply();
                screen = "main"; tab = "calls"; render(); loadCallLog(true);
            }
        }, Core.CALL_RING_TIMEOUT_MS + 2000);
    }

    private void startRinging() {
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            ringtone = RingtoneManager.getRingtone(this, uri);
            if (ringtone != null) ringtone.play();
        } catch (Exception ignored) { }
        try {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null) vibrator.vibrate(new long[]{0, 600, 400, 600, 400, 600}, 0);
        } catch (Exception ignored) { }
    }

    private void stopRinging() {
        try { if (ringtone != null && ringtone.isPlaying()) ringtone.stop(); }
        catch (Exception ignored) { }
        ringtone = null;
        try { if (vibrator != null) vibrator.cancel(); } catch (Exception ignored) { }
    }

    private View incomingCallView() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#075E54"));
        root.setPadding(dp(24), dp(24), dp(24), dp(24));
        String name = incomingCall == null ? "" : Core.s(incomingCall, "callerName");
        boolean video = incomingCall != null && "video".equals(Core.s(incomingCall, "type"));
        root.addView(avatar(name, 110));
        TextView nameV = tv(name, 26, Color.WHITE, true);
        nameV.setGravity(Gravity.CENTER);
        nameV.setPadding(0, dp(18), 0, dp(6));
        root.addView(nameV);
        TextView typeV = tv((video ? "🎥 " : "📞 ")
                + t(video ? "incoming_video" : "incoming_voice"), 17,
                Color.parseColor("#CFE8E2"), false);
        typeV.setGravity(Gravity.CENTER);
        root.addView(typeV);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(48), 0, 0);
        Button reject = btn("✕  " + t("reject"), Color.parseColor("#D32F2F"), Color.WHITE);
        reject.setOnClickListener(v -> rejectIncomingCall());
        Button accept = btn("📞  " + t("accept"), col("accent2"), Color.WHITE);
        accept.setOnClickListener(v -> acceptIncomingCall());
        LinearLayout.LayoutParams rp = lp(0, dp(60)); rp.weight = 1;
        rp.setMargins(dp(8), 0, dp(8), 0);
        LinearLayout.LayoutParams ap = lp(0, dp(60)); ap.weight = 1;
        ap.setMargins(dp(8), 0, dp(8), 0);
        row.addView(reject, rp);
        row.addView(accept, ap);
        root.addView(row, lp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private void rejectIncomingCall() {
        stopRinging();
        Map<String, Object> call = incomingCall;
        incomingCall = null;
        prefs.edit().remove("incoming_call_id").apply();
        screen = "main"; tab = "calls"; render();
        if (call != null) {
            String callId = Core.s(call, "_id");
            exec.execute(() -> {
                try { api.setCallStatus(callId, Core.CALL_REJECTED, 0); }
                catch (Exception ignored) { }
                handler.post(() -> loadCallLog(true));
            });
        }
    }

    private void acceptIncomingCall() {
        Map<String, Object> call = incomingCall;
        if (call == null) return;
        boolean video = "video".equals(Core.s(call, "type"));
        String[] perms = video
                ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA}
                : new String[]{Manifest.permission.RECORD_AUDIO};
        withPermissions(perms, () -> {
            stopRinging();
            incomingCall = null;
            prefs.edit().remove("incoming_call_id").apply();
            beginCall(call, false, video);
        });
    }

    private void startCall(String otherUid, String otherName, boolean video) {
        if (api == null || !api.signedIn() || otherUid == null || otherUid.isEmpty()) return;
        if (activeCall != null) { toast(t("err_call_busy")); return; }
        String[] perms = video
                ? new String[]{Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA}
                : new String[]{Manifest.permission.RECORD_AUDIO};
        withPermissions(perms, () -> {
            toast(t("calling"));
            exec.execute(() -> {
                try {
                    Map<String, Object> call =
                            api.createCall(otherUid, otherName, myName(), video ? "video" : "voice");
                    handler.post(() -> beginCall(call, true, video));
                } catch (FirebaseApi.ApiException e) {
                    handler.post(() -> showError(e.key));
                }
            });
        });
    }

    /** Enter the call screen (caller or callee) and start WebRTC + signaling poll. */
    private void beginCall(Map<String, Object> call, boolean asCaller, boolean video) {
        activeCall = call;
        iAmCaller = asCaller;
        callVideo = video;
        callConnected = false;
        callMuted = false;
        callCameraOff = false;
        callSpeaker = video;
        answerApplied = false;
        calleeStarted = false;
        callEnding = false;
        seenIceIds.clear();
        callRingStartedAt = System.currentTimeMillis();
        callConnectedAt = 0;
        screen = "call";
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            am.setMode(AudioManager.MODE_IN_COMMUNICATION);
            am.setSpeakerphoneOn(callSpeaker);
        }
        render();
        startCallPolling();
        startCallTimer();
    }

    private View callView() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B141A"));
        callWebView = new WebView(this);
        callWebView.getSettings().setJavaScriptEnabled(true);
        callWebView.getSettings().setDomStorageEnabled(true);
        callWebView.getSettings().setMediaPlaybackRequiresUserGesture(false);
        callWebView.addJavascriptInterface(new CallBridge(), "AndroidBridge");
        callWebView.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(final PermissionRequest request) {
                handler.post(() -> {
                    // Grant only what the user already granted the app itself.
                    List<String> grant = new ArrayList<>();
                    for (String res : request.getResources()) {
                        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(res)
                                && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                                        == PackageManager.PERMISSION_GRANTED) {
                            grant.add(res);
                        }
                        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(res)
                                && checkSelfPermission(Manifest.permission.CAMERA)
                                        == PackageManager.PERMISSION_GRANTED) {
                            grant.add(res);
                        }
                    }
                    if (grant.isEmpty()) request.deny();
                    else request.grant(grant.toArray(new String[0]));
                });
            }
        });
        callWebView.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                if (activeCall == null) return;
                if (iAmCaller) {
                    view.evaluateJavascript("startCaller(" + callVideo + ")", null);
                } else {
                    maybeStartCallee();
                }
            }
        });
        root.addView(callWebView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Top overlay: name + status + timer
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setGravity(Gravity.CENTER);
        top.setPadding(dp(16), dp(28), dp(16), dp(8));
        String name = activeCall == null ? ""
                : Core.otherCallName(activeCall, api == null ? "" : api.uid());
        TextView nameV = tv(name, 24, Color.WHITE, true);
        nameV.setGravity(Gravity.CENTER);
        nameV.setShadowLayer(6, 0, 2, Color.BLACK);
        top.addView(nameV);
        callStatusView = tv(t(iAmCaller ? "calling" : "connecting"), 16,
                Color.parseColor("#CFE8E2"), false);
        callStatusView.setGravity(Gravity.CENTER);
        callStatusView.setShadowLayer(6, 0, 2, Color.BLACK);
        top.addView(callStatusView);
        callTimerView = tv("", 15, Color.WHITE, false);
        callTimerView.setGravity(Gravity.CENTER);
        callTimerView.setShadowLayer(6, 0, 2, Color.BLACK);
        top.addView(callTimerView);
        FrameLayout.LayoutParams topLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.gravity = Gravity.TOP;
        root.addView(top, topLp);
        // Bottom controls
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(dp(12), dp(12), dp(12), dp(28));
        muteBtn = btn("🎤", Color.parseColor("#1F2C34"), Color.WHITE);
        muteBtn.setContentDescription(t("mute"));
        muteBtn.setOnClickListener(v -> {
            callMuted = !callMuted;
            if (callWebView != null)
                callWebView.evaluateJavascript("toggleMute()", null);
            muteBtn.setText(callMuted ? "🔇" : "🎤");
            muteBtn.setContentDescription(t(callMuted ? "unmute" : "mute"));
        });
        controls.addView(muteBtn, lp(dp(62), dp(62)));
        if (callVideo) {
            cameraBtn = btn("🎥", Color.parseColor("#1F2C34"), Color.WHITE);
            cameraBtn.setContentDescription(t("camera_off"));
            cameraBtn.setOnClickListener(v -> {
                callCameraOff = !callCameraOff;
                if (callWebView != null)
                    callWebView.evaluateJavascript("toggleCamera()", null);
                cameraBtn.setText(callCameraOff ? "🚫" : "🎥");
                cameraBtn.setContentDescription(t(callCameraOff ? "camera_on" : "camera_off"));
            });
            LinearLayout.LayoutParams cp = lp(dp(62), dp(62));
            cp.setMargins(dp(12), 0, 0, 0);
            controls.addView(cameraBtn, cp);
        }
        speakerBtn = btn("🔊", callSpeaker ? col("accent") : Color.parseColor("#1F2C34"),
                Color.WHITE);
        speakerBtn.setContentDescription(t("speaker"));
        speakerBtn.setOnClickListener(v -> {
            callSpeaker = !callSpeaker;
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.setSpeakerphoneOn(callSpeaker);
            speakerBtn.setBackground(rounded(
                    callSpeaker ? col("accent") : Color.parseColor("#1F2C34"), 24));
        });
        LinearLayout.LayoutParams spp = lp(dp(62), dp(62));
        spp.setMargins(dp(12), 0, 0, 0);
        controls.addView(speakerBtn, spp);
        Button end = btn("📞", Color.parseColor("#D32F2F"), Color.WHITE);
        end.setContentDescription(t("end_call"));
        end.setOnClickListener(v -> endCall(Core.CALL_ENDED, true));
        LinearLayout.LayoutParams ep = lp(dp(72), dp(62));
        ep.setMargins(dp(16), 0, 0, 0);
        controls.addView(end, ep);
        FrameLayout.LayoutParams ctlLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ctlLp.gravity = Gravity.BOTTOM;
        root.addView(controls, ctlLp);
        // Load the WebRTC page (asset, https base = secure context for getUserMedia).
        try {
            String html;
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    getAssets().open("call.html"), StandardCharsets.UTF_8))) {
                StringBuilder b = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) b.append(line).append('\n');
                html = b.toString();
            }
            callWebView.loadDataWithBaseURL("https://localhost/", html,
                    "text/html", "UTF-8", null);
        } catch (Exception e) {
            toast(t("err_call_failed"));
        }
        return root;
    }

    private void maybeStartCallee() {
        if (activeCall == null || iAmCaller || calleeStarted || callWebView == null) return;
        String offer = Core.s(activeCall, "offer");
        if (offer.isEmpty()) return; // signaling poll retries when offer arrives
        calleeStarted = true;
        String b64 = Base64.encodeToString(offer.getBytes(StandardCharsets.UTF_8),
                Base64.NO_WRAP);
        callWebView.evaluateJavascript(
                "startCallee(" + callVideo + ",'" + b64 + "')", null);
    }

    /** JS -> Android bridge. Payloads are base64(JSON) to avoid escaping issues. */
    private class CallBridge {
        private String decode(String b64) {
            try {
                return new String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8);
            } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public void onOffer(String b64) {
            String offer = decode(b64);
            if (activeCall == null || !Core.isValidSdp(offer, "offer")) return;
            String callId = Core.s(activeCall, "_id");
            exec.execute(() -> {
                try { api.setCallOffer(callId, offer); } catch (Exception ignored) { }
            });
        }
        @JavascriptInterface public void onAnswer(String b64) {
            String answer = decode(b64);
            if (activeCall == null || !Core.isValidSdp(answer, "answer")) return;
            String callId = Core.s(activeCall, "_id");
            exec.execute(() -> {
                try { api.setCallAnswer(callId, answer); } catch (Exception ignored) { }
            });
        }
        @JavascriptInterface public void onIce(String b64) {
            String ice = decode(b64);
            if (activeCall == null || !Core.isValidIce(ice)) return;
            String callId = Core.s(activeCall, "_id");
            exec.execute(() -> {
                try { api.addIce(callId, ice); } catch (Exception ignored) { }
            });
        }
        @JavascriptInterface public void onState(String state) {
            handler.post(() -> {
                if (activeCall == null) return;
                if ("connected".equals(state) || "track".equals(state)
                        || "ice:connected".equals(state) || "ice:completed".equals(state)) {
                    if (!callConnected) {
                        callConnected = true;
                        callConnectedAt = System.currentTimeMillis();
                    }
                    if (callStatusView != null) callStatusView.setText(t("connected"));
                } else if ("disconnected".equals(state) || "ice:disconnected".equals(state)) {
                    if (callStatusView != null) callStatusView.setText(t("connecting"));
                }
            });
        }
        @JavascriptInterface public void onError(String message) {
            handler.post(() -> {
                if (activeCall == null || callEnding) return;
                toast(t("err_call_failed"));
                endCall(Core.CALL_ENDED, true);
            });
        }
    }

    private void startCallPolling() {
        stopCallPolling();
        callPoller = new Runnable() {
            @Override public void run() {
                pollCallSignaling();
                if (activeCall != null) handler.postDelayed(this, 2000);
            }
        };
        handler.postDelayed(callPoller, 1200);
    }

    private void stopCallPolling() {
        if (callPoller != null) handler.removeCallbacks(callPoller);
        if (callTimerTick != null) handler.removeCallbacks(callTimerTick);
    }

    private void pollCallSignaling() {
        if (activeCall == null || api == null) return;
        final String callId = Core.s(activeCall, "_id");
        // Ring timeout (caller side marks missed).
        if (iAmCaller && !callConnected
                && System.currentTimeMillis() - callRingStartedAt > Core.CALL_RING_TIMEOUT_MS
                && Core.CALL_RINGING.equals(Core.s(activeCall, "status"))) {
            toast(t("call_missed"));
            endCall(Core.CALL_MISSED, true);
            return;
        }
        exec.execute(() -> {
            try {
                Map<String, Object> call = api.getCall(callId);
                List<Map<String, Object>> ice = api.listIce(callId);
                handler.post(() -> {
                    if (activeCall == null || !callId.equals(Core.s(activeCall, "_id"))) return;
                    if (call != null) {
                        activeCall = call;
                        String status = Core.s(call, "status");
                        if (Core.CALL_REJECTED.equals(status)) {
                            toast(t("call_rejected"));
                            finishCallUi();
                            return;
                        }
                        if (Core.CALL_ENDED.equals(status) || Core.CALL_MISSED.equals(status)) {
                            if (!callEnding) toast(t("call_ended"));
                            finishCallUi();
                            return;
                        }
                        if (iAmCaller && !answerApplied) {
                            String answer = Core.s(call, "answer");
                            if (!answer.isEmpty() && Core.isValidSdp(answer, "answer")
                                    && callWebView != null) {
                                answerApplied = true;
                                String b64 = Base64.encodeToString(
                                        answer.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                                callWebView.evaluateJavascript("setAnswer('" + b64 + "')", null);
                                if (callStatusView != null)
                                    callStatusView.setText(t("connecting"));
                            }
                        }
                        if (!iAmCaller) maybeStartCallee();
                    }
                    if (callWebView != null) {
                        for (Map<String, Object> row : ice) {
                            String id = Core.s(row, "_id");
                            if (seenIceIds.contains(id)) continue;
                            seenIceIds.add(id);
                            if (api.uid().equals(Core.s(row, "from"))) continue;
                            String cand = Core.s(row, "candidate");
                            if (!Core.isValidIce(cand)) continue;
                            String b64 = Base64.encodeToString(
                                    cand.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                            callWebView.evaluateJavascript("addIce('" + b64 + "')", null);
                        }
                    }
                });
            } catch (Exception ignored) { }
        });
    }

    private void startCallTimer() {
        if (callTimerTick != null) handler.removeCallbacks(callTimerTick);
        callTimerTick = new Runnable() {
            @Override public void run() {
                if (activeCall == null) return;
                if (callConnected && callTimerView != null) {
                    long sec = (System.currentTimeMillis() - callConnectedAt) / 1000;
                    callTimerView.setText(Core.formatDuration(sec));
                }
                handler.postDelayed(this, 1000);
            }
        };
        handler.postDelayed(callTimerTick, 1000);
    }

    private long callDurationSec() {
        return callConnectedAt > 0
                ? Math.max(0, (System.currentTimeMillis() - callConnectedAt) / 1000) : 0;
    }

    /** End the call locally + in Firestore (status ended/missed), then leave call UI. */
    private void endCall(String status, boolean writeStatus) {
        if (activeCall == null) { finishCallUi(); return; }
        callEnding = true;
        String callId = Core.s(activeCall, "_id");
        long dur = callDurationSec();
        // If never connected and caller hangs up while ringing, it is a missed call
        // for the callee unless the caller already chose missed explicitly.
        final String finalStatus = (Core.CALL_ENDED.equals(status) && !callConnected
                && iAmCaller && Core.CALL_RINGING.equals(Core.s(activeCall, "status")))
                ? Core.CALL_MISSED : status;
        if (writeStatus) {
            exec.execute(() -> {
                try { api.setCallStatus(callId, finalStatus, dur); }
                catch (Exception ignored) { }
            });
        }
        finishCallUi();
    }

    private void finishCallUi() {
        stopCallPolling();
        stopRinging();
        if (callWebView != null) {
            try {
                callWebView.evaluateJavascript("hangupLocal()", null);
                callWebView.destroy();
            } catch (Exception ignored) { }
            callWebView = null;
        }
        AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        if (am != null) {
            am.setSpeakerphoneOn(false);
            am.setMode(AudioManager.MODE_NORMAL);
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        activeCall = null;
        incomingCall = null;
        callConnected = false;
        callEnding = false;
        screen = "main";
        tab = "calls";
        render();
        loadCallLog(true);
        loadChats(true);
    }

    private String formatTime(long millis) {
        if (millis <= 0) return "";
        Calendar now = Calendar.getInstance();
        Calendar then = Calendar.getInstance();
        then.setTimeInMillis(millis);
        boolean sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR);
        SimpleDateFormat f = new SimpleDateFormat(
                sameDay ? "HH:mm" : "dd/MM HH:mm", Locale.US);
        return f.format(new Date(millis));
    }
}
