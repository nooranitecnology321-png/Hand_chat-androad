package com.noorani.haandchat;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java core logic (no Android imports) so it is JVM unit-testable:
 * firebaseConfig parsing, deterministic private-chat ids, input validation,
 * Firestore REST value encode/decode, and error classification.
 */
public final class Core {
    private Core() {}

    // ---------------- Firebase config ----------------
    public static final class Config {
        public String apiKey = "", projectId = "", authDomain = "",
                storageBucket = "", messagingSenderId = "", appId = "";
        public boolean isUsable() {
            return !apiKey.isEmpty() && isValidProjectId(projectId);
        }
        public Map<String, Object> toMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("apiKey", apiKey); m.put("projectId", projectId);
            m.put("authDomain", authDomain); m.put("storageBucket", storageBucket);
            m.put("messagingSenderId", messagingSenderId); m.put("appId", appId);
            return m;
        }
        public static Config fromMap(Map<String, Object> m) {
            Config c = new Config();
            if (m == null) return c;
            c.apiKey = Json.str(m, "apiKey"); c.projectId = Json.str(m, "projectId");
            c.authDomain = Json.str(m, "authDomain"); c.storageBucket = Json.str(m, "storageBucket");
            c.messagingSenderId = Json.str(m, "messagingSenderId"); c.appId = Json.str(m, "appId");
            return c;
        }
    }

    private static String extract(String text, String key) {
        // Matches: apiKey: "x"  |  "apiKey": "x"  |  apiKey: 'x'
        Pattern p = Pattern.compile("[\"']?" + Pattern.quote(key) + "[\"']?\\s*:\\s*[\"']([^\"']+)[\"']");
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1).trim() : "";
    }

    /** Parse a pasted firebaseConfig (JS object literal or JSON). Returns null if unusable. */
    public static Config parseConfig(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        Config c = new Config();
        c.apiKey = extract(t, "apiKey");
        c.projectId = extract(t, "projectId");
        c.authDomain = extract(t, "authDomain");
        c.storageBucket = extract(t, "storageBucket");
        c.messagingSenderId = extract(t, "messagingSenderId");
        c.appId = extract(t, "appId");
        return c.isUsable() ? c : null;
    }

    /**
     * Pick the active config: a usable saved config (user's own choice from
     * an earlier version / advanced settings) always wins; otherwise fall
     * back to the embedded default connection; otherwise null (setup screen).
     * Either argument may be null/empty/invalid.
     */
    public static Config chooseConfig(String savedJson, String defaultJson) {
        Config saved = parseConfig(savedJson);
        if (saved != null) return saved;
        return parseConfig(defaultJson);
    }

    public static boolean isValidProjectId(String id) {
        return id != null && id.matches("[a-z][a-z0-9-]{4,29}[a-z0-9]");
    }

    // ---------------- input validation / normalization ----------------
    /** Convert Pashto/Arabic-Indic digits to Latin digits (users type them in emails/UIDs). */
    public static String normalizeDigits(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '٠' && c <= '٩') b.append((char) ('0' + (c - '٠')));       // Arabic-Indic
            else if (c >= '۰' && c <= '۹') b.append((char) ('0' + (c - '۰'))); // Extended (Pashto/Dari)
            else b.append(c);
        }
        return b.toString();
    }

    public static String normalizeEmail(String s) {
        return normalizeDigits(s == null ? "" : s).trim().toLowerCase();
    }

    public static boolean isValidEmail(String s) {
        if (s == null) return false;
        String e = normalizeEmail(s);
        return e.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}");
    }

    public static boolean isValidPassword(String s) {
        return s != null && s.length() >= 6;
    }

    /** Split group-member input on commas, semicolons, newlines or spaces; dedupe, keep order. */
    public static List<String> parseMembers(String input) {
        List<String> out = new ArrayList<>();
        if (input == null) return out;
        for (String part : normalizeDigits(input).split("[,;\\s]+")) {
            String v = part.trim();
            if (v.isEmpty()) continue;
            String norm = v.contains("@") ? normalizeEmail(v) : v;
            if (!out.contains(norm)) out.add(norm);
        }
        return out;
    }

    // ---------------- chat ids ----------------
    /** Deterministic private chat document id, same from both sides. */
    public static String privateChatId(String uidA, String uidB) {
        String a = uidA == null ? "" : uidA.trim();
        String b = uidB == null ? "" : uidB.trim();
        if (a.compareTo(b) > 0) { String tmp = a; a = b; b = tmp; }
        return "dm_" + a + "_" + b;
    }

    public static String urlEncode(String s) {
        try { return URLEncoder.encode(s == null ? "" : s, "UTF-8").replace("+", "%20"); }
        catch (UnsupportedEncodingException e) { return s == null ? "" : s; }
    }

    /** Last path segment of a Firestore document resource name. */
    public static String docIdFromName(String name) {
        if (name == null) return "";
        int i = name.lastIndexOf('/');
        return i >= 0 ? name.substring(i + 1) : name;
    }

    // ---------------- Firestore REST value codec ----------------
    /** Plain Java value -> Firestore REST typed value. Supports String, Long/Integer,
     *  Boolean, Double, List (of scalars), Map<String,Object>, null. */
    @SuppressWarnings("unchecked")
    public static Object encodeValue(Object v) {
        if (v == null) return Json.obj("nullValue", null);
        if (v instanceof String) return Json.obj("stringValue", v);
        if (v instanceof Boolean) return Json.obj("booleanValue", v);
        if (v instanceof Long || v instanceof Integer)
            return Json.obj("integerValue", String.valueOf(((Number) v).longValue()));
        if (v instanceof Number) return Json.obj("doubleValue", ((Number) v).doubleValue());
        if (v instanceof List) {
            List<Object> vals = new ArrayList<>();
            for (Object o : (List<Object>) v) vals.add(encodeValue(o));
            return Json.obj("arrayValue", Json.obj("values", vals));
        }
        if (v instanceof Map) {
            return Json.obj("mapValue", Json.obj("fields", encodeFields((Map<String, Object>) v)));
        }
        return Json.obj("stringValue", String.valueOf(v));
    }

    public static Map<String, Object> encodeFields(Map<String, Object> plain) {
        Map<String, Object> fields = new LinkedHashMap<>();
        if (plain != null) {
            for (Map.Entry<String, Object> e : plain.entrySet()) {
                fields.put(e.getKey(), encodeValue(e.getValue()));
            }
        }
        return fields;
    }

    /** Firestore document body: {"fields": {...}} */
    public static Map<String, Object> encodeDocument(Map<String, Object> plain) {
        return Json.obj("fields", encodeFields(plain));
    }

    public static Object decodeValue(Object typed) {
        Map<String, Object> m = Json.asMap(typed);
        if (m.containsKey("stringValue")) return Json.str(m, "stringValue");
        if (m.containsKey("booleanValue")) return Json.bool(m, "booleanValue");
        if (m.containsKey("integerValue")) {
            try { return Long.parseLong(Json.str(m, "integerValue")); }
            catch (NumberFormatException e) { return 0L; }
        }
        if (m.containsKey("doubleValue")) {
            Object d = m.get("doubleValue");
            return d instanceof Number ? ((Number) d).doubleValue() : 0.0;
        }
        if (m.containsKey("timestampValue")) return Json.str(m, "timestampValue");
        if (m.containsKey("nullValue")) return null;
        if (m.containsKey("arrayValue")) {
            List<Object> out = new ArrayList<>();
            for (Object o : Json.asList(Json.asMap(m.get("arrayValue")).get("values"))) {
                out.add(decodeValue(o));
            }
            return out;
        }
        if (m.containsKey("mapValue")) {
            return decodeFields(Json.asMap(Json.asMap(m.get("mapValue")).get("fields")));
        }
        return null;
    }

    public static Map<String, Object> decodeFields(Map<String, Object> fields) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (fields != null) {
            for (Map.Entry<String, Object> e : fields.entrySet()) {
                out.put(e.getKey(), decodeValue(e.getValue()));
            }
        }
        return out;
    }

    /** One Firestore document JSON object -> plain map with "_id" added. */
    public static Map<String, Object> decodeDocument(Map<String, Object> doc) {
        Map<String, Object> out = decodeFields(Json.asMap(doc.get("fields")));
        out.put("_id", docIdFromName(Json.str(doc, "name")));
        return out;
    }

    /** List-documents response {"documents":[...]} -> plain maps. */
    public static List<Map<String, Object>> decodeDocumentList(Map<String, Object> resp) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : Json.asList(resp == null ? null : resp.get("documents"))) {
            out.add(decodeDocument(Json.asMap(o)));
        }
        return out;
    }

    /** runQuery response [{"document":{...}}, ...] -> plain maps (skips readTime-only rows). */
    public static List<Map<String, Object>> decodeRunQuery(Object resp) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : Json.asList(resp)) {
            Map<String, Object> row = Json.asMap(o);
            if (row.containsKey("document")) out.add(decodeDocument(Json.asMap(row.get("document"))));
        }
        return out;
    }

    // ---------------- typed plain-map accessors ----------------
    public static String s(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        return v == null ? "" : String.valueOf(v);
    }
    public static long l(Map<String, Object> m, String k) {
        Object v = m == null ? null : m.get(k);
        if (v instanceof Number) return ((Number) v).longValue();
        try { return Long.parseLong(String.valueOf(v)); } catch (Exception e) { return 0L; }
    }
    @SuppressWarnings("unchecked")
    public static List<String> strList(Map<String, Object> m, String k) {
        List<String> out = new ArrayList<>();
        Object v = m == null ? null : m.get(k);
        if (v instanceof List) {
            for (Object o : (List<Object>) v) if (o != null) out.add(String.valueOf(o));
        }
        return out;
    }

    /** Sort chats newest-first by lastAt (fallback updatedAt/createdAt). */
    public static void sortChats(List<Map<String, Object>> chats) {
        Collections.sort(chats, (a, b) -> Long.compare(chatTime(b), chatTime(a)));
    }
    public static long chatTime(Map<String, Object> c) {
        long t = l(c, "lastAt");
        if (t == 0) t = l(c, "updatedAt");
        if (t == 0) t = l(c, "createdAt");
        return t;
    }
    /** Sort messages/statuses oldest-first by createdAt. */
    public static void sortByCreatedAsc(List<Map<String, Object>> items) {
        Collections.sort(items, (a, b) -> Long.compare(l(a, "createdAt"), l(b, "createdAt")));
    }
    public static void sortByCreatedDesc(List<Map<String, Object>> items) {
        Collections.sort(items, (a, b) -> Long.compare(l(b, "createdAt"), l(a, "createdAt")));
    }

    /** Chat display title: group title, else other member's stored title fallback. */
    public static String chatTitle(Map<String, Object> chat, String myUid, String fallback) {
        String type = s(chat, "type");
        String title = s(chat, "title");
        if ("group".equals(type)) return title.isEmpty() ? fallback : title;
        // private: title stored as "nameA|nameB" is fragile; memberTitles map uid->name instead
        Object mt = chat.get("memberTitles");
        if (mt instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) mt).entrySet()) {
                if (!String.valueOf(e.getKey()).equals(myUid)) {
                    String n = String.valueOf(e.getValue());
                    if (!n.isEmpty() && !"null".equals(n)) return n;
                }
            }
        }
        return title.isEmpty() ? fallback : title;
    }


    // ---------------- v2: media messages ----------------
    /** Firestore document limit is 1 MiB; keep base64 payload safely below it. */
    public static final int MAX_MEDIA_B64 = 700000;
    public static final int MAX_MEDIA_RAW = 500000;
    public static final int MAX_VOICE_SEC = 60;

    public static boolean isMediaType(String type) {
        return "image".equals(type) || "voice".equals(type) || "file".equals(type);
    }
    public static boolean isValidMessageType(String type) {
        return "text".equals(type) || "call_request".equals(type) || isMediaType(type);
    }
    /** Validate a message before sending; returns "" if ok, else an L error key. */
    public static String validateMessage(String type, String text, String dataB64, long durationSec) {
        if (!isValidMessageType(type)) return "err_generic";
        if ("text".equals(type) || "call_request".equals(type)) {
            if (text == null || text.trim().isEmpty()) return "err_message_empty";
            if (text.length() > 4000) return "err_too_big";
            return "";
        }
        if (dataB64 == null || dataB64.isEmpty()) return "err_generic";
        if (dataB64.length() > MAX_MEDIA_B64) return "err_too_big";
        if (text != null && text.length() > 500) return "err_too_big";
        if ("voice".equals(type) && (durationSec <= 0 || durationSec > MAX_VOICE_SEC + 5))
            return "err_too_big";
        return "";
    }
    /** Approximate raw byte count of a base64 string. */
    public static long base64RawBytes(String b64) {
        if (b64 == null || b64.isEmpty()) return 0;
        long n = b64.length() * 3L / 4L;
        if (b64.endsWith("==")) n -= 2; else if (b64.endsWith("=")) n -= 1;
        return Math.max(0, n);
    }
    /** Chat-list preview key for a message type ("" means show the text itself). */
    public static String previewKey(String type) {
        if ("image".equals(type)) return "preview_photo";
        if ("voice".equals(type)) return "preview_voice";
        if ("file".equals(type)) return "preview_file";
        if ("call_request".equals(type)) return "preview_call_request";
        return "";
    }

    // ---------------- v2: presence / typing / read ----------------
    public static final long ONLINE_WINDOW_MS = 60000L;
    public static final long TYPING_WINDOW_MS = 5000L;

    public static boolean isOnline(Map<String, Object> profile, long now) {
        if (profile == null) return false;
        Object on = profile.get("online");
        boolean flag = Boolean.TRUE.equals(on);
        long seen = l(profile, "lastSeen");
        return flag && seen > 0 && now - seen < ONLINE_WINDOW_MS;
    }
    /** Value of a nested map field such as chat.typing[uid] / chat.readAt[uid]. */
    public static long nestedLong(Map<String, Object> doc, String parent, String key) {
        if (doc == null) return 0;
        Object v = doc.get(parent);
        if (v instanceof Map) {
            Object inner = ((Map<?, ?>) v).get(key);
            if (inner instanceof Number) return ((Number) inner).longValue();
            try { return Long.parseLong(String.valueOf(inner)); } catch (Exception e) { return 0; }
        }
        return 0;
    }
    public static boolean isTyping(Map<String, Object> chat, String uid, long now) {
        long at = nestedLong(chat, "typing", uid);
        return at > 0 && now - at < TYPING_WINDOW_MS;
    }
    /** Unread = incoming messages newer than my readAt for the chat. */
    public static int unreadCount(List<Map<String, Object>> messages, String myUid, long readAt) {
        int n = 0;
        if (messages == null) return 0;
        for (Map<String, Object> m : messages) {
            if (!myUid.equals(s(m, "senderId")) && l(m, "createdAt") > readAt) n++;
        }
        return n;
    }
    /** Tick state for my message: 1 = sent, 2 = read by at least one other member. */
    public static int tickState(Map<String, Object> msg, String myUid) {
        for (String uid : strList(msg, "readBy")) {
            if (!uid.equals(myUid)) return 2;
        }
        return 1;
    }
    public static boolean needsReadMark(Map<String, Object> msg, String myUid) {
        return msg != null && !myUid.equals(s(msg, "senderId"))
                && !strList(msg, "readBy").contains(myUid);
    }
    /** readBy list with my uid added (dedupe, keep order) — the only message update v2 makes. */
    public static List<String> readByWith(Map<String, Object> msg, String myUid) {
        List<String> out = strList(msg, "readBy");
        if (!out.contains(myUid)) out.add(myUid);
        return out;
    }

    // ---------------- v2: calls ----------------
    public static final String CALL_RINGING = "ringing";
    public static final String CALL_ACCEPTED = "accepted";
    public static final String CALL_REJECTED = "rejected";
    public static final String CALL_ENDED = "ended";
    public static final String CALL_MISSED = "missed";
    public static final long CALL_RING_TIMEOUT_MS = 45000L;

    public static boolean isCallType(String type) {
        return "voice".equals(type) || "video".equals(type);
    }
    public static boolean isCallActive(String status) {
        return CALL_RINGING.equals(status) || CALL_ACCEPTED.equals(status);
    }
    /** Legal call status transitions; terminal states never move again. */
    public static boolean callTransitionOk(String from, String to) {
        if (from == null || to == null) return false;
        if (CALL_RINGING.equals(from))
            return CALL_ACCEPTED.equals(to) || CALL_REJECTED.equals(to)
                    || CALL_ENDED.equals(to) || CALL_MISSED.equals(to);
        if (CALL_ACCEPTED.equals(from)) return CALL_ENDED.equals(to);
        return false;
    }
    public static boolean callTimedOut(Map<String, Object> call, long now) {
        return call != null && CALL_RINGING.equals(s(call, "status"))
                && l(call, "createdAt") > 0
                && now - l(call, "createdAt") > CALL_RING_TIMEOUT_MS;
    }
    /** Call-log direction key relative to me: outgoing / incoming / missed. */
    public static String callDirectionKey(Map<String, Object> call, String myUid) {
        boolean iCalled = myUid.equals(s(call, "callerId"));
        if (!iCalled && (CALL_MISSED.equals(s(call, "status"))
                || CALL_REJECTED.equals(s(call, "status")))) return "call_missed";
        return iCalled ? "call_outgoing" : "call_incoming";
    }
    public static String otherCallParty(Map<String, Object> call, String myUid) {
        return myUid.equals(s(call, "callerId")) ? s(call, "calleeId") : s(call, "callerId");
    }
    public static String otherCallName(Map<String, Object> call, String myUid) {
        String n = myUid.equals(s(call, "callerId"))
                ? s(call, "calleeName") : s(call, "callerName");
        return n.isEmpty() ? otherCallParty(call, myUid) : n;
    }
    /** Merge outgoing+incoming call lists, dedupe by _id, newest first. */
    public static List<Map<String, Object>> mergeCalls(List<Map<String, Object>> a,
                                                       List<Map<String, Object>> b) {
        List<Map<String, Object>> out = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (List<Map<String, Object>> list : Arrays.asList(a, b)) {
            if (list == null) continue;
            for (Map<String, Object> c : list) {
                String id = s(c, "_id");
                if (!id.isEmpty() && seen.contains(id)) continue;
                seen.add(id);
                out.add(c);
            }
        }
        sortByCreatedDesc(out);
        return out;
    }
    public static String formatDuration(long sec) {
        if (sec < 0) sec = 0;
        long m = sec / 60, r = sec % 60;
        return m + ":" + (r < 10 ? "0" : "") + r;
    }

    // ---------------- v2: WebRTC signaling payloads ----------------
    /** SDP offer/answer JSON string from JS: {"type":"offer"|"answer","sdp":"..."}. */
    public static boolean isValidSdp(String json, String wantType) {
        if (json == null || json.isEmpty() || json.length() > 60000) return false;
        try {
            Map<String, Object> m = Json.asMap(Json.parse(json));
            return wantType.equals(Json.str(m, "type"))
                    && Json.str(m, "sdp").length() > 20;
        } catch (Exception e) { return false; }
    }
    /** ICE candidate JSON string from JS (RTCIceCandidate.toJSON()). */
    public static boolean isValidIce(String json) {
        if (json == null || json.isEmpty() || json.length() > 4000) return false;
        try {
            Map<String, Object> m = Json.asMap(Json.parse(json));
            return Json.str(m, "candidate").startsWith("candidate:");
        } catch (Exception e) { return false; }
    }
    /** Rules-mirror check used by tests: only readBy may change on a message. */
    public static boolean messageUpdateOnlyReadBy(Map<String, Object> before,
                                                  Map<String, Object> after, String myUid) {
        if (before == null || after == null) return false;
        String[] immutable = {"senderId", "senderName", "text", "type", "data",
                "mime", "size", "durationSec", "createdAt"};
        for (String k : immutable) {
            Object a = before.get(k), b = after.get(k);
            if (a == null ? b != null : !String.valueOf(a).equals(String.valueOf(b))) return false;
        }
        List<String> oldRead = strList(before, "readBy");
        List<String> newRead = strList(after, "readBy");
        return newRead.containsAll(oldRead) && newRead.contains(myUid);
    }

    // ---------------- error classification ----------------
    /**
     * Map an HTTP status + response body to a localization key (see L).
     * Covers Firebase Auth REST and Firestore REST error shapes.
     */
    public static String errorKey(int httpStatus, String body) {
        String b = body == null ? "" : body;
        if (b.contains("PERMISSION_DENIED") || b.contains("Missing or insufficient permissions"))
            return "err_rules";
        if (b.contains("EMAIL_EXISTS")) return "err_email_exists";
        if (b.contains("INVALID_LOGIN_CREDENTIALS") || b.contains("EMAIL_NOT_FOUND")
                || b.contains("INVALID_PASSWORD")) return "err_bad_login";
        if (b.contains("WEAK_PASSWORD")) return "err_weak_password";
        if (b.contains("INVALID_EMAIL")) return "err_bad_email";
        if (b.contains("OPERATION_NOT_ALLOWED") || b.contains("CONFIGURATION_NOT_FOUND"))
            return "err_auth_disabled";
        if (b.contains("API_KEY_INVALID") || b.contains("API key not valid")
                || b.contains("INVALID_API_KEY")) return "err_bad_config";
        if (b.contains("TOO_MANY_ATTEMPTS_TRY_LATER")) return "err_too_many";
        if (b.contains("USER_DISABLED")) return "err_user_disabled";
        if (b.contains("TOKEN_EXPIRED") || b.contains("INVALID_REFRESH_TOKEN")
                || b.contains("USER_NOT_FOUND")) return "err_session";
        if (httpStatus == 404) return "err_not_found";
        if (httpStatus == 401 || httpStatus == 403) return "err_rules";
        if (httpStatus >= 500) return "err_server";
        if (httpStatus == 0) return "err_offline";
        return "err_generic";
    }

    public static final List<String> CONFIG_KEYS = Arrays.asList(
            "apiKey", "projectId", "authDomain", "storageBucket", "messagingSenderId", "appId");
}
