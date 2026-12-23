# Açık Namaz

Türkiye için Diyanet uyumlu namaz vakitleri, özelleştirilebilir bildirimler, kıble pusulası, namaz takibi ve günün ayetini bir arada sunan Android uygulaması. Reklamsız, hesapsız ve takipsizdir; tüm veriler cihazda kalır.

Kotlin · Jetpack Compose · Material 3 · Room · DataStore · OkHttp

## Özellikler

- **Ana Sayfa:** Sıradaki vakit ve canlı geri sayım; 5 namaz için yatay dairesel "kıldım" seçicileri, günlük sayaç ve geri al Snackbar'ı.
- **Bildirimler:** 6 vakit için ayrı aç/kapat; vakit girdiğinde / X dakika önce / ikisi birden; bildirim modunda bildirim başlığında bir sonraki vakte canlı geri sayım (siz silene kadar devam eder, sonraki vakit gelince yeni vakte döner); bildirimi genişletince çıkan **Kıldım** butonuyla uygulamaya girmeden namazı işaretleme; sistem sesleri, cihazdan özel ses dosyası (dosya seçici, en fazla 10 MB) veya Sessiz, önizleme ve titreşim; her vakit için **Bildirim** ya da tam ekran **Alarm** modu (ekranı açar, kilit ekranında gösterir, alarm sesi ve titreşimle kesilene kadar çalar; bildirimde ve alarm ekranında **Kıldım** / **Kapat**); test bildirimi/alarmı; boot sonrası alarmları yeniden kurma; bildirim/kesin alarm/tam ekran alarm/pil optimizasyonu izin kartları.
- **Kıble:** Konum izni akışı, sabit Kaaba rozetli pusula kadranı, canlı "X° sağa/sola dön" talimatı, hizalanınca titreşim ve turuncu vurgu, kalibrasyon ipucu.
- **Takvim:** Aylık ızgara ve günlük 5 turuncu nokta; 5 vakit tamamlanan günler sabit altın yıldız ve ışıltıyla işaretlenir; geçmiş/şimdiki günler için gün detayı; altında 7 günlük haftalık vakitler tablosu.
- **Günün Ayeti:** Gömülü 174 ayet; Türkçe meal, sure/ayet referansı, "Başka ayet" ve günlük deterministik seçim.
- **Ayarlar:** Konum seçimi, tema (Sistem/Açık/Koyu), bildirim ayarları, JSON dışa/içe aktarma, kısa Hakkında ekranı.
- **Çevrimdışı destek:** Aylık vakit cache'i; internet yokken son kaydedilen vakitler gösterilir.

## Kurulum

Gereksinimler: JDK 17/21 ve Android SDK (platform 35). SDK yolu `local.properties` içinde `sdk.dir=...` olarak belirtilir; bu dosya repoya dahil edilmez.

Hazır release APK: [GitHub Releases](https://github.com/AshNumpy/acik-namaz/releases) (`acik-namaz.apk`).

Release derlemesi için imzalama bilgileri repoya dahil edilmeyen `keystore.properties` dosyasından okunur (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`). Dosya yoksa `assembleRelease` imzasız APK üretir.

```bash
# Release (telefona kurulacak sürüm)
./gradlew testDebugUnitTest assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk

# Geliştirme (debug)
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK çıktıları: `app/build/outputs/apk/release/app-release.apk` ve `app/build/outputs/apk/debug/app-debug.apk`

## Güncelleme

Uygulama açılışta güncellemeleri sessizce kontrol eder; yeni sürüm varsa Ayarlar sekmesinde küçük bir nokta belirir ve popup açılmaz. Ayarlar'a girince ekran otomatik en alta kayar; **Yeni sürüm hazır** satırına dokununca alttan sürüm notları kartı açılır, **Yeni güncellemeleri al** butonu güncellemeyi indirip SHA-256 doğrulamasından sonra sistem kurulum ekranını açar. Manuel kontrol de Ayarlar > Hakkında > **Güncelleme kontrol et** ile yapılabilir. Güncelleme, GitHub'daki en son release (`tag_name` = `vX.Y.Z`, asset = `acik-namaz.apk`) üzerinden alınır; ilk güncellemede Android'in "Bilinmeyen uygulamalardan yükleme" izni bir kez verilmelidir. Aynı paket adı ve imza anahtarıyla kurulduğu için veriler korunur.

Release kuralları: her sürümde `versionCode` artırılmalı, APK aynı keystore ile imzalanmalı ve asset adı `acik-namaz.apk` olmalıdır. Aksi halde uygulama içi güncelleme kurulamaz.

## Kullanım

1. İlk açılışta il/ilçe seçin ve isterseniz bildirim izni verin.
2. Ana sayfada dairelere dokunarak kıldığınız namazları işaretleyin; yeşil/turuncu onay ve geri alma Snackbar'ı görünür.
3. Takvim sekmesinde günlere dokunarak geçmiş kayıtları düzenleyin; alt kartta önümüzdeki 7 günün vakitlerini görün.
4. Kıble sekmesinde telefonu düz tutup oku Kaaba işaretine getirin; ekrandaki açı yönlendirmesini takip edin.
5. Ayarlar'dan bildirimleri vakit bazında özelleştirin (ör. Sabah için Alarm, diğerleri için Bildirim), ses olarak sistem sesi/cihazdan dosya/sessiz seçin, temayı değiştirin, yedek alın veya geri yükleyin.

## Kaynaklar

- **Namaz vakitleri:** [Ezan Vakti İmsakiyem](https://ezanvakti.imsakiyem.com) (birincil) ve [Namaz Vakti API (mtopal)](https://namazvakti.mtopal.dev) (yedek). Topluluk servisleridir, resmî Diyanet API'si değildir; Diyanet İşleri Başkanlığı'nın yayımladığı veriyi sunar. Bağlayıcı kaynak Diyanet takvimdir.
- **Günün ayeti:** Meal: Erhan Aktaş — Kaynak: [Açık Kuran](https://acikkuran.com) (acikkuran.com), CC BY-NC-SA 4.0. İçerik uygulamaya gömülüdür; çalışma zamanında API çağrısı veya API anahtarı kullanılmaz.
- **Yazı tipi:** Noto Naskh Arabic — SIL Open Font License 1.1.

Bu proje Diyanet İşleri Başkanlığı, Açık Kuran, Ezan Vakti İmsakiyem veya Namaz Vakti API (mtopal) ile resmî olarak bağlantılı veya onaylanmış değildir.

## Lisans

- **Kod:** MIT (bkz. `LICENSE`).
- **Ayet içeriği (`app/src/main/assets/verses.json`):** CC BY-NC-SA 4.0 — Meal: Erhan Aktaş, Kaynak: Açık Kuran. MIT lisansı bu içeriği kapsamaz; atıf korunmalı, ticari olmayan kullanım ve aynı lisansla paylaşım gereklidir.
- **Yazı tipi:** Noto Naskh Arabic, SIL OFL 1.1 (`app/src/main/assets/licenses/OFL-NotoNaskhArabic.txt`).

Ayrıntılı atıflar ve üçüncü taraf bildirimleri: [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
