# HAAND CHAT — Android v2.2

Original WhatsApp-style chat app (not a WhatsApp clone; no WhatsApp assets).
Package `com.noorani.haandchat`, versionCode 4 / versionName 2.2, Android 7+
(minSdk 24), Pashto (default RTL) / Dari (RTL) / English (LTR), light/dark
themes, both persisted. Same package + signing key as v1.0, so v2 installs
over v1 keeping config, session and data.

## What works

- Bottom tabs: Chats, Status, Calls, Profile/Settings. Search, unread badges,
  empty states, chat bubbles, emoji insert. **No fake users/messages/statuses/
  calls** — every list comes from Firestore.
- Real online path through the **user's own Firebase project** (free Spark
  plan, no Blaze), no `google-services.json` needed. v2.2 opens
  **pre-connected**: build.sh embeds the client config from a local,
  gitignored `private-default-config.json` into the APK (generated under
  `build/`), so nobody pastes anything — install and create an account.
  Committed source contains only an empty `DefaultConfig` placeholder; a
  public clone shows the paste/setup screen instead. A saved config from an
  earlier version still wins, and Profile → Change Firebase config can paste
  a different config or restore the default.
- Email/password OR mobile-number/password sign-up & login (Firebase Auth
  REST; phone accounts use a synthetic email identity, no SMS code is sent
  and the number is the username), profile + presence (online/last-seen),
  private chat by email/mobile number/UID, group chats, text messages
  (Firestore REST + polling), **photo messages** (compressed ≤500KB, base64 in
  Firestore, tap to enlarge), **voice messages** (AAC ≤60s, play/pause),
  **small file messages** (≤500KB, save to Downloads), typing indicator,
  delivered/read ticks (✓/✓✓), unread counts, text status, copy UID/email/number.
- **Real 1-to-1 voice AND video calls**: WebView + WebRTC
  (`assets/call.html`, getUserMedia, RTCPeerConnection, Google/Cloudflare
  STUN) with Firestore signaling (`calls/{id}` offer/answer/status +
  `calls/{id}/ice`). Incoming-call screen with ringtone/vibration while the
  app is open, accept/reject/end, mute, camera on/off, speaker toggle, call
  timer, outgoing/incoming/missed call history. Call buttons in the private
  chat header and the Calls tab. Group calls are labelled as a later version
  in-app (not faked).
- **Notifications while the app is alive**: foreground polling service for
  new messages and incoming calls. True push when the app is killed needs
  FCM + a server (Blaze) and is **not** in v2 — labelled in-app.
- Errors in simple Pashto/Dari/English. Passwords never stored/logged; tokens
  in app-private storage; refresh on 401. No Firebase config/keys embedded.

## Firebase setup (once; v2 rules must be published)

1. Firebase Console → Authentication → Sign-in method → enable **Email/Password**.
2. Create **Firestore Database** (production mode).
3. Firestore → **Rules**: paste [`firestore.rules`](firestore.rules), Publish.
   **v2 needs the new rules** (media, readBy, typing/readAt, calls/ICE);
   the same rules are copyable inside the app (Guide & Rules).
4. In the app, paste the Web app's `firebaseConfig`. It stays on that phone.
5. Create an account; a friend creates one too; chat/call by email/mobile number/UID.
   Both phones need the app open (or backgrounded, not killed) for calls.

## Firestore schema

| Path | Fields |
|---|---|
| `users/{uid}` | `uid, email, emailLower, phone, name, about, online, lastSeen, createdAt, updatedAt` |
| `chats/{chatId}` | `type (private\|group), title, members[], memberTitles{uid:name}, createdBy, createdAt, updatedAt, lastMessage, lastSenderId, lastAt, typing{uid:ts}, readAt{uid:ts}` |
| `chats/{chatId}/messages/{id}` | `senderId, senderName, text, type (text\|call_request\|image\|voice\|file), data (base64, media), mime, size, durationSec, readBy[], createdAt` |
| `statuses/{id}` | `uid, name, text, createdAt` |
| `calls/{callId}` | `callerId, callerName, calleeId, calleeName, type (voice\|video), status (ringing\|accepted\|rejected\|ended\|missed), offer, answer, createdAt, updatedAt, endedAt, durationSec` |
| `calls/{callId}/ice/{id}` | `from, candidate, createdAt` |

Timestamps are epoch millis. Private chat id: `dm_<uidA>_<uidB>` (sorted).
Rules: profiles readable by signed-in users (email/number/UID lookup), owner-write;
chats/messages members-only, member list immutable; message update is
readBy-only (text/data/sender immutable); media data ≤700,000 base64 chars;
calls/ICE participants-only, caller/callee/type immutable.

## Build & test

```bash
bash tests/run-tests.sh   # JVM tests (774 checks): config, codec, media, presence/read, calls, SDP/ICE, L
node --check <(sed -n '/<script>/,/<\/script>/p' assets/call.html)  # call page JS
bash build.sh [out.apk]   # manual aapt2/javac/d8/zipalign/apksigner, no Gradle
```

Requires JDK 17 + Android SDK `platforms/android-34` + `build-tools/34.0.0`
(falls back to `~/workspace/android-hesab/toolchain`). Keystore in `keystore/`
(gitignored — keep for updates, never commit or ship it).

## Limits (v2.0)

- **Not tested on a real phone** in this environment; calls/media/
  notifications are not end-to-end proven until two phones/accounts test
  with firebaseConfig pasted and the v2 rules published.
- No TURN server (free plan): calls use STUN only, so some networks
  (strict NAT/mobile data) may fail to connect. Same-Wi-Fi usually works.
- Photo/file ≤500KB and voice ≤60s (Firestore 1MiB document limit, base64).
  No Firebase Storage (Blaze) in v2.
- No push when the app is killed (needs FCM + server/Blaze); no group calls.
- History loads newest 100 messages/chat, 100 statuses, 50+50 call log rows.
- Profiles (name/email/about/presence) readable by signed-in users of the
  same Firebase project — needed for email/number/UID lookup.

## GitHub

Source lives in the user's repo `Hand_chat-androad` (text files; PNG icons,
keystore and build outputs excluded — icons regenerate via `tools/make_icon.py`).
