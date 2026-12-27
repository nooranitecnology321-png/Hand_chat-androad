package com.noorani.haandchat;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Plain JVM tests: config parser, chat ids, Firestore codec, validation, strings, errors. */
public class CoreTest {
    static int passed = 0, failed = 0;

    static void check(String name, boolean cond) {
        if (cond) passed++;
        else { failed++; System.out.println("FAIL: " + name); }
    }
    static void eq(String name, Object got, Object want) {
        boolean ok = want == null ? got == null : want.equals(got);
        if (!ok) System.out.println("FAIL: " + name + " got=<" + got + "> want=<" + want + ">");
        if (ok) passed++; else failed++;
    }

    public static void main(String[] args) throws Exception {
        // ---- firebaseConfig parsing: JS literal ----
        String js = "const firebaseConfig = {\n"
                + "  apiKey: \"AIzaSyTESTKEY123\",\n"
                + "  authDomain: \"haand-chat.firebaseapp.com\",\n"
                + "  projectId: \"haand-chat\",\n"
                + "  storageBucket: \"haand-chat.firebasestorage.app\",\n"
                + "  messagingSenderId: \"1234567890\",\n"
                + "  appId: \"1:1234567890:web:abcdef\"\n};";
        Core.Config c = Core.parseConfig(js);
        check("config js parsed", c != null);
        eq("config apiKey", c.apiKey, "AIzaSyTESTKEY123");
        eq("config projectId", c.projectId, "haand-chat");
        eq("config authDomain", c.authDomain, "haand-chat.firebaseapp.com");
        eq("config storageBucket", c.storageBucket, "haand-chat.firebasestorage.app");
        eq("config sender", c.messagingSenderId, "1234567890");
        eq("config appId", c.appId, "1:1234567890:web:abcdef");
        check("config usable", c.isUsable());

        // ---- config parsing: JSON + single quotes ----
        Core.Config cj = Core.parseConfig(
                "{\"apiKey\":\"KEY2\",\"projectId\":\"my-proj-1\",\"appId\":\"1:2:web:3\"}");
        check("config json parsed", cj != null && "KEY2".equals(cj.apiKey));
        Core.Config cs = Core.parseConfig("{apiKey: 'KEY3', projectId: 'proj-xyz'}");
        check("config single quotes", cs != null && "KEY3".equals(cs.apiKey));

        // ---- config rejection ----
        eq("config empty", Core.parseConfig(""), null);
        eq("config null", Core.parseConfig(null), null);
        eq("config no apiKey", Core.parseConfig("{projectId: \"haand-chat\"}"), null);
        eq("config no project", Core.parseConfig("{apiKey: \"K\"}"), null);
        eq("config bad project", Core.parseConfig("{apiKey: \"K\", projectId: \"Bad_Project!\"}"), null);
        eq("config garbage", Core.parseConfig("hello world"), null);
        check("project id valid", Core.isValidProjectId("haand-chat-123"));
        check("project id too short", !Core.isValidProjectId("abc"));
        check("project id uppercase", !Core.isValidProjectId("HaandChat"));

        // ---- config roundtrip through map/json (persistence shape) ----
        Core.Config back = Core.Config.fromMap(
                Json.asMap(Json.parse(Json.write(c.toMap()))));
        eq("config roundtrip apiKey", back.apiKey, c.apiKey);
        eq("config roundtrip project", back.projectId, c.projectId);
        eq("config roundtrip appId", back.appId, c.appId);

        // ---- embedded default connection fallback (dummy values only) ----
        String dummyDefault = "{\"apiKey\":\"DUMMY-DEFAULT-KEY\",\"projectId\":\"dummy-proj-1\","
                + "\"authDomain\":\"dummy-proj-1.firebaseapp.com\",\"appId\":\"1:1:web:dummy\"}";
        String dummySaved = "{\"apiKey\":\"DUMMY-SAVED-KEY\",\"projectId\":\"saved-proj-2\"}";
        Core.Config chosen1 = Core.chooseConfig("", dummyDefault);
        check("default used when nothing saved",
                chosen1 != null && "dummy-proj-1".equals(chosen1.projectId));
        Core.Config chosen2 = Core.chooseConfig(null, dummyDefault);
        check("default used when saved null", chosen2 != null && chosen2.isUsable());
        Core.Config chosen3 = Core.chooseConfig(dummySaved, dummyDefault);
        check("saved different-project config falls back to default",
                chosen3 != null && "dummy-proj-1".equals(chosen3.projectId));
        Core.Config chosen3b = Core.chooseConfig(dummySaved, dummyDefault, true);
        check("explicitly saved config wins over default",
                chosen3b != null && "saved-proj-2".equals(chosen3b.projectId));
        String dummySavedSame = "{\"apiKey\":\"OTHER-KEY\",\"projectId\":\"dummy-proj-1\"}";
        Core.Config chosen3c = Core.chooseConfig(dummySavedSame, dummyDefault);
        check("saved same-project config wins",
                chosen3c != null && "OTHER-KEY".equals(chosen3c.apiKey));
        Core.Config chosen3d = Core.chooseConfig(dummySaved, "");
        check("saved config used when no default",
                chosen3d != null && "saved-proj-2".equals(chosen3d.projectId));
        Core.Config chosen4 = Core.chooseConfig("{garbage", dummyDefault);
        check("default used when saved invalid",
                chosen4 != null && "dummy-proj-1".equals(chosen4.projectId));
        eq("no saved no default", Core.chooseConfig("", ""), null);
        eq("invalid default rejected", Core.chooseConfig("", "{\"projectId\":\"x\"}"), null);
        check("committed DefaultConfig placeholder empty", DefaultConfig.JSON.isEmpty());

        // ---- deterministic private chat id ----
        eq("dm id order1", Core.privateChatId("uidB", "uidA"), "dm_uidA_uidB");
        eq("dm id order2", Core.privateChatId("uidA", "uidB"), "dm_uidA_uidB");
        eq("dm id same both sides",
                Core.privateChatId("x1", "y2"), Core.privateChatId("y2", "x1"));
        check("dm id differs per pair",
                !Core.privateChatId("a", "b").equals(Core.privateChatId("a", "c")));

        // ---- validation / normalization ----
        eq("digits pashto", Core.normalizeDigits("۰۱۲۳۴۵۶۷۸۹"), "0123456789");
        eq("digits arabic", Core.normalizeDigits("٠١٢٣"), "0123");
        eq("email normalize", Core.normalizeEmail("  Ahmad@Example.COM "), "ahmad@example.com");
        eq("email pashto digits", Core.normalizeEmail("user۱۲۳@mail.com"), "user123@mail.com");
        check("email valid", Core.isValidEmail("a@b.co"));
        check("email invalid no at", !Core.isValidEmail("ab.co"));
        check("email invalid no dot", !Core.isValidEmail("a@b"));
        check("email spaces forgiven", Core.isValidEmail("a b@c.co"));
        check("password ok", Core.isValidPassword("123456"));
        check("password short", !Core.isValidPassword("12345"));
        check("password null", !Core.isValidPassword(null));

        List<String> members = Core.parseMembers("a@mail.com, B@mail.com\nuid123; a@mail.com");
        eq("members count dedupe", members.size(), 3);
        eq("members email lower", members.get(1), "b@mail.com");
        eq("members uid kept", members.get(2), "uid123");
        eq("members empty", Core.parseMembers("  , ; ").size(), 0);
        List<String> phoneMembers = Core.parseMembers("+93 70 123 4567, 0798765432\na@mail.com");
        eq("members phone spaced kept", phoneMembers.size(), 3);
        eq("members phone normalized", phoneMembers.get(0), "+93701234567");
        eq("members phone local normalized", phoneMembers.get(1), "+93798765432");
        eq("members null", Core.parseMembers(null).size(), 0);

        eq("url encode", Core.urlEncode("a b@c"), "a%20b%40c");
        eq("doc id", Core.docIdFromName(
                "projects/p/databases/(default)/documents/chats/dm_a_b"), "dm_a_b");
        eq("doc id plain", Core.docIdFromName("abc"), "abc");

        // ---- Firestore encode ----
        Map<String, Object> plain = new LinkedHashMap<>();
        plain.put("text", "سلام وروره");
        plain.put("createdAt", 1735689600000L);
        plain.put("members", Arrays.asList("uidA", "uidB"));
        plain.put("flag", Boolean.TRUE);
        Map<String, Object> memberTitles = new LinkedHashMap<>();
        memberTitles.put("uidA", "احمد");
        plain.put("memberTitles", memberTitles);
        String encoded = Json.write(Core.encodeDocument(plain));
        check("encode stringValue", encoded.contains("\"stringValue\":\"سلام وروره\""));
        check("encode integerValue string", encoded.contains("\"integerValue\":\"1735689600000\""));
        check("encode arrayValue", encoded.contains("\"arrayValue\""));
        check("encode booleanValue", encoded.contains("\"booleanValue\":true"));
        check("encode mapValue", encoded.contains("\"mapValue\""));

        // ---- Firestore decode roundtrip ----
        Map<String, Object> doc = Json.asMap(Json.parse(
                "{\"name\":\"projects/p/databases/(default)/documents/chats/dm_uidA_uidB\","
                + "\"fields\":" + Json.write(Core.encodeFields(plain)) + "}"));
        Map<String, Object> dec = Core.decodeDocument(doc);
        eq("decode _id", dec.get("_id"), "dm_uidA_uidB");
        eq("decode text", Core.s(dec, "text"), "سلام وروره");
        eq("decode createdAt", Core.l(dec, "createdAt"), 1735689600000L);
        eq("decode members", Core.strList(dec, "members"), Arrays.asList("uidA", "uidB"));
        eq("decode flag", dec.get("flag"), Boolean.TRUE);
        check("decode memberTitles", dec.get("memberTitles") instanceof Map);
        eq("decode memberTitles value",
                ((Map<?, ?>) dec.get("memberTitles")).get("uidA"), "احمد");

        // ---- decode list + runQuery shapes ----
        Map<String, Object> listResp = Json.asMap(Json.parse(
                "{\"documents\":[{\"name\":\"x/documents/statuses/s1\",\"fields\":"
                + "{\"text\":{\"stringValue\":\"hi\"},\"createdAt\":{\"integerValue\":\"5\"}}}]}"));
        List<Map<String, Object>> rows = Core.decodeDocumentList(listResp);
        eq("list rows", rows.size(), 1);
        eq("list row id", Core.s(rows.get(0), "_id"), "s1");
        eq("list row text", Core.s(rows.get(0), "text"), "hi");

        Object rq = Json.parse("[{\"document\":{\"name\":\"x/documents/chats/c1\",\"fields\":"
                + "{\"type\":{\"stringValue\":\"group\"}}}},{\"readTime\":\"2026-01-01T00:00:00Z\"}]");
        List<Map<String, Object>> rqRows = Core.decodeRunQuery(rq);
        eq("runquery rows skip readTime", rqRows.size(), 1);
        eq("runquery type", Core.s(rqRows.get(0), "type"), "group");
        eq("runquery empty", Core.decodeRunQuery(Json.parse("[]")).size(), 0);

        // decode scalar edge cases
        eq("decode null value", Core.decodeValue(Json.obj("nullValue", null)), null);
        eq("decode timestamp", Core.decodeValue(
                Json.obj("timestampValue", "2026-01-01T00:00:00Z")), "2026-01-01T00:00:00Z");
        eq("decode double", Core.decodeValue(Json.obj("doubleValue", 1.5)), 1.5);

        // ---- sorting + titles ----
        Map<String, Object> chat1 = new LinkedHashMap<>();
        chat1.put("_id", "c1"); chat1.put("lastAt", 100L);
        Map<String, Object> chat2 = new LinkedHashMap<>();
        chat2.put("_id", "c2"); chat2.put("lastAt", 300L);
        Map<String, Object> chat3 = new LinkedHashMap<>();
        chat3.put("_id", "c3"); chat3.put("createdAt", 200L);
        List<Map<String, Object>> chats = Arrays.asList(chat1, chat2, chat3);
        Core.sortChats(chats);
        eq("sort chats newest first", Core.s(chats.get(0), "_id"), "c2");
        eq("sort chats fallback createdAt", Core.s(chats.get(1), "_id"), "c3");

        Map<String, Object> priv = new LinkedHashMap<>();
        priv.put("type", "private");
        Map<String, Object> mt = new LinkedHashMap<>();
        mt.put("uidA", "زه"); mt.put("uidB", "ملګری");
        priv.put("memberTitles", mt);
        eq("private title is other", Core.chatTitle(priv, "uidA", "ګروپ"), "ملګری");
        eq("private title reverse", Core.chatTitle(priv, "uidB", "ګروپ"), "زه");
        Map<String, Object> grp = new LinkedHashMap<>();
        grp.put("type", "group"); grp.put("title", "کورنۍ");
        eq("group title", Core.chatTitle(grp, "uidA", "ګروپ"), "کورنۍ");
        Map<String, Object> grpNoTitle = new LinkedHashMap<>();
        grpNoTitle.put("type", "group");
        eq("group title fallback", Core.chatTitle(grpNoTitle, "uidA", "ګروپ"), "ګروپ");

        List<Map<String, Object>> msgs = Arrays.asList(
                msg(30), msg(10), msg(20));
        Core.sortByCreatedAsc(msgs);
        eq("sort msgs asc", Core.l(msgs.get(0), "createdAt"), 10L);
        Core.sortByCreatedDesc(msgs);
        eq("sort msgs desc", Core.l(msgs.get(0), "createdAt"), 30L);

        // ---- error classification ----
        eq("err rules", Core.errorKey(403,
                "{\"error\":{\"status\":\"PERMISSION_DENIED\"}}"), "err_rules");
        eq("err rules message", Core.errorKey(403,
                "Missing or insufficient permissions."), "err_rules");
        eq("err email exists", Core.errorKey(400, "EMAIL_EXISTS"), "err_email_exists");
        eq("err bad login", Core.errorKey(400, "INVALID_LOGIN_CREDENTIALS"), "err_bad_login");
        eq("err weak pw", Core.errorKey(400, "WEAK_PASSWORD : ..."), "err_weak_password");
        eq("err auth disabled", Core.errorKey(400, "OPERATION_NOT_ALLOWED"), "err_auth_disabled");
        eq("err bad config", Core.errorKey(400, "API_KEY_INVALID"), "err_bad_config");
        eq("err too many", Core.errorKey(400, "TOO_MANY_ATTEMPTS_TRY_LATER"), "err_too_many");
        eq("err session", Core.errorKey(400, "TOKEN_EXPIRED"), "err_session");
        eq("err not found", Core.errorKey(404, "{}"), "err_not_found");
        eq("err server", Core.errorKey(500, "{}"), "err_server");
        eq("err offline", Core.errorKey(0, ""), "err_offline");
        eq("err generic", Core.errorKey(400, "{}"), "err_generic");

        // ---- JSON sanity (Pashto + escapes) ----
        Map<String, Object> j = Json.asMap(Json.parse(
                "{\"a\":\"پښتو \\\"چټ\\\"\",\"n\":42,\"arr\":[1,true,null]}"));
        eq("json pashto", Json.str(j, "a"), "پښتو \"چټ\"");
        eq("json number", Json.str(j, "n"), "42");
        eq("json write roundtrip",
                Json.str(Json.asMap(Json.parse(Json.write(j))), "a"), "پښتو \"چټ\"");


        // ---- v2: media validation ----
        check("media image ok", Core.validateMessage("image", "", "aGVsbG8=", 0).isEmpty());
        check("media voice ok", Core.validateMessage("voice", "", "aGVsbG8=", 30).isEmpty());
        check("media file ok", Core.validateMessage("file", "doc.pdf", "aGVsbG8=", 0).isEmpty());
        eq("media too big", Core.validateMessage("image", "",
                new String(new char[Core.MAX_MEDIA_B64 + 1]).replace('\0', 'A'), 0), "err_too_big");
        eq("media empty data", Core.validateMessage("image", "", "", 0), "err_generic");
        eq("voice too long", Core.validateMessage("voice", "", "aGVsbG8=", 120), "err_too_big");
        eq("voice zero dur", Core.validateMessage("voice", "", "aGVsbG8=", 0), "err_too_big");
        eq("text empty", Core.validateMessage("text", "  ", null, 0), "err_message_empty");
        check("text ok", Core.validateMessage("text", "سلام", null, 0).isEmpty());
        eq("bad type", Core.validateMessage("sticker", "x", "AA==", 0), "err_generic");
        eq("b64 raw bytes", Core.base64RawBytes("aGVsbG8="), 5L);
        eq("b64 raw empty", Core.base64RawBytes(""), 0L);
        eq("preview photo", Core.previewKey("image"), "preview_photo");
        eq("preview voice", Core.previewKey("voice"), "preview_voice");
        eq("preview text none", Core.previewKey("text"), "");

        // ---- v2: presence / typing / read ----
        long now = 1000000L;
        Map<String, Object> prof = new LinkedHashMap<>();
        prof.put("online", Boolean.TRUE); prof.put("lastSeen", now - 10000);
        check("online fresh", Core.isOnline(prof, now));
        prof.put("lastSeen", now - 120000);
        check("online stale", !Core.isOnline(prof, now));
        prof.put("online", Boolean.FALSE); prof.put("lastSeen", now);
        check("offline flag", !Core.isOnline(prof, now));
        check("online null profile", !Core.isOnline(null, now));

        Map<String, Object> chatDoc = new LinkedHashMap<>();
        Map<String, Object> typing = new LinkedHashMap<>();
        typing.put("uidB", now - 1000);
        chatDoc.put("typing", typing);
        Map<String, Object> readAt = new LinkedHashMap<>();
        readAt.put("uidA", 500L);
        chatDoc.put("readAt", readAt);
        check("typing fresh", Core.isTyping(chatDoc, "uidB", now));
        check("typing not me", !Core.isTyping(chatDoc, "uidA", now));
        check("typing stale", !Core.isTyping(chatDoc, "uidB", now + 10000));
        eq("nested readAt", Core.nestedLong(chatDoc, "readAt", "uidA"), 500L);
        eq("nested missing", Core.nestedLong(chatDoc, "readAt", "uidZ"), 0L);

        List<Map<String, Object>> unreadMsgs = Arrays.asList(
                msgFrom("uidB", 100), msgFrom("uidB", 600), msgFrom("uidA", 700),
                msgFrom("uidB", 800));
        eq("unread count", Core.unreadCount(unreadMsgs, "uidA", 500), 2);
        eq("unread none", Core.unreadCount(unreadMsgs, "uidA", 900), 0);

        Map<String, Object> myMsg = msgFrom("uidA", 100);
        myMsg.put("readBy", Arrays.asList("uidA"));
        eq("tick sent", Core.tickState(myMsg, "uidA"), 1);
        myMsg.put("readBy", Arrays.asList("uidA", "uidB"));
        eq("tick read", Core.tickState(myMsg, "uidA"), 2);
        Map<String, Object> inMsg = msgFrom("uidB", 100);
        inMsg.put("readBy", Arrays.asList("uidB"));
        check("needs read mark", Core.needsReadMark(inMsg, "uidA"));
        eq("readByWith adds", Core.readByWith(inMsg, "uidA"),
                Arrays.asList("uidB", "uidA"));
        inMsg.put("readBy", Arrays.asList("uidB", "uidA"));
        check("no double mark", !Core.needsReadMark(inMsg, "uidA"));
        eq("readByWith dedupe", Core.readByWith(inMsg, "uidA").size(), 2);

        // readBy-only update mirror (rules logic)
        Map<String, Object> before = msgFrom("uidB", 100);
        before.put("text", "hi"); before.put("type", "text");
        before.put("readBy", Arrays.asList("uidB"));
        Map<String, Object> after = new LinkedHashMap<>(before);
        after.put("readBy", Arrays.asList("uidB", "uidA"));
        check("readBy-only ok", Core.messageUpdateOnlyReadBy(before, after, "uidA"));
        Map<String, Object> tampered = new LinkedHashMap<>(after);
        tampered.put("text", "changed");
        check("text tamper blocked", !Core.messageUpdateOnlyReadBy(before, tampered, "uidA"));
        Map<String, Object> shrunk = new LinkedHashMap<>(before);
        shrunk.put("readBy", Arrays.asList("uidA"));
        check("readBy shrink blocked", !Core.messageUpdateOnlyReadBy(before, shrunk, "uidA"));

        // ---- v2: calls ----
        check("call type voice", Core.isCallType("voice"));
        check("call type video", Core.isCallType("video"));
        check("call type bad", !Core.isCallType("group"));
        check("ringing->accepted", Core.callTransitionOk("ringing", "accepted"));
        check("ringing->rejected", Core.callTransitionOk("ringing", "rejected"));
        check("ringing->missed", Core.callTransitionOk("ringing", "missed"));
        check("accepted->ended", Core.callTransitionOk("accepted", "ended"));
        check("ended terminal", !Core.callTransitionOk("ended", "accepted"));
        check("rejected terminal", !Core.callTransitionOk("rejected", "ended"));
        check("accepted not missed", !Core.callTransitionOk("accepted", "missed"));

        Map<String, Object> call = new LinkedHashMap<>();
        call.put("_id", "call1"); call.put("callerId", "uidA"); call.put("calleeId", "uidB");
        call.put("callerName", "احمد"); call.put("calleeName", "ملګری");
        call.put("type", "video"); call.put("status", "ringing"); call.put("createdAt", now);
        check("call not timed out", !Core.callTimedOut(call, now + 10000));
        check("call timed out", Core.callTimedOut(call, now + 60000));
        eq("direction outgoing", Core.callDirectionKey(call, "uidA"), "call_outgoing");
        eq("direction incoming", Core.callDirectionKey(call, "uidB"), "call_incoming");
        call.put("status", "missed");
        eq("direction missed", Core.callDirectionKey(call, "uidB"), "call_missed");
        eq("direction missed caller", Core.callDirectionKey(call, "uidA"), "call_outgoing");
        eq("other party", Core.otherCallParty(call, "uidA"), "uidB");
        eq("other name", Core.otherCallName(call, "uidB"), "احمد");
        eq("duration fmt", Core.formatDuration(65), "1:05");
        eq("duration zero", Core.formatDuration(0), "0:00");
        eq("duration hour", Core.formatDuration(3725), "62:05");

        Map<String, Object> call2 = new LinkedHashMap<>(call);
        call2.put("_id", "call2"); call2.put("createdAt", now + 5000);
        List<Map<String, Object>> merged = Core.mergeCalls(
                Arrays.asList(call, call2), Arrays.asList(call));
        eq("merge dedupe", merged.size(), 2);
        eq("merge newest first", Core.s(merged.get(0), "_id"), "call2");

        // ---- v2: signaling payload validation ----
        String offer = "{\"type\":\"offer\",\"sdp\":\"v=0\\r\\no=- 123 2 IN IP4 127.0.0.1\\r\\ns=-\\r\\n\"}";
        String answer = "{\"type\":\"answer\",\"sdp\":\"v=0\\r\\no=- 456 2 IN IP4 127.0.0.1\\r\\ns=-\\r\\n\"}";
        check("sdp offer ok", Core.isValidSdp(offer, "offer"));
        check("sdp answer ok", Core.isValidSdp(answer, "answer"));
        check("sdp wrong type", !Core.isValidSdp(offer, "answer"));
        check("sdp garbage", !Core.isValidSdp("hello", "offer"));
        check("sdp empty", !Core.isValidSdp("", "offer"));
        check("sdp short", !Core.isValidSdp("{\"type\":\"offer\",\"sdp\":\"x\"}", "offer"));
        String ice = "{\"candidate\":\"candidate:1 1 udp 2122260223 192.168.1.2 54321 typ host\","
                + "\"sdpMid\":\"0\",\"sdpMLineIndex\":0}";
        check("ice ok", Core.isValidIce(ice));
        check("ice garbage", !Core.isValidIce("{}"));
        check("ice empty", !Core.isValidIce(""));

        // signaling payload survives Firestore codec roundtrip
        Map<String, Object> callDoc = new LinkedHashMap<>();
        callDoc.put("offer", offer); callDoc.put("status", "ringing");
        Map<String, Object> callBack = Core.decodeDocument(Json.asMap(Json.parse(
                "{\"name\":\"x/documents/calls/call1\",\"fields\":"
                + Json.write(Core.encodeFields(callDoc)) + "}")));
        eq("offer roundtrip", Core.s(callBack, "offer"), offer);

        // ---- v2.2: mobile-number identity (no SMS) ----
        eq("phone afghan local", Core.normalizePhone("0701234567"), "+93701234567");
        eq("phone afghan no zero", Core.normalizePhone("701234567"), "+93701234567");
        eq("phone afghan intl", Core.normalizePhone("+93701234567"), "+93701234567");
        eq("phone afghan 0093", Core.normalizePhone("0093701234567"), "+93701234567");
        eq("phone afghan 93", Core.normalizePhone("93701234567"), "+93701234567");
        eq("phone spaced dashed", Core.normalizePhone("+93 70-123-4567"), "+93701234567");
        eq("phone pashto digits", Core.normalizePhone("۰۷۰۱۲۳۴۵۶۷"), "+93701234567");
        eq("phone arabic digits", Core.normalizePhone("٠٧٠١٢٣٤٥٦٧"), "+93701234567");
        eq("phone other country", Core.normalizePhone("+447911123456"), "+447911123456");
        eq("phone too short", Core.normalizePhone("070123"), "");
        eq("phone letters", Core.normalizePhone("070abc4567"), "");
        eq("phone email rejected", Core.normalizePhone("a@mail.com"), "");
        eq("phone empty", Core.normalizePhone(""), "");
        eq("phone null", Core.normalizePhone(null), "");
        check("phone valid", Core.isValidPhone("079 876 5432"));
        check("phone like local", Core.isPhoneLike("0701234567"));
        check("phone like intl", Core.isPhoneLike("+93 70 123 4567"));
        check("uid not phone like", !Core.isPhoneLike("aB3dEf6hIjKlMnOpQrStUvWxYz12"));
        check("email not phone like", !Core.isPhoneLike("a@mail.com"));
        eq("phone auth email", Core.phoneAuthEmail("0701234567"),
                "p93701234567@phone.haandchat.app");
        eq("phone auth email invalid", Core.phoneAuthEmail("123"), "");
        check("phone auth email valid email",
                Core.isValidEmail(Core.phoneAuthEmail("0701234567")));
        check("is phone auth email", Core.isPhoneAuthEmail("p93701234567@phone.haandchat.app"));
        check("real email not phone auth", !Core.isPhoneAuthEmail("a@mail.com"));
        eq("phone from auth email", Core.phoneFromAuthEmail("p93701234567@phone.haandchat.app"),
                "+93701234567");
        eq("phone from real email", Core.phoneFromAuthEmail("a@mail.com"), "");
        eq("auth email phone mode", Core.authEmailFor("0701234567", true),
                "p93701234567@phone.haandchat.app");
        eq("auth email email mode", Core.authEmailFor(" A@Mail.COM ", false), "a@mail.com");
        eq("auth email bad phone mode", Core.authEmailFor("a@mail.com", true), "");
        eq("auth email bad email mode", Core.authEmailFor("0701234567", false), "");
        eq("identifier email", Core.identifierKind("a@mail.com"), "email");
        eq("identifier phone", Core.identifierKind("0701234567"), "phone");
        eq("identifier uid", Core.identifierKind("aB3dEf6hIjKlMnOpQrStUvWxYz12"), "uid");
        eq("auth err phone exists", Core.authErrorKey("err_email_exists", true), "err_phone_exists");
        eq("auth err phone login", Core.authErrorKey("err_bad_login", true), "err_bad_login_phone");
        eq("auth err email unchanged", Core.authErrorKey("err_email_exists", false), "err_email_exists");
        eq("auth err other unchanged", Core.authErrorKey("err_offline", true), "err_offline");
        // email forgiveness
        eq("email fullwidth at", Core.normalizeEmail("Ahmad＠Mail.COM"), "ahmad@mail.com");
        check("email plus valid", Core.isValidEmail("a.b+tag@mail.co.uk"));
        check("email underscore domain invalid", !Core.isValidEmail("a@ma_il.com"));
        eq("clean name cap", Core.cleanName(new String(new char[100]).replace('\0', 'x')).length(), 80);
        eq("clean name trim", Core.cleanName("  احمد  "), "احمد");
        // error codes + new classifications
        eq("error code auth", Core.errorCode(
                "{\"error\":{\"code\":400,\"message\":\"EMAIL_EXISTS\"}}"), "EMAIL_EXISTS");
        eq("error code firestore", Core.errorCode(
                "{\"error\":{\"status\":\"PERMISSION_DENIED\"}}"), "PERMISSION_DENIED");
        eq("error code none", Core.errorCode("{}"), "");
        eq("err missing email", Core.errorKey(400, "MISSING_EMAIL"), "err_bad_email");
        eq("err missing password", Core.errorKey(400, "MISSING_PASSWORD"), "err_weak_password");
        eq("err invalid id token", Core.errorKey(401, "INVALID_ID_TOKEN"), "err_session");
        eq("err unauthenticated", Core.errorKey(401, "UNAUTHENTICATED"), "err_session");
        eq("err quota", Core.errorKey(429, "RESOURCE_EXHAUSTED"), "err_too_many");

        // ---- localization completeness ----
        int keyCount = 0;
        for (String k : L.keys()) {
            keyCount++;
            String[] v = L.raw(k);
            check("L " + k + " has 3", v != null && v.length == 3);
            check("L " + k + " ps non-empty", v[0] != null && !v[0].trim().isEmpty());
            check("L " + k + " fa non-empty", v[1] != null && !v[1].trim().isEmpty());
            check("L " + k + " en non-empty", v[2] != null && !v[2].trim().isEmpty());
        }
        check("L key count >= 70", keyCount >= 70);
        eq("L default pashto", L.t(L.PS, "tab_chats"), "چټونه");
        eq("L english", L.t(L.EN, "tab_chats"), "Chats");
        check("L rtl ps", L.isRtl(L.PS));
        check("L rtl fa", L.isRtl(L.FA));
        check("L ltr en", !L.isRtl(L.EN));
        // every error key Core can return exists in L
        String[] errKeys = {"err_rules", "err_email_exists", "err_bad_login",
                "err_phone_exists", "err_bad_login_phone", "err_bad_phone",
                "err_bad_login_signup_hint", "err_profile_save",
                "err_weak_password", "err_bad_email", "err_auth_disabled",
                "err_bad_config", "err_too_many", "err_user_disabled",
                "err_session", "err_not_found", "err_server", "err_offline", "err_generic"};
        for (String k : errKeys) check("L has " + k, L.keys().contains(k));

        System.out.println("CoreTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static Map<String, Object> msgFrom(String senderId, long createdAt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("senderId", senderId);
        m.put("createdAt", createdAt);
        return m;
    }

    private static Map<String, Object> msg(long createdAt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("createdAt", createdAt);
        return m;
    }
}
