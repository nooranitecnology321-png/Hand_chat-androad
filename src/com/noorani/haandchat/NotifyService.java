package com.noorani.haandchat;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;

import java.util.List;
import java.util.Map;

/**
 * Foreground polling service: new-message and incoming-call notifications
 * while the app is alive (open or backgrounded). This is NOT push: if the
 * user force-stops/kills the app, no notifications arrive — true push needs
 * FCM + a server (Blaze), which v2 on the free Spark plan does not have.
 * Polls Firestore REST with the config/session stored on this phone only.
 */
public class NotifyService extends Service {
    private static final String CH_ONGOING = "haand_ongoing";
    private static final String CH_MESSAGES = "haand_messages";
    private static final String CH_CALLS = "haand_calls";
    private volatile boolean running = false;
    private Thread worker;

    public static void start(Context ctx) {
        try {
            Intent i = new Intent(ctx, NotifyService.class);
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i);
            else ctx.startService(i);
        } catch (Exception ignored) {
            // Background start restrictions: activity will retry when foregrounded.
        }
    }

    public static void stop(Context ctx) {
        try { ctx.stopService(new Intent(ctx, NotifyService.class)); }
        catch (Exception ignored) { }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        createChannels();
        startForeground(1001, ongoingNotification());
        if (!running) {
            running = true;
            worker = new Thread(this::loop, "haand-notify");
            worker.setDaemon(true);
            worker.start();
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        running = false;
        if (worker != null) worker.interrupt();
        super.onDestroy();
    }

    private SharedPreferences prefs() {
        return getSharedPreferences("haandchat", MODE_PRIVATE);
    }

    private String lang() { return prefs().getString("lang", L.PS); }
    private String t(String key) { return L.t(lang(), key); }

    private void createChannels() {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(
                CH_ONGOING, "HAAND CHAT", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel(
                CH_MESSAGES, t("tab_chats"), NotificationManager.IMPORTANCE_HIGH));
        NotificationChannel calls = new NotificationChannel(
                CH_CALLS, t("tab_calls"), NotificationManager.IMPORTANCE_HIGH);
        calls.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), null);
        calls.enableVibration(true);
        nm.createNotificationChannel(calls);
    }

    private PendingIntent openAppIntent(String extraKey, String extraVal, int req) {
        Intent i = new Intent(this, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (extraKey != null) i.putExtra(extraKey, extraVal);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT
                | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(this, req, i, flags);
    }

    private Notification ongoingNotification() {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CH_ONGOING)
                : new Notification.Builder(this);
        return b.setSmallIcon(android.R.drawable.sym_call_outgoing)
                .setContentTitle("HAAND CHAT")
                .setContentText(t("notif_online"))
                .setContentIntent(openAppIntent(null, null, 1))
                .setOngoing(true)
                .build();
    }

    private void notifyUser(int id, String channel, String title, String text,
                            PendingIntent intent, boolean ring) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, channel)
                : new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.sym_call_incoming)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(intent)
                .setAutoCancel(true);
        if (ring) {
            Uri ringtone = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            b.setSound(ringtone);
            b.setVibrate(new long[]{0, 600, 400, 600, 400, 600});
            b.setCategory(Notification.CATEGORY_CALL);
            if (Build.VERSION.SDK_INT >= 21) b.setPriority(Notification.PRIORITY_HIGH);
        } else {
            b.setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);
            if (Build.VERSION.SDK_INT >= 21) b.setPriority(Notification.PRIORITY_HIGH);
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.notify(id, b.build());
    }

    private FirebaseApi apiFromPrefs() {
        SharedPreferences p = prefs();
        Core.Config cfg = Core.chooseConfig(p.getString("cfg_json", ""),
                DefaultConfig.JSON, p.getBoolean("cfg_explicit", false));
        if (cfg == null) return null;
        String sessionProject = p.getString("session_project", "");
        if (!sessionProject.isEmpty() && !sessionProject.equals(cfg.projectId))
            return null;
        FirebaseApi api = new FirebaseApi(cfg);
        api.setSession(p.getString("idToken", ""), p.getString("refreshToken", ""),
                p.getString("uid", ""), p.getString("email", ""));
        api.setTokenListener((idToken, refreshToken, uid, email) ->
                prefs().edit().putString("idToken", idToken)
                        .putString("refreshToken", refreshToken)
                        .putString("uid", uid).putString("email", email)
                        .putString("session_project", cfg.projectId).apply());
        return api.signedIn() ? api : null;
    }

    private void loop() {
        while (running) {
            try {
                pollOnce();
            } catch (Exception ignored) {
                // Offline / rules / session problems: stay quiet, retry next cycle.
            }
            try { Thread.sleep(10000); }
            catch (InterruptedException e) { return; }
        }
    }

    private void pollOnce() throws Exception {
        FirebaseApi api = apiFromPrefs();
        if (api == null) return;
        SharedPreferences p = prefs();
        String myUid = api.uid();

        // Incoming calls first (time-sensitive).
        for (Map<String, Object> call : api.listIncomingCalls()) {
            String callId = Core.s(call, "_id");
            String key = "notified_call_" + callId;
            if (p.getBoolean(key, false)) continue;
            // Activity is already ringing for this call: no duplicate.
            if (callId.equals(p.getString("incoming_call_id", ""))) continue;
            p.edit().putBoolean(key, true).apply();
            boolean video = "video".equals(Core.s(call, "type"));
            notifyUser(3000 + Math.abs(callId.hashCode() % 1000), CH_CALLS,
                    Core.s(call, "callerName").isEmpty()
                            ? t("incoming_voice") : Core.s(call, "callerName"),
                    t(video ? "incoming_video" : "incoming_voice"),
                    openAppIntent("incomingCallId", callId,
                            5000 + Math.abs(callId.hashCode() % 1000)),
                    true);
        }

        // New messages. First ever run only records current state (no old spam).
        boolean initialized = p.getBoolean("notify_init", false);
        List<Map<String, Object>> chats = api.listMyChats();
        SharedPreferences.Editor ed = p.edit();
        for (Map<String, Object> chat : chats) {
            String chatId = Core.s(chat, "_id");
            long lastAt = Core.chatTime(chat);
            String key = "notified_chat_" + chatId;
            long seen = p.getLong(key, 0);
            if (initialized && lastAt > seen
                    && !myUid.equals(Core.s(chat, "lastSenderId"))
                    && !chatId.equals(p.getString("foreground_chat_id", ""))
                    && !Core.s(chat, "lastMessage").isEmpty()) {
                String title = Core.chatTitle(chat, myUid, t("group"));
                notifyUser(2000 + Math.abs(chatId.hashCode() % 1000), CH_MESSAGES,
                        title, Core.s(chat, "lastMessage"),
                        openAppIntent("openChatId", chatId,
                                6000 + Math.abs(chatId.hashCode() % 1000)),
                        false);
            }
            if (lastAt > seen) ed.putLong(key, lastAt);
        }
        ed.putBoolean("notify_init", true).apply();
    }
}
