# GlassLauncher

Android launcher built with Kotlin, Jetpack Compose (Material 3), Hilt, Room, DataStore and Coroutines.
Liquid-glass UI everywhere, a One UI 9-style quick panel, and a Claude-powered assistant page.

## Build
1. Open this folder in **Android Studio** (Ladybug or newer) and let it sync (it generates the Gradle wrapper).
2. Run on a device or emulator (API 26+; the true backdrop blur needs API 31+).
3. Press Home -> choose **GlassLauncher** -> "Always" (or Settings -> Default launcher).
4. Optional: open the AI page (swipe left-to-right on the first home page), tap the key icon and paste an Anthropic API key.
   For a public release, route requests through your own backend instead of shipping user keys.

## Gestures
| Gesture | Action |
|---|---|
| Swipe right on first page | AI assistant |
| Swipe left past the last icon page | Widgets page |
| Swipe up | App drawer |
| Pull down from the top 30% | Quick panel |
| Pull down elsewhere | Search (drawer with keyboard) |
| Double tap empty space | Lock screen (needs accessibility service) |
| Long-press empty space | Wallpapers / Add widget / Settings |
| Long-press an icon | Add/remove, hide, app info, uninstall |

## Permissions you may be asked to grant
Notification access (badges, notification list, media card) - Accessibility service (lock/shade/screenshot) -
Modify system settings (brightness, auto-rotate) - Do Not Disturb access - Biometric/credential for the hidden vault.

## Android limits (by design)
* A launcher cannot replace the real system status bar. The One UI-style panel is drawn **inside** the launcher.
* Wi-Fi, mobile data, Bluetooth, airplane mode, NFC and location cannot be toggled by third-party apps since Android 10, so those tiles open the system panel.
  Flashlight, Do Not Disturb, auto-rotate, brightness and volume are real toggles.

## Features
* **Home:** pager, dock, icon shapes/sizes/labels, notification badges, **drag-and-drop rearranging, folders** (drop an app on another app; drop on a folder to add; drag to the dock; hold at a screen edge to change page; tap a folder to rename/dissolve).
* **Drawer:** search with fuzzy match, categories, recents, sort, A-Z sidebar, biometric hidden-apps vault.
* **Liquid glass:** real backdrop blur on Android 12+, and a pre-blurred wallpaper copy on Android 8-11, so it still looks frosted on older phones.
* **Quick panel (One UI 9 style):** real toggles where Android allows, system panels otherwise, sliders, media card, notifications, tile editor.
* **AI assistant:** **streaming replies** (with a Stop button), tool calling with confirm-before-apply, offline FAQ, voice input.
* **Icon packs:** any ADW / Nova / Apex-style pack installed on the phone (Settings > Icon packs).
* **Wallpapers:** 120 built-in, gallery images, **animated live wallpaper** with tilt parallax inside the launcher, and a real **system live wallpaper** service you can set from Wallpapers.
* **Edge panel:** drag the edge handle to open favourite apps, tools, quick notes, clipboard.
* **Dynamic Island pill:** music, timer, stopwatch, calls, navigation, charging and progress notifications.
* Widgets (built-in + third-party), searchable settings, JSON backup/restore (including folders).

## Android 8-10 notes
* minSdk is 26 (Android 8.0). Everything newer is guarded by an SDK check or has a fallback:
  Settings panels (API 29), lock-screen / screenshot actions (API 28, they show a message on Android 8), location state (API 28), edge back-gesture exclusion (API 29), real blur (API 31).
* On Android 10 gesture navigation the system back gesture owns the very edge of the screen. Swipe the AI page in from a little way inside the screen, not from the bezel; the edge-panel handle is excluded from the back gesture.
* Low-RAM phones (<= ~2 GB) start with "Reduced effects" on (no blur). Turn it on/off in Settings > Glass.
* The animated wallpaper pauses when the launcher is not in front and draws at ~10 fps in the launcher, ~20 fps as a system live wallpaper.

## Known limits
* The One UI-style panel, Dynamic Island and edge panel live inside the launcher. Drawing over other apps would need a separate overlay permission and service.
* The hidden-apps vault refuses to open if the phone has no screen lock or fingerprint set up.
* The database was bumped to v2 (folders); an older v1 install rebuilds its home layout once.
* For a public release route the AI calls through your own backend; QUERY_ALL_PACKAGES / REQUEST_DELETE_PACKAGES need Play Store policy declarations.

Run `./gradlew test` for the unit tests and `./gradlew assembleDebug` to build.
