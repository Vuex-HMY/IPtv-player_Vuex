# Vuex IPTV Player (iPad / iPhone)

A SwiftUI app for your own M3U link: **live TV, movies, series**, audio and subtitle selection, **watch history with resume**, favorites, search, a 9-language interface (see below), light/dark/system theme, several named playlists, a terms-of-use screen and an in-app guide. The playback engine is VLC (`.mkv`, raw `.ts`, multiple audio tracks and embedded subtitles open without problems).

> ⚠️ **Not tested.** This version has not been compiled or run on a real device by the author. It may need fixes.

## Supported languages

Türkçe (`tr`), English (`en`), Deutsch (`de`), Español (`es`), Français (`fr`), Italiano (`it`), Nederlands (`nl`), Polski (`pl`), Português (`pt`). Default is the device language (English if unsupported); change it in **Settings > App language**. Translations are machine-generated and not reviewed by native speakers.

## Requirements

- A **Mac** with the free **Xcode** (Mac App Store). The iPad app can only be built with Xcode.
- A free **Apple ID**. Apps installed with a free account work for **7 days** and must then be reinstalled the same way. The paid Apple Developer Program ($99/year) extends this to 1 year and allows TestFlight.

## Setup (Terminal)

If you do not have Homebrew, run the command from https://brew.sh first.

```bash
brew install xcodegen cocoapods
cd ipad
xcodegen generate
pod install
open IPTVPlayer.xcworkspace
```

> Always open the `.xcworkspace` file, not the `.xcodeproj`.

## Install on the iPad

1. On the iPad: **Settings > Privacy & Security > Developer Mode**, turn it on (the iPad restarts).
2. Connect the iPad to the Mac with a cable and tap "Trust This Computer".
3. In Xcode select the **IPTVPlayer** project, then the **IPTVPlayer** target, and open **Signing & Capabilities**:
   - **Team**: add your Apple ID via "Add an Account" and select it.
   - **Bundle Identifier**: replace `com.example.iptvplayer` with something unique (e.g. `com.yourname.iptvplayer`).
4. Choose your iPad in the device list at the top and press **Run ▶**. (Run on a real iPad, not the simulator: the VLC framework may not support the Apple Silicon simulator.)
5. If the iPad says "Untrusted Developer" on first launch: **Settings > General > VPN & Device Management**, select your Apple ID and tap **Trust**.

Running `xcodegen generate` again resets the Bundle Identifier; to keep it, change the `PRODUCT_BUNDLE_IDENTIFIER` line in `project.yml`.

## Differences from the Android version

- No picture-in-picture: the stable VLC release does not support it. Split View / Slide Over works for the app itself, but video stops in the background.
- Everything else is the same: M3U parsing rules, audio/subtitle menu, adding `.srt/.vtt/.ass` files from the device, history and favorites.

## Watch history

- Movies and episodes appear in the **History** tab with the resume position and a progress bar. Tap to continue where you left off.
- **Swipe left** to delete a single entry; clear everything with the trash icon in the History tab or **Settings > History > Clear history**.
- The last 200 entries are kept. Live streams are not recorded. Data is stored only on the iPad.

## File structure

```
Sources/
  IPTVPlayerApp.swift      App entry, theme
  AppModel.swift           Playlists, loading, favorites, history, language and audio/subtitle preferences
  M3UParser.swift          M3U parsing and movie/series/live detection
  PlaylistRepository.swift Download + cache (per playlist)
  RootView.swift           Terms → guide → setup / loading / error / home
  TermsView.swift          Terms of use
  GuideView.swift          In-app guide
  HomeView.swift           Tabs, categories, search, history
  ShowDetailView.swift     Series season/episode screen
  PlayerScreen.swift       VLC player, audio/subtitle selection
  SettingsView.swift       Settings (language, theme, playlists, audio/subtitles, history)
  Strings.swift            Translations (generated, 9 languages)
Support/Info.plist         Allows http:// connections
```

## If your provider does not open streams

Change `Config.userAgent` in `Sources/Support.swift` to the client identifier your provider expects.
