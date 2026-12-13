# IPTV Player (Android)

M3U linkinle çalışan; **Canlı TV, Filmler, Diziler**, **ses dili ve altyazı seçimi**, favoriler, arama ve küçük pencerede izleme (PiP) olan Kotlin + Jetpack Compose + Media3 (ExoPlayer) uygulaması.

## Telefona kurma

1. **Android Studio**'yu (Ladybug veya daha yenisi) kur: https://developer.android.com/studio
2. `File > Open` ile bu klasörü (`IPTVPlayer`) aç. İlk açılışta Gradle senkronu ve indirmeler birkaç dakika sürer.
3. Telefonda **Ayarlar > Telefon hakkında > Yazılım bilgileri**'nden "Derleme numarası"na 7 kez dokun, sonra **Geliştirici seçenekleri > USB hata ayıklama**'yı aç.
4. Telefonu USB ile bağla, Android Studio'nun üstündeki cihaz listesinden seç ve **Run ▶** düğmesine bas. Uygulama telefona kurulup açılır.
   - APK dosyası istersen: `Build > Build Bundle(s) / APK(s) > Build APK(s)`. Çıktı: `app/build/outputs/apk/debug/app-debug.apk`

## İlk kullanım

Uygulama açılınca M3U linkini yapıştır. Liste cihaza indirilir ve ayrıştırılır; sonraki açılışlarda önbellekten hızlı açılır. Ayarlar'dan "Listeyi yenile" ile güncellersin.

## Nasıl ayırıyor?

- Adres `/movie/` içeriyorsa **film**, `/series/` içeriyorsa **dizi**, `/live/` içeriyorsa **canlı TV**.
- Adres `.mkv .mp4 .avi` gibi bir dosyaysa film; adı `S01 E02` veya `2. Sezon 5. Bölüm` kalıbındaysa dizi bölümü.
- Diğerleri canlı TV sayılır. Bölümler, dizi adına göre sezon/bölüm olarak gruplanır.

## Ses ve altyazı

- Oynatırken sağ üstteki **altyazı simgesi**: videodaki tüm ses dilleri ve altyazılar listelenir, istediğini seçersin.
- **Ayarlar**'dan varsayılan ses dili ve altyazı dilini seçersin; videoda varsa otomatik seçilir.
- Altyazı menüsünden cihazdan `.srt / .vtt / .ass` dosyası da ekleyebilirsin (Türkçe karakter kodlaması otomatik düzeltilir).

## Uygulama dili

**Ayarlar > Uygulama dili**'nden Türkçe, İngilizce, Almanca, İspanyolca, Fransızca, İtalyanca, Hollandaca, Lehçe veya Portekizce seçersin. Hiç seçmezsen telefonun dili kullanılır (desteklenmiyorsa İngilizce).

## Yeni: tema, playlistler, kılavuz

- **Ayarlar > Görünüm**: Sistem / Açık / Koyu tema.
- **Birden fazla playlist**: isim verip ekle, düzenle, sil; ana ekrandan hızlıca geçiş yap.
- İlk açılışta **kullanım koşulları** (kabul zorunlu) ve kısa **kılavuz**; ikisi de Ayarlar > Yardım'dan tekrar açılır.

## İzleme geçmişi

- Filmler ve dizi bölümleri **Geçmiş** sekmesinde görünür; her kayıtta kaldığın yer ve ilerleme çubuğu vardır. Dokununca kaldığın yerden devam eder. Bitirdiğin kayıtta "İzlendi" yazar ve baştan başlar.
- Tek kaydı sağdaki **X** ile, tümünü **Geçmiş** sekmesindeki çöp simgesiyle veya **Ayarlar > İzleme geçmişi > Geçmişi temizle** ile silersin.
- Son 200 kayıt tutulur. Canlı yayınlar geçmişe girmez. Veriler yalnızca telefonda saklanır.

## Dosya yapısı

```
app/src/main/java/com/iptv/player/
  MainActivity.kt          Activity + PiP
  MainViewModel.kt         Liste yükleme, favoriler, geçmiş, tercihler
  ui/Strings.kt            Üç dilli metinler (otomatik üretilmiştir)
  data/M3uParser.kt        M3U ayrıştırma ve film/dizi/canlı ayırma
  data/PlaylistRepository  İndirme + önbellek
  ui/HomeScreen.kt         Sekmeler, kategori, arama
  ui/ShowScreen.kt         Dizi sezon/bölüm ekranı
  ui/PlayerScreen.kt       Oynatıcı, ses/altyazı seçimi
  ui/SettingsScreen.kt     Ayarlar
```

## Sağlayıcı yayını açmıyorsa

`data/Config.kt` içindeki `USER_AGENT` değerini sağlayıcının istediği istemci kimliğiyle değiştir.
