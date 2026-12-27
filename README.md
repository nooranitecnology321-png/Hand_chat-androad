# HAAND CHAT — Android v1.0

Original WhatsApp-style chat app (not a WhatsApp clone; no WhatsApp assets).
Package `com.noorani.haandchat`, Android 7+ (minSdk 24), Pashto (default RTL) /
Dari (RTL) / English (LTR), light/dark themes, both persisted.

## What works

- Bottom tabs: Chats, Status, Calls, Profile/Settings. Search, empty states,
  chat bubbles, emoji insert. **No fake users/messages/statuses** — every list
  comes from Firestore.
- Real online path through the **user's own Firebase project**, no
  `google-services.json` needed at build time: the user pastes `firebaseConfig`
  in the app on their phone (stored only in app-private storage).
- Email/password sign-up & login (Firebase Auth REST), profile in Firestore,
  start a private chat by the other user's email or UID, group chats with
  member emails/UIDs, send/receive text messages (Firestore REST + polling:
  5s in an open chat, 15s chat list, 20s status), text status post/list/delete
  own, profile name/about edit, copy UID/email.
- Calls tab does **not** fake calls: real voice/video (WebRTC/signaling) is a
  later version. It sends a real "call request" message to a chosen chat.
- Errors in simple Pashto/Dari/English (config missing/invalid, rules not
  published, user not found, offline, bad login, …).
- Passwords are never stored or logged; tokens live in app-private storage;
  token refresh on 401. No real Firebase config/keys are embedded.

## Firebase setup (user, once)

1. Firebase Console → Authentication → Sign-in method → enable **Email/Password**.
2. Create **Firestore Database** (production mode).
3. Firestore → **Rules**: paste [`firestore.rules`](firestore.rules), Publish.
   (The same rules are copyable inside the app: Guide & Rules.)
4. In the app, paste the Web app's `firebaseConfig` (Project settings →
   Your apps → Web app). It stays on that phone.
5. Create an account; a friend creates one too; start a chat by email/UID.

## Firestore schema

| Path | Fields |
|---|---|
| `users/{uid}` | `uid, email, emailLower, name, about, createdAt, updatedAt` |
| `chats/{chatId}` | `type (private\|group), title, members[], memberTitles{uid:name}, createdBy, createdAt, updatedAt, lastMessage, lastSenderId, lastAt` |
| `chats/{chatId}/messages/{id}` | `senderId, senderName, text, type (text\|call_request), createdAt` |
| `statuses/{id}` | `uid, name, text, createdAt` |

Timestamps are epoch millis (`integerValue`). Private chat id is deterministic:
`dm_<uidA>_<uidB>` (sorted). Rules: profiles readable by signed-in users (so
friends can be found by email/UID), writable only by owner; chats/messages
members-only; member list immutable after creation; status delete owner-only.

## Build & test

```bash
bash tests/run-tests.sh   # JVM tests: config parser, chat ids, Firestore codec, L, errors
bash build.sh [out.apk]   # manual aapt2/javac/d8/zipalign/apksigner pipeline, no Gradle
```

Requires JDK 17 + Android SDK `platforms/android-34` + `build-tools/34.0.0`
(falls back to `~/workspace/android-hesab/toolchain`). Signing keystore is
generated once into `keystore/` (gitignored — keep it for updates, never commit
or ship it).

## Limits (v1.0)

- Not end-to-end proven with two real accounts until the user's Firebase
  config + published rules + a second account are used on phones.
- No photo/file/voice messages, no push notifications, no real voice/video
  calls yet (WebRTC + signaling + FCM are the next version).
- Message history loads the newest 200 messages per chat; status newest 100.
- Profiles (name/email/about) are readable by any signed-in user of the same
  Firebase project — needed for email/UID lookup in v1.

## GitHub

Ready to push to a new **private** repo named `haand-chat-android`
(the GitHub App cannot create repos — create it in GitHub first, then push
this folder; `.gitignore` excludes keystore/build/APK/config).
