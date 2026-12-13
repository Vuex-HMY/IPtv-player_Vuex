# Vuex IPTV Player

A simple, ad-free **M3U / IPTV player** for **Android** (Kotlin, Jetpack Compose, Media3) and **iPad / iPhone** (SwiftUI, VLC).

**Project of Vuexhmy.** Built together with **Claude**, an AI assistant by Anthropic.

> ⚠️ This app is only a **media player**. It ships with **no channels, no playlists and no content**.
> Use it only with content you are legally allowed to watch. The author is not responsible for any illegal use.

## Download (Android APK)

**Just want to try it?** Download the ready-made APK, no Android Studio needed:

👉 **[Download Vuex-IPTV-Player-v1.0.apk](https://github.com/Vuex-HMY/IPtv-player_Vuex/raw/main/releases/Vuex-IPTV-Player-v1.0.apk)** (21 MB, in the [`releases/`](releases) folder)

How to install:
1. Open the link on your Android phone (Android 8 or newer) and download the `.apk` file.
2. Open the file. If Android asks, allow installing apps from this source (Chrome / Files) and confirm.
3. If you installed an older build before, uninstall it first.
4. Open **Vuex IPTV Player**, accept the terms, and add your own M3U link.

The APK is a debug-signed build for personal use and is not from the Play Store. It has been checked for integrity but, at the time of writing, only tested on the author's own phone. iPad / iPhone has no ready-made build (see below).

## Features

- Paste your own M3U link: live TV, movies and series are sorted automatically
- Audio language and subtitle selection (including adding `.srt` / `.vtt` / `.ass` files from the device)
- Watch history with resume position, favorites, search and categories
- **Several named playlists** with quick switching
- Light, dark or follow-system theme
- Terms-of-use screen on first launch (must be accepted) and a short in-app guide
- Picture-in-picture on Android
- Android: optional (off by default) setting to accept expired / self-signed https certificates for providers that need it

## Supported languages

The interface is available in **9 languages**. It follows the device language by default and can be changed in **Settings > App language**.

| Code | Language |
|---|---|
| `tr` | Türkçe (Turkish) |
| `en` | English |
| `de` | Deutsch (German) |
| `es` | Español (Spanish) |
| `fr` | Français (French) |
| `it` | Italiano (Italian) |
| `nl` | Nederlands (Dutch) |
| `pl` | Polski (Polish) |
| `pt` | Português (Portuguese) |

If the device language is not in this list, English is used. Translations were machine-generated and have not been reviewed by native speakers; corrections are welcome.

Preferred **audio** and **subtitle** languages can be chosen from a longer list (also Arabic, Russian, Kurdish, Azerbaijani).

## Folders

| Folder | Contents |
|---|---|
| [`android/`](android) | Android app. Open in Android Studio. |
| [`ipad/`](ipad) | iPad / iPhone app. Needs a Mac with Xcode, XcodeGen and CocoaPods. |

## Status

- **Android:** built and run on a real phone (Samsung Galaxy S26 Ultra) by the author.
- **iPad / iOS:** ⚠️ **not tested by the author.** The code was written with Claude but could not be compiled or run on an Apple device. Expect that it may need fixes; issues and pull requests are welcome.

## License

Free for **personal, non-commercial** use and modification, as long as you **credit Vuexhmy**.
**Any commercial use is not allowed.** See [LICENSE](LICENSE). This is a custom source-available license, not an OSI-approved open source license.
