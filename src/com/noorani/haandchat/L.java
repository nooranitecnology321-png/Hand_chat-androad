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
        put("no_chats", "لا چټ نشته.\n«نوی چټ» کېکاږئ او د ملګري ایمیل، موبایل نمبر یا UID ولیکئ.",
                "هنوز چتی نیست.\n«چت جدید» را بزنید و ایمیل، شماره موبایل یا UID دوست را بنویسید.",
                "No chats yet.\nTap New chat and enter your friend's email, mobile number or UID.");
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
        put("setup_title", "Firebase نښلول (پرمختللی)", "اتصال Firebase (پیشرفته)", "Firebase connection (advanced)");
        put("setup_body",
                "دا اپ لا له مخکې له Firebase سره وصل دی؛ هېڅ شی پېسټ کولو ته اړتیا نشته. یوازې اکاونټ جوړ کړئ.\n\nدا پاڼه یوازې هغه وخت وکاروئ چې غواړئ بلې Firebase پروژې ته لاړ شئ: نوی firebaseConfig پېسټ کړئ او «خوندي کول» کېکاږئ، یا «اصلي نښلول بېرته راوړئ» کېکاږئ.",
                "این اپ از قبل به Firebase وصل است؛ نیازی به پیست کردن چیزی نیست. فقط حساب بسازید.\n\nاین صفحه را فقط وقتی استفاده کنید که می‌خواهید به پروژه Firebase دیگری بروید: firebaseConfig جدید را پیست و «ذخیره» را بزنید، یا «بازگرداندن اتصال اصلی» را بزنید.",
                "This app is already connected to Firebase; there is nothing to paste. Just create your account.\n\nUse this page only if you want to move to a different Firebase project: paste a new firebaseConfig and tap Save, or tap Restore default connection.");
        put("restore_default", "اصلي نښلول بېرته راوړئ", "بازگرداندن اتصال اصلی", "Restore default connection");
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
                "دا اپ لا له مخکې له Firebase سره وصل دی. یوازې دا وکړئ:\n\n۱) اکاونټ جوړ کړئ: نوم او پاسورډ (لږ تر لږه ۶ توري) له ایمیل یا موبایل نمبر سره. د موبایل نمبر لپاره SMS کوډ نه راځي؛ نمبر مو کارن نوم دی، پاسورډ مه هېروئ.\n۲) ملګری دې هم همدا اپ نصب کړي او خپل اکاونټ جوړ کړي.\n۳) «نوی چټ» کې د ملګري ایمیل/نمبر/UID ولیکئ؛ چټ، ګروپ، عکس، غږیز پیغام او زنګ وازموېئ.\n\nیادونه: د پروژې خاوند لپاره لاندې Rules دي؛ لا خپاره شوي دي، بیا یې خپرولو ته اړتیا نشته.",
                "این اپ از قبل به Firebase وصل است. فقط این کارها را بکنید:\n\n۱) حساب بسازید: نام و رمز عبور (حداقل ۶ حرف) با ایمیل یا شماره موبایل. برای شماره موبایل کد SMS نمی‌آید؛ شماره نام کاربری شماست، رمز را فراموش نکنید.\n۲) دوست‌تان هم همین اپ را نصب کند و حساب خودش را بسازد.\n۳) در «چت جدید» ایمیل/شماره/UID دوست را بنویسید؛ چت، گروه، عکس، پیام صوتی و تماس را آزمایش کنید.\n\nتوجه: Rules زیر برای صاحب پروژه است؛ قبلاً نشر شده و نیازی به نشر دوباره نیست.",
                "This app is already connected to Firebase. Just do this:\n\n1) Create your account: name and password (at least 6 characters) with an email or a mobile number. No SMS code is sent for a mobile number; the number is your username, do not forget the password.\n2) Your friend installs the same app and creates their own account.\n3) In New chat, enter their email/number/UID; test chat, groups, photos, voice messages and calls.\n\nNote: the Rules below are for the project owner; they are already published and do not need publishing again.");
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
                "د ملګري ایمیل، موبایل نمبر یا UID ولیکئ. ملګری باید لومړی په همدې اپ کې اکاونټ جوړ کړی وي.",
                "ایمیل، شماره موبایل یا UID دوست را بنویسید. دوست باید اول در همین اپ حساب ساخته باشد.",
                "Enter your friend's email, mobile number or UID. Your friend must first create an account in this app.");
        put("friend_hint", "د ملګري ایمیل / موبایل نمبر / UID", "ایمیل / شماره موبایل / UID دوست", "Friend's email / mobile / UID");
        put("start_chat", "چټ پیل کړئ", "شروع چت", "Start chat");
        put("new_group_title", "نوی ګروپ جوړ کړئ", "ساخت گروه جدید", "Create a new group");
        put("group_name_hint", "د ګروپ نوم", "نام گروه", "Group name");
        put("group_members_hint", "د غړو ایمیل/نمبر/UID (په کاما جلا کړئ)",
                "ایمیل/شماره/UID اعضا (با کاما جدا کنید)", "Member emails/numbers/UIDs (separate with commas)");
        put("create_group", "ګروپ جوړ کړئ", "ساخت گروه", "Create group");
        put("err_user_not_found",
                "دا کارن ونه موندل شو. ډاډ ترلاسه کړئ چې ملګري په اپ کې اکاونټ جوړ کړی او ایمیل/نمبر/UID سم دی.",
                "این کاربر یافت نشد. مطمئن شوید دوست در اپ حساب ساخته و ایمیل/شماره/UID درست است.",
                "User not found. Make sure your friend created an account in the app and the email/number/UID is correct.");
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
                "ملګري ته غږیز یا ویډیويي زنګ ووهئ. دواړه موبایلونه باید اپ خلاص ولري او انټرنېټ ولري. د ګروپ زنګ په بل نسخه کې راځي.",
                "به دوست تماس صوتی یا تصویری بگیرید. هر دو موبایل باید اپ را باز و انترنت داشته باشند. تماس گروهی در نسخه بعدی می‌آید.",
                "Call a friend with voice or video. Both phones need the app open and internet. Group calls come in a later version.");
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
        put("version", "نسخه 2.2", "نسخه 2.2", "Version 2.2");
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

        // ---- v2: calls ----
        put("voice_call", "غږیز زنګ", "تماس صوتی", "Voice call");
        put("video_call", "ویډیويي زنګ", "تماس تصویری", "Video call");
        put("calling", "زنګ وهل کېږي…", "در حال تماس…", "Calling…");
        put("ringing", "زنګ راځي…", "تماس ورودی…", "Incoming call…");
        put("incoming_voice", "غږیز زنګ راځي", "تماس صوتی ورودی", "Incoming voice call");
        put("incoming_video", "ویډیويي زنګ راځي", "تماس تصویری ورودی", "Incoming video call");
        put("accept", "منل", "قبول", "Accept");
        put("reject", "ردول", "رد", "Reject");
        put("end_call", "زنګ ختمول", "پایان تماس", "End call");
        put("mute", "غږ بندول", "بی‌صدا", "Mute");
        put("unmute", "غږ خلاصول", "با صدا", "Unmute");
        put("camera_off", "کمره بندول", "بستن دوربین", "Camera off");
        put("camera_on", "کمره خلاصول", "باز کردن دوربین", "Camera on");
        put("speaker", "لوډسپیکر", "بلندگو", "Speaker");
        put("connected", "ونښلول شو", "وصل شد", "Connected");
        put("connecting", "نښلول کېږي…", "در حال وصل شدن…", "Connecting…");
        put("call_ended", "زنګ ختم شو", "تماس تمام شد", "Call ended");
        put("call_rejected", "زنګ رد شو", "تماس رد شد", "Call rejected");
        put("call_missed", "زنګ له لاسه وتلی", "تماس از دست رفته", "Missed call");
        put("call_outgoing", "وتلی زنګ", "تماس خروجی", "Outgoing call");
        put("call_incoming", "راغلی زنګ", "تماس ورودی", "Incoming call");
        put("call_log", "د زنګونو تاریخ", "تاریخچه تماس‌ها", "Call history");
        put("no_call_log", "لا زنګ نشته.", "هنوز تماسی نیست.", "No calls yet.");
        put("call_friend", "ملګري ته زنګ ووهئ", "تماس به دوست", "Call a friend");
        put("group_call_later", "د ګروپ زنګ په بل نسخه کې راځي.",
                "تماس گروهی در نسخه بعدی می‌آید.", "Group calls come in a later version.");
        put("err_call_perm",
                "د زنګ لپاره د مایک/کمرې اجازه پکار ده. اجازه ورکړئ او بیا هڅه وکړئ.",
                "برای تماس اجازه میکروفون/دوربین لازم است. اجازه بدهید و دوباره کوشش کنید.",
                "Calls need microphone/camera permission. Allow it and try again.");
        put("err_call_failed",
                "زنګ ونښلول نه شو. انټرنېټ وګورئ؛ په ځینو شبکو کې زنګ نه نښلي.",
                "تماس وصل نشد. انترنت را بررسی کنید؛ در بعضی شبکه‌ها تماس وصل نمی‌شود.",
                "The call could not connect. Check internet; on some networks calls cannot connect.");
        put("err_call_busy", "تاسو لا په بل زنګ کې یاست.", "شما در تماس دیگری هستید.",
                "You are already in another call.");
        // ---- v2: media ----
        put("attach", "نښلول", "پیوست", "Attach");
        put("send_photo", "🖼️ عکس ولېږئ", "🖼️ ارسال عکس", "🖼️ Send photo");
        put("send_file", "📎 فایل ولېږئ", "📎 ارسال فایل", "📎 Send file");
        put("voice_msg", "غږیز پیغام", "پیام صوتی", "Voice message");
        put("record_start", "🎤 غږ ثبت کړئ", "🎤 ضبط صدا", "🎤 Record voice");
        put("record_stop", "⏹️ ثبت ختم او ولېږئ", "⏹️ پایان و ارسال", "⏹️ Stop and send");
        put("recording", "ثبتېږي…", "در حال ضبط…", "Recording…");
        put("play", "▶️ غږول", "▶️ پخش", "▶️ Play");
        put("pause", "⏸️ درول", "⏸️ توقف", "⏸️ Pause");
        put("photo", "عکس", "عکس", "Photo");
        put("file", "فایل", "فایل", "File");
        put("preview_photo", "🖼️ عکس", "🖼️ عکس", "🖼️ Photo");
        put("preview_voice", "🎤 غږیز پیغام", "🎤 پیام صوتی", "🎤 Voice message");
        put("preview_file", "📎 فایل", "📎 فایل", "📎 File");
        put("preview_call_request", "📞 د زنګ غوښتنه", "📞 درخواست تماس", "📞 Call request");
        put("err_too_big",
                "دا ډېر لوی دی. عکس/فایل باید له 500KB کوچنی وي او غږیز پیغام تر ۶۰ ثانیو.",
                "این خیلی بزرگ است. عکس/فایل باید کمتر از 500KB و پیام صوتی تا ۶۰ ثانیه باشد.",
                "That is too big. Photos/files must be under 500KB and voice messages up to 60 seconds.");
        put("err_media", "دا عکس/فایل ونه لوستل شو. بل وټاکئ.",
                "این عکس/فایل خوانده نشد. دیگری را انتخاب کنید.",
                "That photo/file could not be read. Choose another.");
        put("err_mic_perm", "د غږیز پیغام لپاره د مایک اجازه پکار ده.",
                "برای پیام صوتی اجازه میکروفون لازم است.",
                "Voice messages need microphone permission.");
        // ---- v2: presence / typing / notifications ----
        put("online", "آنلاین", "آنلاین", "Online");
        put("last_seen", "وروستی لیدل", "آخرین بازدید", "Last seen");
        put("typing", "لیکل کوي…", "در حال نوشتن…", "Typing…");
        put("new_message_notif", "نوی پیغام", "پیام جدید", "New message");
        put("notif_online", "HAAND CHAT آنلاین دی", "HAAND CHAT آنلاین است", "HAAND CHAT is online");
        // ---- v2.2: mobile-number account (no SMS) + clearer errors ----
        put("auth_by_email", "📧 په ایمیل", "📧 با ایمیل", "📧 Email");
        put("auth_by_phone", "📱 په موبایل نمبر", "📱 با شماره موبایل", "📱 Mobile number");
        put("phone_hint", "موبایل نمبر (لکه 0701234567)", "شماره موبایل (مثل 0701234567)",
                "Mobile number (e.g. 0701234567)");
        put("phone_note",
                "د موبایل نمبر لپاره SMS کوډ نه راځي. نمبر مو کارن نوم دی؛ پاسورډ په یاد ولرئ، ځکه د بېرته ترلاسه کولو لار نشته.",
                "برای شماره موبایل کد SMS نمی‌آید. شماره نام کاربری شماست؛ رمز عبور را به یاد داشته باشید، چون راه بازیابی نیست.",
                "No SMS code is sent for a mobile number. The number is your username; remember your password, there is no recovery.");
        put("err_bad_phone",
                "موبایل نمبر سم نه دی. سم نمبر ولیکئ، لکه 0701234567 یا +93701234567.",
                "شماره موبایل درست نیست. شماره درست بنویسید، مثل 0701234567 یا +93701234567.",
                "That mobile number is not valid. Enter a correct number, e.g. 0701234567 or +93701234567.");
        put("err_phone_exists",
                "دا موبایل نمبر لا له مخکې ثبت دی. په همدې نمبر او پاسورډ ننوځئ.",
                "این شماره موبایل قبلاً ثبت است. با همین شماره و رمز عبور وارد شوید.",
                "This mobile number is already registered. Log in with the same number and password.");
        put("err_bad_login_phone",
                "موبایل نمبر یا پاسورډ سم نه دی. که اکاونټ نه لرئ، لومړی یې جوړ کړئ.",
                "شماره موبایل یا رمز عبور درست نیست. اگر حساب ندارید، اول بسازید.",
                "Mobile number or password is incorrect. If you have no account, create one first.");
        put("err_bad_login_signup_hint",
                "ایمیل یا پاسورډ سم نه دی. که اکاونټ نه لرئ، «اکاونټ جوړول» کېکاږئ.",
                "ایمیل یا رمز عبور درست نیست. اگر حساب ندارید، «ساخت حساب» را بزنید.",
                "Email or password is incorrect. If you have no account, tap Create account.");
        put("err_profile_save",
                "اکاونټ جوړ شو، خو پروفایل خوندي نه شو. انټرنېټ وګورئ؛ په پروفایل کې بیا خوندي کړئ.",
                "حساب ساخته شد، اما پروفایل ذخیره نشد. انترنت را بررسی کنید؛ در پروفایل دوباره ذخیره کنید.",
                "Account created, but the profile could not be saved. Check internet and save again in Profile.");
        put("show_password", "پاسورډ ښکاره کول", "نشان دادن رمز", "Show password");
        put("hide_password", "پاسورډ پټول", "پنهان کردن رمز", "Hide password");
        put("my_phone", "زما موبایل نمبر (ملګري پرې موندلای شي)",
                "شماره موبایل من (دوستان با آن پیدایم می‌کنند)",
                "My mobile number (friends can find me by it)");
        put("copy_phone", "نمبر کاپي کړئ", "کاپی شماره", "Copy number");
        put("phone_optional_hint", "موبایل نمبر (اختیاري، لکه 0701234567)",
                "شماره موبایل (اختیاری، مثل 0701234567)",
                "Mobile number (optional, e.g. 0701234567)");
        put("notif_note",
                "خبرتیاوې هغه وخت راځي چې اپ خلاص یا په شا کې چلېږي. که اپ په بشپړ ډول بند شي، خبرتیا نه راځي.",
                "اعلان‌ها وقتی می‌آیند که اپ باز یا در پس‌زمینه در حال اجرا باشد. اگر اپ کاملاً بسته شود، اعلان نمی‌آید.",
                "Notifications arrive while the app is open or running in the background. If the app is fully closed, no notification arrives.");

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
