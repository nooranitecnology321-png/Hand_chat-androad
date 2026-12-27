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
        check("email invalid space", !Core.isValidEmail("a b@c.co"));
        check("password ok", Core.isValidPassword("123456"));
        check("password short", !Core.isValidPassword("12345"));
        check("password null", !Core.isValidPassword(null));

        List<String> members = Core.parseMembers("a@mail.com, B@mail.com\nuid123; a@mail.com");
        eq("members count dedupe", members.size(), 3);
        eq("members email lower", members.get(1), "b@mail.com");
        eq("members uid kept", members.get(2), "uid123");
        eq("members empty", Core.parseMembers("  , ; ").size(), 0);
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
                "err_weak_password", "err_bad_email", "err_auth_disabled",
                "err_bad_config", "err_too_many", "err_user_disabled",
                "err_session", "err_not_found", "err_server", "err_offline", "err_generic"};
        for (String k : errKeys) check("L has " + k, L.keys().contains(k));

        System.out.println("CoreTest: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static Map<String, Object> msg(long createdAt) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("createdAt", createdAt);
        return m;
    }
}
