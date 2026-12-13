# IPTV Player (iPad / iPhone)

M3U linkinle çalışan SwiftUI uygulaması: **Canlı TV, Filmler, Diziler**, ses ve altyazı seçimi, **izleme geçmişi (kaldığın yerden devam)**, favoriler, arama ve **9 dilli arayüz** (TR, EN, DE, ES, FR, IT, NL, PL, PT), açık/koyu/sistem teması, birden fazla isimli playlist, ilk açılışta kullanım koşulları ve kılavuz. Oynatıcı motoru VLC'dir (.mkv, ham .ts, çoklu ses ve gömülü altyazı sorunsuz açılır).

## Gerekenler

- Bir **Mac** ve ücretsiz **Xcode** (Mac App Store). iPad uygulaması yalnızca Xcode ile derlenebilir.
- Ücretsiz bir **Apple ID**. Ücretsiz hesapla kurulan uygulama **7 gün** çalışır, sonra aynı adımla yeniden kurman gerekir. Yıllık 99 dolarlık Apple Developer Program ile bu süre 1 yıl olur ve TestFlight kullanabilirsin.

## Kurulum (Terminal'de)

Homebrew yoksa önce https://brew.sh adresindeki komutu çalıştır.

```bash
brew install xcodegen cocoapods
cd IPTVPlayer-iPad
xcodegen generate
pod install
open IPTVPlayer.xcworkspace
```

> Her zaman `.xcworkspace` dosyasını aç, `.xcodeproj` dosyasını değil.

## iPad'e yükleme

1. iPad'de **Ayarlar > Gizlilik ve Güvenlik > Geliştirici Modu**'nu aç (iPad yeniden başlar).
2. iPad'i kabloyla Mac'e bağla, "Bu bilgisayara güven"e dokun.
3. Xcode'da sol listeden **IPTVPlayer** projesini, sonra **IPTVPlayer** hedefini seç, **Signing & Capabilities** sekmesine gir:
   - **Team**: Add an Account ile Apple ID'ni ekleyip seç.
   - **Bundle Identifier**: `com.example.iptvplayer` yerine kendine özgü bir şey yaz (ör. `com.adin.iptvplayer`).
4. Üstteki cihaz listesinden iPad'ini seç, **Run ▶** düğmesine bas. (Simülatörde değil, gerçek iPad'de çalıştır: VLC çerçevesi Apple Silicon simülatörünü desteklemeyebilir.)
5. İlk açılışta iPad "Güvenilmeyen geliştirici" derse: **Ayarlar > Genel > VPN ve Aygıt Yönetimi**'nden Apple ID'ni seçip **Güven**'e dokun.

`xcodegen generate` komutunu tekrar çalıştırırsan Bundle Identifier ayarın sıfırlanır; kalıcı olması için `project.yml` içindeki `PRODUCT_BUNDLE_IDENTIFIER` satırını değiştir.

## Android sürümünden farklar

- Küçük pencerede izleme (PiP) yok: VLC'nin kararlı sürümü PiP'i desteklemiyor. iPad'in Split View / Slide Over çoklu görevi uygulamanın kendisi için çalışır ama video arka planda durur.
- Diğer her şey aynı: M3U ayrıştırma kuralları, ses/altyazı menüsü, cihazdan .srt/.vtt/.ass ekleme, geçmiş ve favoriler.

## İzleme geçmişi

- Filmler ve dizi bölümleri **Geçmiş** sekmesinde görünür; her kayıtta kaldığın yer ve ilerleme çubuğu vardır. Dokununca kaldığın yerden devam eder.
- Bir kaydı **sola kaydırıp** silebilirsin; tümünü **Geçmiş** sekmesindeki çöp kutusuyla veya **Ayarlar > İzleme geçmişi > Geçmişi temizle** ile silersin.
- Son 200 kayıt tutulur. Canlı yayınlar geçmişe girmez. Veriler yalnızca iPad'de saklanır.

## Dosya yapısı

```
Sources/
  IPTVPlayerApp.swift      Uygulama girişi
  AppModel.swift           Liste yükleme, favoriler, geçmiş, dil ve ses/altyazı tercihleri
  M3UParser.swift          M3U ayrıştırma ve film/dizi/canlı ayırma
  PlaylistRepository.swift İndirme + önbellek
  HomeView.swift           Sekmeler, kategori, arama, geçmiş
  ShowDetailView.swift     Dizi sezon/bölüm ekranı
  PlayerScreen.swift       VLC oynatıcı, ses/altyazı seçimi
  SettingsView.swift       Ayarlar (dil, ses/altyazı, geçmişi temizle)
  Strings.swift            Üç dilli metinler
Support/Info.plist         http:// bağlantılarına izin
```

## Sağlayıcı yayını açmıyorsa

`Sources/Support.swift` içindeki `Config.userAgent` değerini sağlayıcının istediği istemci kimliğiyle değiştir.


> **Not:** iPad sürümü yazarı tarafından henüz gerçek cihazda test edilmedi.
