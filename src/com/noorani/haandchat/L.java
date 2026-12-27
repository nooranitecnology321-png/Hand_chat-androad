package com.noorani.haandchat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** UI strings: Pashto (default, RTL), Dari (RTL), English (LTR). */
public final class L {
    private L() {}
    public static final String PS = "ps", FA = "fa", EN = "en";
    private static final Map<String, String[]> S = new LinkedHashMap<>();

    private static void put(String k, String ps, String fa, String en) {
        S.put(k, new String[]{ps, fa, en});
    }

    static {
        put("app_name", "HAAND CHAT", "HAAND CHAT", "HAAND CHAT");
        put("tagline", "ونښلئ • خبرې وکړئ • شریک کړئ", "وصل شوید • چت کنید • شریک سازید", "Connect • Chat • Share");
        put("tab_chats", "چټونه", "چت‌ها", "Chats");
        put("tab_status", "سټېټس", "وضعیت", "Status");
        put("tab_calls", "زنګونه", "تماس‌ها", "Calls");
        put("tab_profile", "پروفایل", "پروفایل", "Profile");
        put("search_hint", "چټ ولټوئ…", "جستجوی چت…", "Search chats…");
        put("new_chat", "نوی چټ", "چت جدید", "New chat");
        put("new_group", "نوی ګروپ", "گروه جدید", "New group");
        put("refresh", "تازه کول", "تازه‌سازی", "Refresh");
        put("loading", "بارېږي…", "در حال بارگذاری…", "Loading…");
        put("no_chats", "لا چټ نشته.\n«نوی چټ» کېکاږئ او د ملګري ایمیل یا UID ولیکئ.",
                "هنوز چتی نیست.\n«چت جدید» را بزنید و ایمیل یا UID دوست را بنویسید.",
                "No chats yet.\nTap New chat and enter your friend's email or UID.");
        put("no_results", "هېڅ چټ ونه موندل شو.", "هیچ چتی یافت نشد.", "No chats found.");
        put("group", "ګروپ", "گروه", "Group");
        put("members", "غړي", "اعضا", "members");
        put("you", "تاسو", "شما", "You");
        put("message_hint", "پیغام ولیکئ…", "پیام بنویسید…", "Type a message…");
        put("send", "لېږل", "ارسال", "Send");
        put("back", "شاته", "بازگشت", "Back");
        put("no_messages", "لا پیغام نشته. لومړی سلام ووایئ! 👋",
                "هنوز پیامی نیست. اولین سلام را بگویید! 👋",
                "No messages yet. Say the first hello! 👋");
        put("call_request_msg", "📞 ما ته زنګ ووهئ، مهرباني وکړئ.",
                "📞 لطفاً به من تماس بگیرید.", "📞 Please call me.");
        put("call_request_sent", "د زنګ غوښتنه ولېږل شوه ✅", "درخواست تماس ارسال شد ✅", "Call request sent ✅");
        // setup / config
        put("setup_title", "Firebase ونښلوئ", "اتصال Firebase", "Connect Firebase");
        put("setup_body",
                "دا اپ ستاسو په خپله Firebase پروژه کې کار کوي.\n\n۱) په کمپیوټر/موبایل کې Firebase Console پرانیزئ.\n۲) خپله پروژه (Haand Chat) وټاکئ.\n۳) Project settings → Your apps → Web app → firebaseConfig کاپي کړئ.\n۴) همدلته یې پېسټ کړئ او «خوندي کول» کېکاږئ.\n\nConfig یوازې په همدې موبایل کې خوندي کېږي، چا ته نه لېږل کېږي.",
                "این اپ با پروژه Firebase خود شما کار می‌کند.\n\n۱) Firebase Console را باز کنید.\n۲) پروژه خود (Haand Chat) را انتخاب کنید.\n۳) از Project settings → Your apps → Web app، ‏firebaseConfig را کاپی کنید.\n۴) همین‌جا پیست کنید و «ذخیره» را بزنید.\n\nConfig فقط در همین موبایل ذخیره می‌شود و به کسی ارسال نمی‌شود.",
                "This app works with your own Firebase project.\n\n1) Open Firebase Console.\n2) Choose your project (Haand Chat).\n3) Project settings → Your apps → Web app → copy firebaseConfig.\n4) Paste it here and tap Save.\n\nThe config is stored only on this phone and is never sent to anyone.");
        put("config_hint", "firebaseConfig دلته پېسټ کړئ…", "firebaseConfig را اینجا پیست کنید…", "Paste firebaseConfig here…");
        put("save", "خوندي کول", "ذخیره", "Save");
        put("saved", "خوندي شو ✅", "ذخیره شد ✅", "Saved ✅");
        put("err_config_parse",
                "Config سم نه دی. ټول firebaseConfig کاپي کړئ (apiKey او projectId باید پکې وي).",
                "Config درست نیست. تمام firebaseConfig را کاپی کنید (apiKey و projectId باید باشد).",
                "That config is not valid. Copy the whole firebaseConfig (it must contain apiKey and projectId).");
        put("change_config", "Firebase Config بدلول", "تغییر Firebase Config", "Change Firebase config");
        put("guide", "لارښود او Rules", "راهنما و Rules", "Guide & Rules");
        put("copy_rules", "Firestore Rules کاپي کړئ", "کاپی Firestore Rules", "Copy Firestore Rules");
        put("copied", "کاپي شو ✅", "کاپی شد ✅", "Copied ✅");
        put("guide_body",
                "ګام په ګام تنظیم:\n\n۱) Firebase Console کې Authentication → Sign-in method → Email/Password فعال کړئ.\n۲) Firestore Database جوړ کړئ (production mode).\n۳) Firestore → Rules ته لاړ شئ، لاندې Rules پېسټ کړئ او Publish کېکاږئ.\n۴) په اپ کې firebaseConfig پېسټ کړئ.\n۵) اکاونټ جوړ کړئ، بیا ملګری هم اکاونټ جوړ کړي؛ د هغه په ایمیل/UID چټ پیل کړئ.\n\nیادونه: عکس/فایل لېږل او رښتینی غږیز/ویډیويي زنګ په بل نسخه کې راځي.",
                "تنظیم گام‌به‌گام:\n\n۱) در Firebase Console از Authentication → Sign-in method، ‏Email/Password را فعال کنید.\n۲) Firestore Database بسازید (production mode).\n۳) به Firestore → Rules بروید، Rules زیر را پیست و Publish کنید.\n۴) در اپ firebaseConfig را پیست کنید.\n۵) حساب بسازید؛ دوست‌تان هم حساب بسازد و با ایمیل/UID او چت را شروع کنید.\n\nتوجه: ارسال عکس/فایل و تماس صوتی/تصویری واقعی در نسخه بعدی می‌آید.",
                "Step-by-step setup:\n\n1) In Firebase Console: Authentication → Sign-in method → enable Email/Password.\n2) Create Firestore Database (production mode).\n3) Go to Firestore → Rules, paste the rules below, tap Publish.\n4) Paste firebaseConfig in the app.\n5) Create your account; your friend creates one too, then start a chat with their email/UID.\n\nNote: photo/file sending and real voice/video calls come in a later version.");
        // auth
        put("login", "ننوتل", "ورود", "Log in");
        put("signup", "اکاونټ جوړول", "ساخت حساب", "Create account");
        put("name_hint", "ستاسو نوم", "نام شما", "Your name");
        put("email_hint", "ایمیل", "ایمیل", "Email");
        put("password_hint", "پاسورډ (لږ تر لږه ۶ توري)", "رمز عبور (حداقل ۶ حرف)", "Password (at least 6 characters)");
        put("have_account", "اکاونټ لرئ؟ ننوځئ", "حساب دارید؟ وارد شوید", "Already have an account? Log in");
        put("no_account", "اکاونټ نه لرئ؟ جوړ یې کړئ", "حساب ندارید؟ بسازید", "No account? Create one");
        put("welcome", "ښه راغلاست 👋", "خوش آمدید 👋", "Welcome 👋");
        put("sign_out", "وتل", "خروج", "Sign out");
        put("sign_out_q", "له اکاونټه ووځئ؟", "از حساب خارج شوید؟", "Sign out of your account?");
        put("cancel", "لغوه", "لغو", "Cancel");
        put("yes", "هو", "بلی", "Yes");
        // new chat / group
        put("new_chat_title", "نوی چټ پیل کړئ", "شروع چت جدید", "Start a new chat");
        put("new_chat_body",
                "د ملګري ایمیل یا UID ولیکئ. ملګری باید لومړی په همدې اپ کې اکاونټ جوړ کړی وي.",
                "ایمیل یا UID دوست را بنویسید. دوست باید اول در همین اپ حساب ساخته باشد.",
                "Enter your friend's email or UID. Your friend must first create an account in this app.");
        put("friend_hint", "د ملګري ایمیل یا UID", "ایمیل یا UID دوست", "Friend's email or UID");
        put("start_chat", "چټ پیل کړئ", "شروع چت", "Start chat");
        put("new_group_title", "نوی ګروپ جوړ کړئ", "ساخت گروه جدید", "Create a new group");
        put("group_name_hint", "د ګروپ نوم", "نام گروه", "Group name");
        put("group_members_hint", "د غړو ایمیلونه/UIDs (په کاما جلا کړئ)",
                "ایمیل/UID اعضا (با کاما جدا کنید)", "Member emails/UIDs (separate with commas)");
        put("create_group", "ګروپ جوړ کړئ", "ساخت گروه", "Create group");
        put("err_user_not_found",
                "دا کارن ونه موندل شو. ډاډ ترلاسه کړئ چې ملګري په اپ کې اکاونټ جوړ کړی او ایمیل/UID سم دی.",
                "این کاربر یافت نشد. مطمئن شوید دوست در اپ حساب ساخته و ایمیل/UID درست است.",
                "User not found. Make sure your friend created an account in the app and the email/UID is correct.");
        put("err_self_chat", "له ځان سره چټ نه کېږي.", "با خودتان چت نمی‌شود.", "You cannot chat with yourself.");
        put("err_group_members", "لږ تر لږه یو غړی ولیکئ او د ګروپ نوم ورکړئ.",
                "حداقل یک عضو بنویسید و نام گروه را بدهید.",
                "Enter at least one member and give the group a name.");
        // status
        put("status_title", "سټېټس", "وضعیت", "Status");
        put("status_hint", "خپل سټېټس ولیکئ…", "وضعیت خود را بنویسید…", "Write your status…");
        put("post_status", "سټېټس خپور کړئ", "نشر وضعیت", "Post status");
        put("no_status", "لا سټېټس نشته.", "هنوز وضعیتی نیست.", "No statuses yet.");
        put("delete", "ړنګول", "حذف", "Delete");
        put("delete_status_q", "خپل سټېټس ړنګ کړئ؟", "وضعیت خود را حذف کنید؟", "Delete your status?");
        // calls
        put("calls_title", "زنګونه", "تماس‌ها", "Calls");
        put("calls_body",
                "رښتینی غږیز او ویډیويي زنګ (WebRTC) په بل نسخه کې راځي؛ اوس جعلي زنګ نه ښیو.\n\nاوس کولای شئ ملګري ته «د زنګ غوښتنه» پیغام ولېږئ:",
                "تماس صوتی و تصویری واقعی (WebRTC) در نسخه بعدی می‌آید؛ حالا تماس جعلی نشان نمی‌دهیم.\n\nحالا می‌توانید به دوست «درخواست تماس» بفرستید:",
                "Real voice/video calls (WebRTC) come in a later version; we don't fake calls now.\n\nFor now you can send a call-request message to a friend:");
        put("call_request", "📞 د زنګ غوښتنه", "📞 درخواست تماس", "📞 Call request");
        put("call_request_q", "دې چټ ته د زنګ غوښتنه ولېږل شي؟",
                "به این چت درخواست تماس ارسال شود؟", "Send a call request to this chat?");
        put("no_calls_chats", "لومړی یو چټ جوړ کړئ، بیا د زنګ غوښتنه لېږلای شئ.",
                "اول یک چت بسازید، بعد درخواست تماس فرستاده می‌توانید.",
                "Create a chat first, then you can send a call request.");
        put("go_chats", "چټونو ته لاړ شئ", "رفتن به چت‌ها", "Go to chats");
        // profile / settings
        put("profile_title", "پروفایل او تنظیمات", "پروفایل و تنظیمات", "Profile & settings");
        put("about_hint", "زما په اړه (About)", "درباره من (About)", "About me");
        put("save_profile", "پروفایل خوندي کړئ", "ذخیره پروفایل", "Save profile");
        put("my_uid", "زما UID (ملګرو ته یې ورکړئ)", "UID من (به دوستان بدهید)", "My UID (share with friends)");
        put("copy_uid", "UID کاپي کړئ", "کاپی UID", "Copy UID");
        put("copy_email", "ایمیل کاپي کړئ", "کاپی ایمیل", "Copy email");
        put("language", "ژبه", "زبان", "Language");
        put("theme", "بڼه", "ظاهر", "Theme");
        put("theme_light", "☀️ روښانه", "☀️ روشن", "☀️ Light");
        put("theme_dark", "🌙 تیاره", "🌙 تاریک", "🌙 Dark");
        put("version", "نسخه 1.0", "نسخه 1.0", "Version 1.0");
        put("not_signed_in", "لا ننوتي نه یاست.", "هنوز وارد نشده‌اید.", "You are not signed in yet.");
        put("emoji", "😊", "😊", "😊");
        // errors
        put("err_rules",
                "اجازه نشته. په Firebase کې Firestore Rules خپاره (Publish) کړئ او بیا هڅه وکړئ. Rules په «لارښود او Rules» کې دي.",
                "اجازه نیست. در Firebase، ‏Firestore Rules را Publish کنید و دوباره کوشش کنید. Rules در «راهنما و Rules» است.",
                "Permission denied. Publish the Firestore Rules in Firebase, then try again. The rules are in Guide & Rules.");
        put("err_email_exists", "دا ایمیل لا له مخکې ثبت دی. ننوځئ.",
                "این ایمیل قبلاً ثبت است. وارد شوید.", "This email is already registered. Log in instead.");
        put("err_bad_login", "ایمیل یا پاسورډ سم نه دی.", "ایمیل یا رمز عبور درست نیست.",
                "Email or password is incorrect.");
        put("err_weak_password", "پاسورډ کمزوری دی؛ لږ تر لږه ۶ توري ولیکئ.",
                "رمز عبور ضعیف است؛ حداقل ۶ حرف بنویسید.", "Password is too weak; use at least 6 characters.");
        put("err_bad_email", "ایمیل سم نه دی.", "ایمیل درست نیست.", "That email is not valid.");
        put("err_auth_disabled",
                "په Firebase کې Email/Password فعال نه دی. Authentication → Sign-in method کې یې فعال کړئ.",
                "در Firebase، ‏Email/Password فعال نیست. در Authentication → Sign-in method فعالش کنید.",
                "Email/Password is not enabled in Firebase. Enable it in Authentication → Sign-in method.");
        put("err_bad_config", "Config سم نه دی. سم firebaseConfig بیا پېسټ کړئ.",
                "Config درست نیست. firebaseConfig درست را دوباره پیست کنید.",
                "The config is invalid. Paste the correct firebaseConfig again.");
        put("err_too_many", "ډېرې هڅې شوې. لږ وخت وروسته بیا هڅه وکړئ.",
                "کوشش زیاد شد. کمی بعد دوباره کوشش کنید.", "Too many attempts. Try again a little later.");
        put("err_user_disabled", "دا اکاونټ بند شوی دی.", "این حساب بسته شده است.", "This account is disabled.");
        put("err_session", "ناسته ختمه شوه. بیا ننوځئ.", "نشست تمام شد. دوباره وارد شوید.",
                "Session expired. Please log in again.");
        put("err_not_found", "ونه موندل شو. Config او Rules وګورئ.",
                "یافت نشد. Config و Rules را بررسی کنید.", "Not found. Check the config and rules.");
        put("err_server", "د سرور تېروتنه. وروسته بیا هڅه وکړئ.", "خطای سرور. بعداً کوشش کنید.",
                "Server error. Try again later.");
        put("err_offline", "انټرنېټ نشته یا ورو دی. اړیکه وګورئ او بیا هڅه وکړئ.",
                "انترنت نیست یا کند است. اتصال را بررسی و دوباره کوشش کنید.",
                "No internet or it is slow. Check your connection and try again.");
        put("err_generic", "یوه تېروتنه وشوه. بیا هڅه وکړئ.", "خطایی رخ داد. دوباره کوشش کنید.",
                "Something went wrong. Please try again.");
        put("err_fill_fields", "ټولې خانې ډکې کړئ.", "همه خانه‌ها را پر کنید.", "Fill in all fields.");
        put("err_message_empty", "پیغام خالي دی.", "پیام خالی است.", "The message is empty.");
    }

    public static String t(String lang, String key) {
        String[] v = S.get(key);
        if (v == null) return key;
        if (FA.equals(lang)) return v[1];
        if (EN.equals(lang)) return v[2];
        return v[0];
    }

    public static boolean isRtl(String lang) { return !EN.equals(lang); }
    public static Set<String> keys() { return S.keySet(); }
    public static String[] raw(String key) { return S.get(key); }
}
