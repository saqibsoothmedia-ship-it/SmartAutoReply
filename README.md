# Smart Auto Reply – WhatsApp Assistant

An Android app that sends your own WhatsApp auto-reply while you're praying, busy, sleeping, driving or unavailable. It uses only standard Android APIs: no WhatsApp modification, no WhatsApp Web, no reverse engineering.

Kotlin · Jetpack Compose · Material 3 · Room · DataStore · NotificationListenerService · AlarmManager

---

## Features

| Area | What it does |
|---|---|
| Modes | 🕌 Namaz, 💼 Busy, 😴 Sleep, 🚗 Driving, 🔕 DND, ✈️ Custom (renameable). Each has an ON/OFF switch, its own message, an optional weekly schedule and a live status ("On · Zuhr · until 12:49"). |
| One mode at a time | The default. When a schedule or prayer time takes over, the mode that was on before comes back afterwards. You can allow several modes at once in Settings; the highest-priority message is then used. |
| Message editor | Urdu, Roman Urdu or English. One-tap templates, restore default, a live WhatsApp-style preview, and `{name}` / `{until}` placeholders. |
| Namaz schedule | Prayer times are calculated on the phone from your GPS location or from coordinates you type in. Five methods (Karachi is the default) and Hanafi/Shafi Asr. Each prayer has its own on/off switch, start offset (e.g. Jamaat time) and duration, plus a separate Jumu'ah duration. |
| Smart rules | One reply per chat per cooldown (5 min to 24 h). Reply to everyone or only selected contacts. Excluded contacts. Groups on/off. Working hours. Auto-off for modes you switch on by hand. |
| Emergency contacts | They never get an auto-reply. Instead you get a high-priority alert when they message or call. |
| Calls | Incoming and missed WhatsApp calls are recorded. You get a missed-call alert, and an auto-reply is sent only if WhatsApp's notification really offers a reply box (see Limitations). |
| Notifications | Mode on/off alerts, an ongoing status notification with a **Turn off** button, an optional per-reply notification, emergency alerts. |
| UI | Material 3, light/dark/system theme, WhatsApp-green accents, animated mode cards, English + اردو (RTL) with an in-app language switch. |
| Activity log | Who got a reply, who was skipped and why. Message text is never stored. |

## How the auto-reply works

1. You grant **Notification access** (Android Settings).
2. When a WhatsApp or WhatsApp Business notification arrives, `AutoReplyNotificationListener` reads it with Android's public notification APIs (`MessagingStyle`, extras, actions). Notifications from every other app are ignored right away.
3. `ReplyEngine` checks: is a mode active? Is this an emergency, excluded, selected or group chat? Is it within working hours? Is the chat still in its cooldown?
4. If a reply is due, `RemoteInputSender` fills the notification's own **inline Reply** action (`RemoteInput`) and fires it. This is exactly what happens when you type a reply in the notification shade.

## Permissions (and why)

| Permission | Why | Required? |
|---|---|---|
| Notification access (`BIND_NOTIFICATION_LISTENER_SERVICE`) | See WhatsApp notifications and use their Reply action | **Yes** |
| `POST_NOTIFICATIONS` | Status, mode changes, emergency and missed-call alerts | Recommended |
| `SCHEDULE_EXACT_ALARM` | Switch modes exactly on time. Without it Android may be several minutes late | Recommended |
| `RECEIVE_BOOT_COMPLETED` | Re-arm schedules after a restart | Automatic |
| Location (coarse/fine) | Only when you tap "Use my location" for prayer times | Optional |
| Battery optimisation exemption | Opened as a settings screen, not declared as a permission | Recommended |

The app has **no INTERNET permission**, and it does not read your contacts list, SMS, call log or chats. Contacts are picked through the system picker, which only shares the one contact you choose.

## Limitations (honest list)

- **A reply needs a notification.** If the chat is open on screen, the chat is muted, or WhatsApp notifications are off, WhatsApp posts nothing to reply to.
- **Phone off or app killed = no replies.** Some phones (Xiaomi/MIUI, Oppo/ColorOS, Vivo, Realme, some Samsung) kill background apps aggressively. Turn on *Autostart*, allow unrestricted battery, and lock the app in Recents.
- **WhatsApp calls cannot be answered, declined or messaged** by any third-party app through public Android APIs. The app records calls, alerts you, and replies to a missed call only when the notification itself offers a reply box (most WhatsApp versions don't).
- **Contact matching is by name** (as WhatsApp shows it, which is normally your phone-book name). The phone number is also used when WhatsApp puts it in the notification's shortcut ID; newer WhatsApp versions often don't.
- **WhatsApp controls its notification format.** A future update could change it. The parser only relies on standard fields, which keeps this risk low but not zero.
- **Android 13+ sideloaded apps:** the Notification-access switch may be greyed out ("Restricted setting"). Fix: *App info → ⋮ → Allow restricted settings*, then enable access. The Permissions screen in the app walks you through this.
- Replies arrive as normal messages from you, and WhatsApp may mark the chat as read.

## Build the APK

### Option A: GitHub (no Android Studio needed)
1. Create a new GitHub repository and push this folder to it.
2. The **Build APK** workflow (`.github/workflows/build-apk.yml`) runs automatically. You can also start it from the *Actions* tab.
3. When it finishes, download the **SmartAutoReply-apk** artifact. It contains `app-debug.apk` and `app-release.apk`.

### Option B: Android Studio
1. Install Android Studio (Ladybug or newer) with Android SDK 35.
2. *File → Open* → choose this folder and let Gradle sync.
3. *Build → Build App Bundle(s) / APK(s) → Build APK(s)*.
4. The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

### Option C: Command line
```bash
# needs JDK 17 and the Android SDK (ANDROID_HOME or local.properties with sdk.dir=...)
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

The release build is signed with the debug key so it installs straight away. Use your own keystore before distributing it.

### Install
Copy the APK to the phone, open it and allow "Install unknown apps". Then:
1. Open the app → **Fix** on the banner (or Settings → Permissions & setup).
2. Enable Notification access (use the restricted-settings tip if needed).
3. Allow notifications and exact alarms, and set battery to unrestricted.
4. Prayer tab: turn on Auto Namaz Mode and set your location.
5. Test: turn on Busy Mode and have someone message you on WhatsApp while the phone is locked.

## Project structure

```
app/src/main/java/com/smartautoreply/app/
├── SmartAutoReplyApp.kt          Application + manual DI container
├── domain/                       ModeType, default messages/templates, schedule math
├── data/
│   ├── db/                       Room: modes, contact rules, activity log
│   ├── settings/                 DataStore: app + prayer settings
│   ├── ModeRepository.kt         activation rules, single-mode + resume logic
│   └── ModeController.kt         one entry point: DB + alarms + notifications
├── prayer/                       on-device prayer-time calculator, location
├── scheduling/                   AlarmScheduler, alarm + boot/time-change receivers
├── service/                      NotificationListener, WhatsApp parser, ReplyEngine, RemoteInput sender
├── notifications/                channels + all app notifications
└── ui/                           Compose screens, theme, components, ViewModel
```

## Notes
- Default location is Karachi (24.8607, 67.0011) with the Karachi method and Hanafi Asr. Change these in the Prayer tab.
- Times were checked against Karachi's timetable. Use the per-prayer offset to match your masjid's Jamaat times.
- Versions: AGP 8.7.3 · Kotlin 2.0.21 · Gradle 8.11.1 · compileSdk/targetSdk 35 · minSdk 26 (Android 8.0+).
