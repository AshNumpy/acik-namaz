# Üçüncü Taraf Bildirimleri / Third-Party Notices

Açık Namaz uygulaması kodu MIT lisansı altındadır (bkz. `LICENSE`). Aşağıdaki içerik ve veriler üçüncü taraflara aittir ve kendi lisans/atıf koşullarına tabidir.

## 1. Namaz Vakitleri Verisi

- **Ezan Vakti İmsakiyem** — <https://ezanvakti.imsakiyem.com>
  - Birincil vakit kaynağıdır. Türkiye için il/ilçe listeleri ve aylık/günlük vakitler bu topluluk servisinden alınır.
  - Servis, Diyanet İşleri Başkanlığı'nın yayımladığı veriyi sunar; resmî bir Diyanet hizmeti değildir.
- **Namaz Vakti API (mtopal)** — <https://namazvakti.mtopal.dev> (dokümantasyon: <https://namazvakti.mtopal.dev/docs.html>)
  - Birincil kaynak başarısız olduğunda kullanılan yedek topluluk servisidir.
  - Aynı şekilde Diyanet verisine dayanır; resmî değildir.

Veriler uygulama içinde yalnızca seçilen konumun cihazda önbelleğe alınması için kullanılır; depoya dahil edilmez ve üçüncü taraflara yeniden dağıtılmaz. Servislerin kullanım koşullarına saygı gösterilir: gereksiz istek atılmaz, yanıtlar aylık olarak cihazda cache'lenir, anlamlı bir `User-Agent` (`AcikNamaz/1.0 (Android)`) gönderilir.

- **Ezan Vakti İmsakiyem kaynak kodu / açık veri seti:** Projenin kendi deposu GPL-3.0 ile lisanslanmıştır. Bu uygulama yalnızca çalışma zamanında HTTP API'sini çağırır; projenin kaynak kodu veya `open-data` JSON veri seti kopyalanmamıştır/bundle edilmemiştir. GPL-3.0 yükümlülükleri bu istemci koduna uygulanmaz; ancak ileride açık veri setinden vakit verisi gömülürse GPL-3.0 koşulları ayrıca değerlendirilmelidir.
- **Namaz Vakti API (mtopal):** Dokümantasyonda hizmet/veri için ayrıca açık bir yeniden dağıtım lisansı belirtilmemiştir; veriler yalnızca çalışma zamanında API'den alınır ve cihazda önbelleğe alınır, depoya kopyalanmaz. Yaygın dağıtım/ticari kullanım öncesi servis sahibiyle teyit edilmesi önerilir.

Bağlayıcı kaynak Diyanet İşleri Başkanlığı'nın resmî takvimdir. Bu proje Diyanet İşleri Başkanlığı, Ezan Vakti İmsakiyem veya Namaz Vakti API (mtopal) ile resmî olarak bağlantılı veya onlar tarafından onaylanmış değildir. Servisler ileride değişir veya kapanırsa kaynak adapteri (`PrayerTimeSource`) değiştirilerek yeni kaynak eklenebilir.

## 2. Günün Ayeti İçeriği — Açık Kuran

- **Kaynak:** Açık Kuran — <https://acikkuran.com>
- **Meal (mütercim):** Erhan Aktaş — *Kerim Kur'an*
- **Lisans:** Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International (CC BY-NC-SA 4.0) — <https://creativecommons.org/licenses/by-nc-sa/4.0/>
- **Derleme:** `app/src/main/assets/verses.json` dosyasındaki 174 ayet, geliştirme sırasında Açık Kuran'ın anahtarsız halka açık Markdown ayet sayfalarından (`https://acikkuran.com/<sure>-suresi/<ayet>-ayet-meali.md`) derlenmiştir. Her kayıtta sure, ayet numarası, Arapça metin, Erhan Aktaş meali, mütercim adı ve kaynak URL bulunur.
- **Atıf:** Uygulamadaki ayet kartında ve Hakkında ekranında "Meal: Erhan Aktaş • Kaynak: Açık Kuran (acikkuran.com)" olarak gösterilir. Lisans bağlantısı: <https://creativecommons.org/licenses/by-nc-sa/4.0/>.
- **Yapılan değişiklik:** Sayfalardaki dipnotlar ve `[n]` dipnot işaretleri çıkarılmış, çok satırlı metinler tek paragrafta birleştirilmiş ve 174 ayetlik bir seçki oluşturulmuştur.
- **Lisans kapsamı:** `app/src/main/assets/verses.json` içindeki Arapça metinler ve Erhan Aktaş mealleri bu CC BY-NC-SA 4.0 lisansına tabidir; depodaki MIT lisansı bu içeriği kapsamaz. Paylaşımda atıf korunmalı, ticari olmayan amaçla kullanılmalı ve türev/uyarlamalar aynı lisansla (CC BY-NC-SA 4.0) paylaşılmalıdır. Ticari kullanım için Erhan Aktaş / Açık Kuran'dan ayrıca izin gerekir.
- **Not:** İçerik uygulamaya gömülüdür; çalışma zamanında Açık Kuran API'si çağrılmaz ve API anahtarı/hesabı kullanılmaz. Bu proje Açık Kuran veya Erhan Aktaş ile resmî olarak bağlantılı/onaylı değildir.

## 3. Yazı Tipi — Noto Naskh Arabic

- **Font:** Noto Naskh Arabic (variable)
- **Telif:** Copyright 2022 The Noto Project Authors (<https://github.com/notofonts/arabic>)
- **Lisans:** SIL Open Font License, Version 1.1 (OFL-1.1)
- **Dosyalar:** `app/src/main/res/font/noto_naskh_arabic.ttf`; lisans metni `app/src/main/assets/licenses/OFL-NotoNaskhArabic.txt` içinde aynen korunmaktadır.
- **Kaynak:** Google Fonts deposu (`google/fonts`, `ofl/notonaskharabic`).

## 4. Diğer

- Uygulama kodu dışında herhangi bir analitik, reklam, izleme veya bulut servisi kullanılmaz.
- Bağımlılıklar (Jetpack Compose, Material 3, Room, DataStore, OkHttp, kotlinx.serialization, Navigation, Lifecycle) kendi açık kaynak lisanslarıyla (Apache-2.0 / MIT / BSD) Gradle üzerinden dahil edilir; ayrıntılar ilgili artefaktların POM/lisans dosyalarındadır.
