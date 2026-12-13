# Vuex IPTV Player (Android)

An M3U player built with Kotlin, Jetpack Compose and Media3 (ExoPlayer): **live TV, movies, series**, **audio language and subtitle selection**, favorites, search, watch history and picture-in-picture.

## Install on your phone

1. Install **Android Studio** (Ladybug or newer): https://developer.android.com/studio
2. Use `File > Open` and select this folder. The first Gradle sync and downloads take a few minutes.
3. On the phone: **Settings > About phone > Software information**, tap "Build number" 7 times, then enable **Developer options > USB debugging**.
4. Connect the phone by USB, pick it in the device list at the top of Android Studio and press **Run ▶**. The app is installed and started.
   - For an APK file: `Build > Build Bundle(s) / APK(s) > Build APK(s)`. Output: `app/build/outputs/apk/debug/app-debug.apk`

## First use

1. Accept the terms of use and go through the short guide.
2. Enter a playlist name and paste your M3U link. The list is downloaded and parsed; later launches use the cache and open quickly. Use "Refresh list" in Settings to update it.

## How content is sorted

- URLs containing `/movie/` are **movies**, `/series/` are **series**, `/live/` are **live TV**.
- URLs ending in a video file such as `.mkv .mp4 .avi` are movies; names matching `S01E02` style patterns (or localized "Season 2 Episode 5" forms) are series episodes.
- Everything else is treated as live TV. Episodes are grouped by show, season and episode.

## Audio and subtitles

- While playing, use the **subtitle icon** at the top right: all audio languages and subtitles in the stream are listed.
- In **Settings** you can choose a default audio language and subtitle language; they are selected automatically when the video offers them.
- You can add `.srt / .vtt / .ass` files from the device in the subtitle menu (character encodings are detected automatically).

## Languages

The app supports 9 interface languages: Türkçe, English, Deutsch, Español, Français, Italiano, Nederlands, Polski and Português. Change it in **Settings > App language**. By default the device language is used (English if it is not supported).

## Theme, playlists and guide

- **Settings > Appearance**: System / Light / Dark.
- **Multiple playlists**: add them with a name, edit or delete them, and switch quickly from the home screen.
- The terms of use and the guide can be reopened from **Settings > Help**.

## Watch history

- Movies and episodes appear in the **History** tab with the resume position and a progress bar. Tap to continue where you left off. Finished items are marked as watched and start from the beginning.
- Remove a single entry with the **X**, or everything with the trash icon in the History tab or **Settings > History > Clear history**.
- The last 200 entries are kept. Live streams are not recorded. Data is stored only on the phone.

## File structure

```
app/src/main/java/com/iptv/player/
  MainActivity.kt          Activity, theme, picture-in-picture
  MainViewModel.kt         Playlists, loading, favorites, history, preferences
  ui/Strings.kt            Translations (generated, 9 languages)
  ui/Languages.kt          Language list and helpers
  ui/TermsScreen.kt        Terms of use
  ui/GuideScreen.kt        In-app guide
  ui/Playlists.kt          Playlist dialogs
  data/M3uParser.kt        M3U parsing and movie/series/live detection
  data/PlaylistRepository  Download + cache
  ui/HomeScreen.kt         Tabs, categories, search
  ui/ShowScreen.kt         Series season/episode screen
  ui/PlayerScreen.kt       Player, audio/subtitle selection
  ui/SettingsScreen.kt     Settings
```

## If your provider does not open streams

Change the `USER_AGENT` value in `data/Config.kt` to the client identifier your provider expects.
