package com.noorani.haandchat;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Firebase Auth + Cloud Firestore over plain REST (no SDK, no google-services.json).
 * All methods are synchronous: call them from a background thread.
 * Passwords are used only for the auth request and never stored or logged.
 *
 * Firestore schema:
 *   users/{uid}                 {uid,email,emailLower,phone,name,about,createdAt,updatedAt}
 *                               phone accounts use a synthetic email identity
 *                               (Core.phoneAuthEmail); no SMS is ever sent
 *   chats/{chatId}              {type,title,members[],memberTitles{uid:name},createdBy,
 *                                createdAt,updatedAt,lastMessage,lastSenderId,lastAt}
 *   chats/{chatId}/messages/{id}{senderId,senderName,text,type,createdAt,readBy[],
 *                                data(base64,media),mime,size,durationSec}
 *   statuses/{id}               {uid,name,text,createdAt}
 *   calls/{callId}              {callerId,callerName,calleeId,calleeName,type,status,
 *                                offer,answer,createdAt,updatedAt,endedAt,durationSec}
 *   calls/{callId}/ice/{id}     {from,candidate,createdAt}
 * Timestamps are epoch millis (integerValue). See firestore.rules.
 */
public final class FirebaseApi {
    public static final class ApiException extends Exception {
        public final String key; public final int status; public final String code;
        public ApiException(String key, int status) { this(key, status, ""); }
        public ApiException(String key, int status, String code) {
            super(key); this.key = key; this.status = status;
            this.code = code == null ? "" : code;
        }
    }

    public interface TokenListener {
        void onTokens(String idToken, String refreshToken, String uid, String email);
    }

    private final Core.Config cfg;
    private String idToken = "", refreshToken = "", uid = "", email = "";
    private TokenListener tokenListener;

    public FirebaseApi(Core.Config cfg) { this.cfg = cfg; }
    public void setTokenListener(TokenListener l) { this.tokenListener = l; }
    public void setSession(String idToken, String refreshToken, String uid, String email) {
        this.idToken = idToken == null ? "" : idToken;
        this.refreshToken = refreshToken == null ? "" : refreshToken;
        this.uid = uid == null ? "" : uid;
        this.email = email == null ? "" : email;
    }
    public String uid() { return uid; }
    public String email() { return email; }
    public boolean signedIn() { return !uid.isEmpty() && !idToken.isEmpty(); }

    private void notifyTokens() {
        if (tokenListener != null) tokenListener.onTokens(idToken, refreshToken, uid, email);
    }

    // ---------------- low level HTTP ----------------
    private static final class Resp { int status; String body = ""; }

