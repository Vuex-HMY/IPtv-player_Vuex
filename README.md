# VEUX IPTV Player

A simple, ad-free **M3U/IPTV player** for **Android** (Jetpack Compose + Media3) and **iPad/iPhone** (SwiftUI + VLC).

**Project of Vuexhmy.** This project was built together with **Claude** (an AI assistant by Anthropic).

> ⚠️ This app is only a **media player**. It ships with **no channels, no playlists and no content**.
> Use it only with content you are legally allowed to watch. The author is not responsible for any illegal use.

## Features

- Paste your own M3U link: live TV, movies and series are sorted automatically
- Audio language and subtitle selection (including adding `.srt` / `.vtt` / `.ass` files)
- Watch history with resume position, favorites, search, categories
- **Several named playlists**, quick switching
- Light / dark / follow-system theme
- Terms-of-use screen on first launch and a short in-app guide
- 9 interface languages: Türkçe, English, Deutsch, Español, Français, Italiano, Nederlands, Polski, Português
  (translations were machine-generated and not reviewed by native speakers)

## Folders

| Folder | What |
|---|---|
| [`android/`](android) | Android app (Kotlin, Jetpack Compose, Media3). Open in Android Studio. |
| [`ipad/`](ipad) | iPad/iPhone app (SwiftUI, MobileVLCKit). Needs a Mac with Xcode, XcodeGen and CocoaPods. |

## Status

- **Android:** built and run on a real phone (Samsung Galaxy S26 Ultra) by the author.
- **iPad / iOS:** ⚠️ **not tested by the author.** The code was written with Claude but could not be compiled or run on an Apple device. Expect that it may need fixes; issues and pull requests are welcome.

## License

Free for **personal, non-commercial** use and modification, as long as you **credit Vuexhmy**.
**Any commercial use is not allowed.** See [LICENSE](LICENSE). This is a custom source-available license, not an OSI open source license.

---

### Türkçe kısa not
Bu proje Claude ile yapılmış bir projedir. Uygulama sadece bir oynatıcıdır, içerik sunmaz. Beni andığınız sürece kişisel kullanımınız için istediğiniz gibi değiştirebilirsiniz; ticari kullanım yasaktır. iPad (iOS) sürümü benim tarafımdan test edilmemiştir.

### Kurze Info auf Deutsch
Dieses Projekt wurde mit Claude gebaut. Die App ist nur ein Player und liefert keine Inhalte. Private Nutzung und Anpassung sind erlaubt, solange Vuexhmy genannt wird; kommerzielle Nutzung ist nicht erlaubt. Die iPad-Version (iOS) wurde vom Autor nicht getestet.