    private Resp http(String method, String url, String jsonBody, boolean auth,
                      String formBody) throws ApiException {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setRequestMethod(method);
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent", "HAAND-CHAT-Android/2.2");
            if (auth && !idToken.isEmpty())
                c.setRequestProperty("Authorization", "Bearer " + idToken);
            String payload = formBody != null ? formBody : jsonBody;
            if (payload != null) {
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type",
                        formBody != null ? "application/x-www-form-urlencoded"
                                         : "application/json; charset=utf-8");
                byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = c.getOutputStream()) { os.write(bytes); }
            }
            Resp r = new Resp();
            r.status = c.getResponseCode();
            InputStream in = r.status >= 200 && r.status < 300
                    ? c.getInputStream() : c.getErrorStream();
            if (in != null) {
                StringBuilder b = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) b.append(line);
                }
                r.body = b.toString();
            }
            return r;
        } catch (java.net.UnknownHostException | java.net.ConnectException
                | java.net.SocketTimeoutException e) {
            throw new ApiException("err_offline", 0, "NETWORK");
        } catch (Exception e) {
            // SSL / malformed URL / other transport failure: not "no internet".
            throw new ApiException("err_server", 0, "TRANSPORT");
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private Map<String, Object> parseOk(Resp r) throws ApiException {
        if (r.status < 200 || r.status >= 300)
            throw new ApiException(Core.errorKey(r.status, r.body), r.status,
                    Core.errorCode(r.body));
        try {
            Object v = r.body.trim().isEmpty() ? new LinkedHashMap<>() : Json.parse(r.body);
            return Json.asMap(v);
        } catch (Json.ParseException e) {
            throw new ApiException("err_generic", r.status);
        }
    }

    // ---------------- Auth REST ----------------
    private Map<String, Object> authCall(String endpoint, String emailIn, String password)
            throws ApiException {
        String url = "https://identitytoolkit.googleapis.com/v1/accounts:" + endpoint
                + "?key=" + Core.urlEncode(cfg.apiKey);
        Map<String, Object> body = Json.obj(
                "email", Core.normalizeEmail(emailIn),
                "password", password,
                "returnSecureToken", Boolean.TRUE);
        Resp r = http("POST", url, Json.write(body), false, null);
        Map<String, Object> m = parseOk(r);
        idToken = Json.str(m, "idToken");
        refreshToken = Json.str(m, "refreshToken");
        uid = Json.str(m, "localId");
        email = Core.normalizeEmail(Json.str(m, "email"));
        if (uid.isEmpty() || idToken.isEmpty()) throw new ApiException("err_generic", r.status);
        notifyTokens();
        return m;
    }

    public void signUp(String emailIn, String password) throws ApiException {
        authCall("signUp", emailIn, password);
    }
    public void signIn(String emailIn, String password) throws ApiException {
        authCall("signInWithPassword", emailIn, password);
    }

    public void refresh() throws ApiException {
        if (refreshToken.isEmpty()) throw new ApiException("err_session", 401);
        String url = "https://securetoken.googleapis.com/v1/token?key="
                + Core.urlEncode(cfg.apiKey);
        String form = "grant_type=refresh_token&refresh_token=" + Core.urlEncode(refreshToken);
        Resp r = http("POST", url, null, false, form);
        Map<String, Object> m = parseOk(r);
        String newId = Json.strAny(m, "id_token", "idToken");
        String newRefresh = Json.strAny(m, "refresh_token", "refreshToken");
        String newUid = Json.strAny(m, "user_id", "localId");
        if (!newId.isEmpty()) idToken = newId;
        if (!newRefresh.isEmpty()) refreshToken = newRefresh;
        if (!newUid.isEmpty()) uid = newUid;
        notifyTokens();
    }

    // ---------------- Firestore REST ----------------
    private String docsBase() {
        return "https://firestore.googleapis.com/v1/projects/"
                + Core.urlEncode(cfg.projectId) + "/databases/(default)/documents";
    }

    /** Firestore request with one automatic token-refresh retry on 401. */
    private Resp fs(String method, String pathAndQuery, String jsonBody) throws ApiException {
        Resp r = http(method, docsBase() + pathAndQuery, jsonBody, true, null);
        if (r.status == 401 && !refreshToken.isEmpty()) {
            refresh();
            r = http(method, docsBase() + pathAndQuery, jsonBody, true, null);
        }
        return r;
    }

    /** GET a document; returns null on 404. */
    public Map<String, Object> getDoc(String path) throws ApiException {
        Resp r = fs("GET", "/" + path, null);
        if (r.status == 404) return null;
        return Core.decodeDocument(parseOk(r));
    }

    /** Create a document in a collection (documentId may be null for auto-id). */
    public Map<String, Object> createDoc(String collection, String documentId,
                                         Map<String, Object> plain) throws ApiException {
        String q = documentId == null ? "" : "?documentId=" + Core.urlEncode(documentId);
        Resp r = fs("POST", "/" + collection + q, Json.write(Core.encodeDocument(plain)));
        return Core.decodeDocument(parseOk(r));
    }

    /** PATCH (creates if missing) only the masked fields. */
    public Map<String, Object> patchDoc(String path, Map<String, Object> plain) throws ApiException {
        StringBuilder q = new StringBuilder("?");
        boolean first = true;
        for (String k : plain.keySet()) {
            if (!first) q.append('&');
            first = false;
            q.append("updateMask.fieldPaths=").append(Core.urlEncode(k));
        }
        Resp r = fs("PATCH", "/" + path + q, Json.write(Core.encodeDocument(plain)));
        return Core.decodeDocument(parseOk(r));
    }

    public void deleteDoc(String path) throws ApiException {
        Resp r = fs("DELETE", "/" + path, null);
        if (r.status < 200 || r.status >= 300)
            throw new ApiException(Core.errorKey(r.status, r.body), r.status,
                    Core.errorCode(r.body));
    }

    /** List a collection, newest first by a single field (no composite index needed). */
    public List<Map<String, Object>> listCollection(String path, String orderField, int pageSize)
            throws ApiException {
        String q = "?pageSize=" + pageSize + "&orderBy="
                + Core.urlEncode(orderField + " desc");
        Resp r = fs("GET", "/" + path + q, null);
        return Core.decodeDocumentList(parseOk(r));
    }

    /** Structured query with one field filter. parentPath null = database root. */
    public List<Map<String, Object>> runQuery(String parentPath, String collectionId,
                                              String field, String op, Object value, int limit)
            throws ApiException {
        Map<String, Object> filter = Json.obj("fieldFilter", Json.obj(
                "field", Json.obj("fieldPath", field),
                "op", op,
                "value", Core.encodeValue(value)));
        Map<String, Object> query = Json.obj(
                "from", Arrays.asList(Json.obj("collectionId", collectionId)),
                "where", filter,
                "limit", limit);
        String path = (parentPath == null ? "" : "/" + parentPath) + ":runQuery";
        Resp r = fs("POST", path, Json.write(Json.obj("structuredQuery", query)));
        if (r.status < 200 || r.status >= 300)
            throw new ApiException(Core.errorKey(r.status, r.body), r.status,
                    Core.errorCode(r.body));
        try {
            return Core.decodeRunQuery(Json.parse(r.body));
        } catch (Json.ParseException e) {
            throw new ApiException("err_generic", r.status);
        }
    }

    // ---------------- high level ----------------
    public void upsertProfile(String name, String about) throws ApiException {
        upsertProfile(name, about, null);
    }

    /**
     * Create/refresh my profile. phoneOrNull: a normalized +93… number to
     * store (findable by friends), "" to clear it, or null to leave any
     * stored number untouched. Name is capped to the rules limit (80) so
     * a long name can never make the profile write fail after sign-up.
     */
    public void upsertProfile(String name, String about, String phoneOrNull)
            throws ApiException {
        long now = System.currentTimeMillis();
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("uid", uid);
        p.put("email", email);
        p.put("emailLower", Core.normalizeEmail(email));
        if (phoneOrNull != null) p.put("phone", Core.normalizePhone(phoneOrNull));
        p.put("name", Core.cleanName(name));
        p.put("about", about == null ? "" : about.trim());
        p.put("updatedAt", now);
        p.put("online", Boolean.TRUE);
        p.put("lastSeen", now);
        // createdAt only set on first write is not distinguishable via PATCH;
        // keep an existing one by reading first when possible.
        Map<String, Object> existing = null;
        try { existing = getDoc("users/" + uid); } catch (ApiException ignored) { }
        p.put("createdAt", existing != null && Core.l(existing, "createdAt") > 0
                ? Core.l(existing, "createdAt") : now);
        patchDoc("users/" + uid, p);
    }

    public Map<String, Object> myProfile() throws ApiException {
        return getDoc("users/" + uid);
    }

    /** Find a user by email, mobile number or UID; null if not found. */
    public Map<String, Object> findUser(String identifier) throws ApiException {
        String id = Core.normalizeDigits(identifier == null ? "" : identifier).trim();
        String kind = Core.identifierKind(id);
        if ("email".equals(kind)) {
            List<Map<String, Object>> rows = runQuery(null, "users", "emailLower",
                    "EQUAL", Core.normalizeEmail(id), 1);
            return rows.isEmpty() ? null : rows.get(0);
        }
        if ("phone".equals(kind)) {
            List<Map<String, Object>> rows = runQuery(null, "users", "phone",
                    "EQUAL", Core.normalizePhone(id), 1);
            return rows.isEmpty() ? null : rows.get(0);
        }
        return getDoc("users/" + Core.urlEncode(id));
    }

    public List<Map<String, Object>> listMyChats() throws ApiException {
        List<Map<String, Object>> chats =
                runQuery(null, "chats", "members", "ARRAY_CONTAINS", uid, 200);
        Core.sortChats(chats);
        return chats;
    }

    private Map<String, Object> memberTitles(List<Map<String, Object>> profiles) {
        Map<String, Object> mt = new LinkedHashMap<>();
        for (Map<String, Object> p : profiles) {
            String name = Core.s(p, "name");
            if (name.isEmpty()) {
                String phone = Core.s(p, "phone");
                name = !phone.isEmpty() ? phone : Core.s(p, "email");
            }
            mt.put(Core.s(p, "uid"), name);
        }
        return mt;
    }

    /** Open existing private chat or create it. other = other user's profile. */
    public Map<String, Object> openPrivateChat(Map<String, Object> me,
                                               Map<String, Object> other) throws ApiException {
        String otherUid = Core.s(other, "uid");
        String chatId = Core.privateChatId(uid, otherUid);
        Map<String, Object> existing = getDoc("chats/" + chatId);
        if (existing != null) return existing;
        long now = System.currentTimeMillis();
        Map<String, Object> chat = new LinkedHashMap<>();
        chat.put("type", "private");
        chat.put("title", "");
        chat.put("members", Arrays.asList(uid, otherUid));
        chat.put("memberTitles", memberTitles(Arrays.asList(me, other)));
        chat.put("createdBy", uid);
        chat.put("createdAt", now);
        chat.put("updatedAt", now);
        chat.put("lastMessage", "");
        chat.put("lastSenderId", "");
        chat.put("lastAt", now);
        try {
            return createDoc("chats", chatId, chat);
        } catch (ApiException e) {
            if (e.status == 409) { // created by the other side at the same moment
                Map<String, Object> again = getDoc("chats/" + chatId);
                if (again != null) return again;
            }
            throw e;
        }
    }

    public Map<String, Object> createGroup(String title, Map<String, Object> me,
                                           List<Map<String, Object>> others) throws ApiException {
        List<String> members = new ArrayList<>();
        members.add(uid);
        List<Map<String, Object>> all = new ArrayList<>();
        all.add(me);
        for (Map<String, Object> o : others) {
            String ou = Core.s(o, "uid");
            if (!members.contains(ou)) { members.add(ou); all.add(o); }
        }
        long now = System.currentTimeMillis();
        Map<String, Object> chat = new LinkedHashMap<>();
        chat.put("type", "group");
        chat.put("title", title.trim());
        chat.put("members", members);
        chat.put("memberTitles", memberTitles(all));
        chat.put("createdBy", uid);
        chat.put("createdAt", now);
        chat.put("updatedAt", now);
        chat.put("lastMessage", "");
        chat.put("lastSenderId", "");
        chat.put("lastAt", now);
        return createDoc("chats", null, chat);
    }

    public List<Map<String, Object>> listMessages(String chatId) throws ApiException {
        List<Map<String, Object>> msgs =
                listCollection("chats/" + chatId + "/messages", "createdAt", 100);
        Core.sortByCreatedAsc(msgs);
        return msgs;
    }

    /** Send a text (type "text") or call-request (type "call_request") message. */
    public Map<String, Object> sendMessage(String chatId, String senderName,
                                           String text, String type) throws ApiException {
        long now = System.currentTimeMillis();
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("senderId", uid);
        msg.put("senderName", senderName == null ? "" : senderName);
        msg.put("text", text);
        msg.put("type", type);
        msg.put("createdAt", now);
        msg.put("readBy", Arrays.asList(uid));
        Map<String, Object> saved = createDoc("chats/" + chatId + "/messages", null, msg);
        // Update chat preview; failure here must not make the user resend (duplicate).
        try {
            Map<String, Object> upd = new LinkedHashMap<>();
            upd.put("lastMessage", text);
            upd.put("lastSenderId", uid);
            upd.put("lastAt", now);
            upd.put("updatedAt", now);
            patchDoc("chats/" + chatId, upd);
        } catch (ApiException ignored) { }
        return saved;
    }

    public List<Map<String, Object>> listStatuses() throws ApiException {
        List<Map<String, Object>> rows = listCollection("statuses", "createdAt", 100);
        Core.sortByCreatedDesc(rows);
        return rows;
    }

    public Map<String, Object> postStatus(String name, String text) throws ApiException {
        Map<String, Object> st = new LinkedHashMap<>();
        st.put("uid", uid);
        st.put("name", name == null ? "" : name);
        st.put("text", text);
        st.put("createdAt", System.currentTimeMillis());
        return createDoc("statuses", null, st);
    }

    public void deleteStatus(String statusId) throws ApiException {
        deleteDoc("statuses/" + statusId);
    }

    // ---------------- v2: subfields, presence, typing, read ----------------
    /** PATCH one nested field, e.g. chats/{id} typing.{uid} = now (mask typing.uid). */
    public void patchSubfield(String path, String parent, String key, Object value)
            throws ApiException {
        Map<String, Object> inner = new LinkedHashMap<>();
        inner.put(key, value);
        Map<String, Object> plain = new LinkedHashMap<>();
        plain.put(parent, inner);
        String q = "?updateMask.fieldPaths=" + Core.urlEncode(parent + "." + key);
        Resp r = fs("PATCH", "/" + path + q, Json.write(Core.encodeDocument(plain)));
        parseOk(r);
    }

    public void setPresence(boolean online) throws ApiException {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("online", online);
        p.put("lastSeen", System.currentTimeMillis());
        patchDoc("users/" + uid, p);
    }

    public Map<String, Object> getUser(String userUid) throws ApiException {
        return getDoc("users/" + Core.urlEncode(userUid));
    }

    public Map<String, Object> getChat(String chatId) throws ApiException {
        return getDoc("chats/" + chatId);
    }

    public void setTyping(String chatId) throws ApiException {
        patchSubfield("chats/" + chatId, "typing", uid, System.currentTimeMillis());
    }

    public void setChatRead(String chatId, long at) throws ApiException {
        patchSubfield("chats/" + chatId, "readAt", uid, at);
    }

    /** Mark one incoming message read (only readBy changes; see rules). */
    public void markMessageRead(String chatId, Map<String, Object> msg) throws ApiException {
        Map<String, Object> upd = new LinkedHashMap<>();
        upd.put("readBy", Core.readByWith(msg, uid));
        patchDoc("chats/" + chatId + "/messages/" + Core.s(msg, "_id"), upd);
    }

    /** Count unread incoming messages in a chat (bounded read). */
    public int countUnread(String chatId, long readAt) throws ApiException {
        List<Map<String, Object>> msgs =
                listCollection("chats/" + chatId + "/messages", "createdAt", 100);
        return Core.unreadCount(msgs, uid, readAt);
    }

    // ---------------- v2: media messages ----------------
    /**
     * Send a photo/voice/file message. dataB64 is base64 (no data: prefix),
     * already compressed/capped by the caller; validated again here.
     * preview is the chat-list text (already localized by the caller).
     */
    public Map<String, Object> sendMediaMessage(String chatId, String senderName, String type,
                                                String captionOrName, String dataB64, String mime,
                                                long durationSec, String preview)
            throws ApiException {
        String err = Core.validateMessage(type, captionOrName, dataB64, durationSec);
        if (!err.isEmpty()) throw new ApiException(err, 400);
        long now = System.currentTimeMillis();
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("senderId", uid);
        msg.put("senderName", senderName == null ? "" : senderName);
        msg.put("text", captionOrName == null ? "" : captionOrName);
        msg.put("type", type);
        msg.put("data", dataB64);
        msg.put("mime", mime == null ? "" : mime);
        msg.put("size", Core.base64RawBytes(dataB64));
        msg.put("durationSec", durationSec);
        msg.put("createdAt", now);
        msg.put("readBy", Arrays.asList(uid));
        Map<String, Object> saved = createDoc("chats/" + chatId + "/messages", null, msg);
        try {
            Map<String, Object> upd = new LinkedHashMap<>();
            upd.put("lastMessage", preview == null ? "" : preview);
            upd.put("lastSenderId", uid);
            upd.put("lastAt", now);
            upd.put("updatedAt", now);
            patchDoc("chats/" + chatId, upd);
        } catch (ApiException ignored) { }
        return saved;
    }

    // ---------------- v2: calls (Firestore signaling) ----------------
    public Map<String, Object> createCall(String calleeId, String calleeName, String callerName,
                                          String type) throws ApiException {
        long now = System.currentTimeMillis();
        Map<String, Object> call = new LinkedHashMap<>();
        call.put("callerId", uid);
        call.put("callerName", callerName == null ? "" : callerName);
        call.put("calleeId", calleeId);
        call.put("calleeName", calleeName == null ? "" : calleeName);
        call.put("type", type);
        call.put("status", Core.CALL_RINGING);
        call.put("offer", "");
        call.put("answer", "");
        call.put("createdAt", now);
        call.put("updatedAt", now);
        call.put("endedAt", 0L);
        call.put("durationSec", 0L);
        return createDoc("calls", null, call);
    }

    public Map<String, Object> getCall(String callId) throws ApiException {
        return getDoc("calls/" + callId);
    }

    public void patchCall(String callId, Map<String, Object> fields) throws ApiException {
        Map<String, Object> upd = new LinkedHashMap<>(fields);
        upd.put("updatedAt", System.currentTimeMillis());
        patchDoc("calls/" + callId, upd);
    }

    public void setCallOffer(String callId, String offerJson) throws ApiException {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("offer", offerJson);
        patchCall(callId, f);
    }

    public void setCallAnswer(String callId, String answerJson) throws ApiException {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("answer", answerJson);
        f.put("status", Core.CALL_ACCEPTED);
        patchCall(callId, f);
    }

    public void setCallStatus(String callId, String status, long durationSec)
            throws ApiException {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("status", status);
        f.put("endedAt", System.currentTimeMillis());
        f.put("durationSec", durationSec);
        patchCall(callId, f);
    }

    /** Calls ringing for me right now (caller-side timeout handled by caller). */
    public List<Map<String, Object>> listIncomingCalls() throws ApiException {
        List<Map<String, Object>> rows =
                runQuery(null, "calls", "calleeId", "EQUAL", uid, 20);
        List<Map<String, Object>> ringing = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (Map<String, Object> c : rows) {
            if (Core.CALL_RINGING.equals(Core.s(c, "status")) && !Core.callTimedOut(c, now))
                ringing.add(c);
        }
        Core.sortByCreatedDesc(ringing);
        return ringing;
    }

    /** My call history (outgoing + incoming merged, newest first). */
    public List<Map<String, Object>> listMyCalls() throws ApiException {
        List<Map<String, Object>> out =
                runQuery(null, "calls", "callerId", "EQUAL", uid, 50);
        List<Map<String, Object>> in =
                runQuery(null, "calls", "calleeId", "EQUAL", uid, 50);
        return Core.mergeCalls(out, in);
    }

    public void addIce(String callId, String candidateJson) throws ApiException {
        Map<String, Object> ice = new LinkedHashMap<>();
        ice.put("from", uid);
        ice.put("candidate", candidateJson);
        ice.put("createdAt", System.currentTimeMillis());
        createDoc("calls/" + callId + "/ice", null, ice);
    }

    public List<Map<String, Object>> listIce(String callId) throws ApiException {
        List<Map<String, Object>> rows =
                listCollection("calls/" + callId + "/ice", "createdAt", 100);
        Core.sortByCreatedAsc(rows);
        return rows;
    }

}
